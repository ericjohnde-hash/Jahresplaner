package de.ericjohnde.jahresplaner.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

enum class DayEntryType(val label: String, val short: String) {
    URLAUB("Urlaub", "Urlaub"),
    AUSGLEICH("Ausgleich", "Ausgl."),
    HOMEOFFICE("Homeoffice", "HO"),
    DIENSTREISE("Dienstreise", "Reise"),
    GLEITTAG("Gleittag", "Gleit"),
    KRANKHEIT("Krankheit", "Krank"),
}

enum class DisplayKind {
    BUERO,
    WOCHENENDE,
    TEILZEIT,
    FEIERTAG,
    URLAUB,
    AUSGLEICH,
    HOMEOFFICE,
    DIENSTREISE,
    GLEITTAG,
    KRANKHEIT,
}

data class CalendarSettings(
    val state: GermanState,
    val partTimeOff: Set<DayOfWeek>,
    val vacationEntitlement: Int,
    val vacationCarryover: Int,
)

data class MarkedDay(
    val date: LocalDate,
    val type: DayEntryType,
)

data class ResolvedDay(
    val date: LocalDate,
    val entry: DayEntryType?,
    val luxembourgHoliday: Holiday?,
    val germanHoliday: Holiday?,
    val display: DisplayKind,
    val contractWorkday: Boolean,
    val consumesVacation: Boolean,
    val consumesAusgleich: Boolean,
)

data class YearBalances(
    val vacationEntitlement: Int,
    val vacationCarryover: Int,
    val vacationTaken: Int,
    val vacationPlanned: Int,
    val ausgleichOwed: Int,
    val ausgleichTaken: Int,
    val ausgleichPlanned: Int,
) {
    val vacationRemaining: Int
        get() = vacationEntitlement + vacationCarryover - vacationTaken - vacationPlanned

    val ausgleichOpen: Int
        get() = ausgleichOwed - ausgleichTaken - ausgleichPlanned
}

object DayMath {
    fun monthGrid(year: Int, month: Int): List<List<LocalDate?>> {
        val first = LocalDate.of(year, month, 1)
        val lead = (first.dayOfWeek.value - DayOfWeek.MONDAY.value + 7) % 7
        val cells = MutableList<LocalDate?>(lead) { null }
        for (day in 1..first.lengthOfMonth()) {
            cells += LocalDate.of(year, month, day)
        }
        while (cells.size < 42) cells += null
        return cells.chunked(7)
    }

    fun resolveYear(
        year: Int,
        marks: List<MarkedDay>,
        settings: CalendarSettings,
    ): Map<LocalDate, ResolvedDay> {
        val luxembourg = HolidayCalendar.luxembourg(year).associateBy { it.date }
        val germany = HolidayCalendar.germany(settings.state, year).associateBy { it.date }
        val byDate = marks.filter { it.date.year == year }.associateBy { it.date }
        val start = LocalDate.of(year, 1, 1)
        val end = start.plusYears(1)
        val resolved = linkedMapOf<LocalDate, ResolvedDay>()
        var cursor = start
        while (cursor < end) {
            resolved[cursor] = resolveDay(cursor, byDate[cursor]?.type, settings, luxembourg, germany)
            cursor = cursor.plusDays(1)
        }
        return resolved
    }

    fun resolveDay(
        date: LocalDate,
        entry: DayEntryType?,
        settings: CalendarSettings,
        luxembourg: Map<LocalDate, Holiday>,
        germany: Map<LocalDate, Holiday>,
    ): ResolvedDay {
        val lu = luxembourg[date]
        val de = germany[date]
        val contractWorkday = date.dayOfWeek !in settings.partTimeOff
        val display = when {
            entry != null -> entry.toDisplay()
            lu != null -> DisplayKind.FEIERTAG
            !contractWorkday &&
                (date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY) ->
                DisplayKind.WOCHENENDE
            !contractWorkday -> DisplayKind.TEILZEIT
            else -> DisplayKind.BUERO
        }
        val alreadyFree = !contractWorkday || lu != null
        return ResolvedDay(
            date = date,
            entry = entry,
            luxembourgHoliday = lu,
            germanHoliday = de,
            display = display,
            contractWorkday = contractWorkday,
            consumesVacation = entry == DayEntryType.URLAUB && !alreadyFree,
            consumesAusgleich = entry == DayEntryType.AUSGLEICH && !alreadyFree,
        )
    }

    fun balances(
        year: Int,
        marks: List<MarkedDay>,
        settings: CalendarSettings,
        today: LocalDate,
    ): YearBalances {
        val days = resolveYear(year, marks, settings)
        var vacationTaken = 0
        var vacationPlanned = 0
        var ausgleichTaken = 0
        var ausgleichPlanned = 0
        for (day in days.values) {
            val planned = day.date > today
            if (day.consumesVacation) {
                if (planned) vacationPlanned++ else vacationTaken++
            }
            if (day.consumesAusgleich) {
                if (planned) ausgleichPlanned++ else ausgleichTaken++
            }
        }
        val owed = days.values.count { day ->
            day.luxembourgHoliday != null && !day.contractWorkday
        }
        return YearBalances(
            vacationEntitlement = settings.vacationEntitlement,
            vacationCarryover = settings.vacationCarryover,
            vacationTaken = vacationTaken,
            vacationPlanned = vacationPlanned,
            ausgleichOwed = owed,
            ausgleichTaken = ausgleichTaken,
            ausgleichPlanned = ausgleichPlanned,
        )
    }

    fun explanations(day: ResolvedDay, state: GermanState): List<String> {
        val lines = mutableListOf<String>()
        val lu = day.luxembourgHoliday
        val de = day.germanHoliday
        when {
            lu != null && de != null && lu.name == de.name ->
                lines += "Feiertag in Luxemburg und ${state.label}: ${lu.name}."
            lu != null && de != null ->
                lines += "Feiertag in Luxemburg: ${lu.name}. In ${state.label}: ${de.name}."
            lu != null ->
                lines += "Feiertag in Luxemburg: ${lu.name}."
            de != null ->
                lines += "Feiertag in ${state.label}: ${de.name}."
        }
        if (lu != null && !day.contractWorkday) {
            lines += "Der Feiertag fällt auf einen vertraglich freien Tag. Dafür steht dir ein Ausgleichstag zu."
        } else if (lu != null && day.entry == null) {
            lines += "Der Tag ist frei und mindert den Urlaub nicht."
        } else if (de != null && lu == null && day.contractWorkday && day.entry == null) {
            lines += "Am Arbeitsort Luxemburg ist das ein Arbeitstag."
        }
        when (day.entry) {
            DayEntryType.URLAUB ->
                lines += if (day.consumesVacation) {
                    "Zählt als Urlaubstag."
                } else {
                    "Mindert den Urlaub nicht, weil der Tag ohnehin frei ist."
                }
            DayEntryType.AUSGLEICH ->
                lines += if (day.consumesAusgleich) {
                    "Zählt als genommener Ausgleichstag."
                } else {
                    "Mindert das Ausgleichskonto nicht, weil der Tag ohnehin frei ist."
                }
            DayEntryType.HOMEOFFICE -> lines += "Eingetragen als Homeoffice."
            DayEntryType.DIENSTREISE -> lines += "Eingetragen als Dienstreise."
            DayEntryType.GLEITTAG -> lines += "Gleittag. Mindert den Urlaub nicht."
            DayEntryType.KRANKHEIT -> lines += "Krankheit. Mindert den Urlaub nicht."
            null -> Unit
        }
        if (lines.isEmpty()) {
            lines += when (day.display) {
                DisplayKind.WOCHENENDE -> "Wochenende."
                DisplayKind.TEILZEIT -> "Vertraglich frei."
                else -> "Arbeitstag in Luxemburg."
            }
        } else if (day.entry == null && day.display == DisplayKind.TEILZEIT && lu == null) {
            lines += "Vertraglich frei."
        }
        return lines
    }

    fun shiftMonth(year: Int, month: Int, delta: Int): YearMonth =
        YearMonth.of(year, month).plusMonths(delta.toLong())

    private fun DayEntryType.toDisplay(): DisplayKind = when (this) {
        DayEntryType.URLAUB -> DisplayKind.URLAUB
        DayEntryType.AUSGLEICH -> DisplayKind.AUSGLEICH
        DayEntryType.HOMEOFFICE -> DisplayKind.HOMEOFFICE
        DayEntryType.DIENSTREISE -> DisplayKind.DIENSTREISE
        DayEntryType.GLEITTAG -> DisplayKind.GLEITTAG
        DayEntryType.KRANKHEIT -> DisplayKind.KRANKHEIT
    }
}
