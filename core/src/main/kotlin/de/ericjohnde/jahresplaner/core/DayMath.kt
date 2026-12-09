package de.ericjohnde.jahresplaner.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

enum class DayEntryType(val label: String, val short: String) {
    URLAUB("Urlaub", "Urlaub"),
    AUSGLEICH("Ausgleich", "Ausgl."),
    HOMEOFFICE("Homeoffice", "HO"),
    DIENSTREISE("Dienstreise", "Reise"),
    GLEITTAG("Gleittag", "Gleit"),
    KRANKHEIT("Krankheit", "Krank"),
}

enum class WorkPlace(val label: String) {
    LUXEMBOURG("Luxemburg"),
    GERMANY("Deutschland"),
    THIRD("Drittstaat"),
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
    BANK,
    KAUF,
}

data class CalendarSettings(
    val state: GermanState,
    val partTimeOff: Set<DayOfWeek>,
    val vacationEntitlement: Double,
    val vacationCarryover: Double,
    val flexHours: Int = 0,
    val flexHoursPerDay: Int = 8,
    val outsideDayLimit: Int = 34,
    val schoolInLuxembourg: Boolean = false,
    val bankHolidays: Boolean = false,
    val bridgeFreeDays: Int = 4,
    val purchaseStart: LocalDate? = null,
    val purchaseDays: Int = 1,
    val homeOfficeWeekdays: Set<DayOfWeek> = emptySet(),
    val homeOfficeExcluded: Set<LocalDate> = emptySet(),
) {
    val schoolRegion: String
        get() = if (schoolInLuxembourg) "LU" else state.name

    val outsideWarningAt: Int
        get() = (outsideDayLimit - 4).coerceAtLeast(0)
}

data class MarkedDay(
    val date: LocalDate,
    val type: DayEntryType,
    val place: WorkPlace? = null,
    val minutes: Int? = null,
    val halfDay: Boolean = false,
)

data class ResolvedDay(
    val date: LocalDate,
    val entry: DayEntryType?,
    val place: WorkPlace?,
    val minutes: Int?,
    val luxembourgHoliday: Holiday?,
    val germanHoliday: Holiday?,
    val bankHoliday: Holiday?,
    val purchasedVacation: Boolean,
    val display: DisplayKind,
    val contractWorkday: Boolean,
    val consumesVacation: Boolean,
    val consumesAusgleich: Boolean,
    val outsidePlace: WorkPlace?,
    val schoolClosed: Boolean,
    val customSchoolClosure: Boolean,
    val consumesFlexHours: Int,
    val halfDay: Boolean = false,
    val presetHomeOffice: Boolean = false,
    val homeOfficeRule: Boolean = false,
    val homeOfficeExcluded: Boolean = false,
)

data class YearBalances(
    val vacationEntitlement: Double,
    val vacationCarryover: Double,
    val vacationTaken: Double,
    val vacationPlanned: Double,
    val ausgleichOwed: Double,
    val ausgleichTaken: Int,
    val ausgleichPlanned: Int,
    val germanyTaken: Int,
    val germanyPlanned: Int,
    val thirdTaken: Int,
    val thirdPlanned: Int,
    val outsideDayLimit: Int,
    val outsideWarningAt: Int,
    val flexHoursRemaining: Int,
    val flexDays: Int,
    val purchaseDays: Int,
    val purchaseTaken: Int,
    val purchasePlanned: Int,
) {
    val vacationRemaining: Double
        get() = vacationEntitlement + vacationCarryover - vacationTaken - vacationPlanned

    val ausgleichOpen: Double
        get() = ausgleichOwed - ausgleichTaken - ausgleichPlanned

    val germanyDays: Int
        get() = germanyTaken + germanyPlanned

    val thirdDays: Int
        get() = thirdTaken + thirdPlanned

    val outsideDays: Int
        get() = germanyDays + thirdDays

    val outsidePlanned: Int
        get() = germanyPlanned + thirdPlanned
}

data class BridgeSuggestion(
    val vacationDays: List<LocalDate>,
    val freeFrom: LocalDate,
    val freeUntil: LocalDate,
    val duringSchoolHoliday: Boolean,
) {
    val freeDayCount: Int
        get() = ChronoUnit.DAYS.between(freeFrom, freeUntil).toInt() + 1
}

object DayMath {
    const val OUTSIDE_MINUTE_THRESHOLD = 30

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

    fun weeklyWorkdays(partTimeOff: Set<DayOfWeek>): Int =
        (DayOfWeek.values().size - partTimeOff.size).coerceIn(0, 5)

    /** Anteil an einer Fünftagewoche. Vier Arbeitstage sind 0,8. Mehr als fünf erhöht den Anteil nicht. */
    fun workdayShare(partTimeOff: Set<DayOfWeek>): Double = weeklyWorkdays(partTimeOff) / 5.0

    fun scaleByWorkdays(days: Double, partTimeOff: Set<DayOfWeek>): Double {
        val tenths = kotlin.math.round(days * 10.0).toInt()
        return tenths * weeklyWorkdays(partTimeOff) / 50.0
    }

    fun formatDays(value: Double): String {
        val negative = value < -0.001
        val tenths = kotlin.math.round(kotlin.math.abs(value) * 10.0).toInt()
        val body = when {
            tenths % 10 == 0 -> (tenths / 10).toString()
            tenths % 10 == 5 -> "${tenths / 10},5"
            else -> "${tenths / 10},${tenths % 10}"
        }
        return if (negative && tenths != 0) "-$body" else body
    }

    fun resolveYear(
        year: Int,
        marks: List<MarkedDay>,
        settings: CalendarSettings,
        extraClosures: Set<LocalDate> = emptySet(),
        today: LocalDate = LocalDate.MAX,
    ): Map<LocalDate, ResolvedDay> {
        val luxembourg = HolidayCalendar.luxembourg(year).associateBy { it.date }
        val germany = HolidayCalendar.germany(settings.state, year).associateBy { it.date }
        val bank = if (settings.bankHolidays) {
            HolidayCalendar.luxembourgBank(year).associateBy { it.date }
        } else {
            emptyMap()
        }
        val purchased = purchasedVacationDates(settings).filter { it.year == year }.toSet()
        val byDate = marks.filter { it.date.year == year }.associateBy { it.date }
        val start = LocalDate.of(year, 1, 1)
        val end = start.plusYears(1)
        val resolved = linkedMapOf<LocalDate, ResolvedDay>()
        var cursor = start
        while (cursor < end) {
            resolved[cursor] = resolveDay(
                date = cursor,
                mark = byDate[cursor],
                settings = settings,
                luxembourg = luxembourg,
                germany = germany,
                bank = bank,
                purchased = cursor in purchased,
                extraClosures = extraClosures,
                today = today,
            )
            cursor = cursor.plusDays(1)
        }
        return resolved
    }

    fun resolveDay(
        date: LocalDate,
        mark: MarkedDay?,
        settings: CalendarSettings,
        luxembourg: Map<LocalDate, Holiday>,
        germany: Map<LocalDate, Holiday>,
        bank: Map<LocalDate, Holiday> = emptyMap(),
        purchased: Boolean = false,
        extraClosures: Set<LocalDate> = emptySet(),
        today: LocalDate = LocalDate.MAX,
    ): ResolvedDay {
        val lu = luxembourg[date]
        val de = germany[date]
        val bankHoliday = bank[date]
        val fullBankDay = bankHoliday != null && !bankHoliday.afternoonOnly
        val contractWorkday = date.dayOfWeek !in settings.partTimeOff
        val homeOfficeRule = contractWorkday &&
            lu == null &&
            !fullBankDay &&
            !purchased &&
            !date.isBefore(today) &&
            date.dayOfWeek in settings.homeOfficeWeekdays
        val homeOfficeExcluded = homeOfficeRule && date in settings.homeOfficeExcluded
        val preset = mark == null && homeOfficeRule && !homeOfficeExcluded
        val effectiveMark = when {
            mark != null -> mark
            preset -> MarkedDay(date, DayEntryType.HOMEOFFICE, WorkPlace.GERMANY)
            else -> null
        }
        val entry = effectiveMark?.type
        val display = when {
            purchased && (entry == null || entry == DayEntryType.URLAUB) -> DisplayKind.KAUF
            entry != null -> entry.toDisplay()
            lu != null -> DisplayKind.FEIERTAG
            fullBankDay -> DisplayKind.BANK
            !contractWorkday &&
                (date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY) ->
                DisplayKind.WOCHENENDE
            !contractWorkday -> DisplayKind.TEILZEIT
            else -> DisplayKind.BUERO
        }
        val alreadyFree = !contractWorkday || lu != null || fullBankDay || purchased
        val place = effectivePlace(effectiveMark)
        val outside = outsidePlace(effectiveMark, place)
        val halfDay = mark?.type == DayEntryType.URLAUB && mark.halfDay
        val consumesFlex = entry == DayEntryType.GLEITTAG && !alreadyFree
        return ResolvedDay(
            date = date,
            entry = entry,
            place = place,
            minutes = effectiveMark?.minutes,
            luxembourgHoliday = lu,
            germanHoliday = de,
            bankHoliday = bankHoliday,
            purchasedVacation = purchased,
            display = display,
            contractWorkday = contractWorkday,
            consumesVacation = entry == DayEntryType.URLAUB && !alreadyFree,
            consumesAusgleich = entry == DayEntryType.AUSGLEICH && !alreadyFree,
            outsidePlace = outside,
            schoolClosed = SchoolCalendar.isClosed(settings.schoolRegion, date, extraClosures),
            customSchoolClosure = date in extraClosures,
            consumesFlexHours = if (consumesFlex) settings.flexHoursPerDay else 0,
            halfDay = halfDay,
            presetHomeOffice = preset,
            homeOfficeRule = homeOfficeRule,
            homeOfficeExcluded = homeOfficeExcluded && mark == null,
        )
    }

    fun balances(
        year: Int,
        marks: List<MarkedDay>,
        settings: CalendarSettings,
        today: LocalDate,
        extraClosures: Set<LocalDate> = emptySet(),
    ): YearBalances {
        val days = resolveYear(year, marks, settings, extraClosures, today)
        var vacationTakenHalves = 0
        var vacationPlannedHalves = 0
        var ausgleichTaken = 0
        var ausgleichPlanned = 0
        var germanyTaken = 0
        var germanyPlanned = 0
        var thirdTaken = 0
        var thirdPlanned = 0
        var flexDays = 0
        var flexHoursUsed = 0
        var purchaseTaken = 0
        var purchasePlanned = 0
        for (day in days.values) {
            val planned = day.date > today
            if (day.purchasedVacation) {
                if (planned) purchasePlanned++ else purchaseTaken++
            }
            if (day.consumesVacation) {
                val halves = if (day.halfDay) 1 else 2
                if (planned) vacationPlannedHalves += halves else vacationTakenHalves += halves
            }
            if (day.consumesAusgleich) {
                if (planned) ausgleichPlanned++ else ausgleichTaken++
            }
            when (day.outsidePlace) {
                WorkPlace.GERMANY -> if (planned) germanyPlanned++ else germanyTaken++
                WorkPlace.THIRD -> if (planned) thirdPlanned++ else thirdTaken++
                else -> Unit
            }
            if (day.consumesFlexHours > 0) {
                flexDays++
                flexHoursUsed += day.consumesFlexHours
            }
        }
        val weekendHolidays = days.values.count { day ->
            day.luxembourgHoliday != null &&
                (day.date.dayOfWeek == DayOfWeek.SATURDAY || day.date.dayOfWeek == DayOfWeek.SUNDAY)
        }
        return YearBalances(
            vacationEntitlement = scaleByWorkdays(settings.vacationEntitlement, settings.partTimeOff),
            vacationCarryover = settings.vacationCarryover,
            vacationTaken = vacationTakenHalves / 2.0,
            vacationPlanned = vacationPlannedHalves / 2.0,
            ausgleichOwed = scaleByWorkdays(weekendHolidays.toDouble(), settings.partTimeOff),
            ausgleichTaken = ausgleichTaken,
            ausgleichPlanned = ausgleichPlanned,
            germanyTaken = germanyTaken,
            germanyPlanned = germanyPlanned,
            thirdTaken = thirdTaken,
            thirdPlanned = thirdPlanned,
            outsideDayLimit = settings.outsideDayLimit,
            outsideWarningAt = settings.outsideWarningAt,
            flexHoursRemaining = settings.flexHours - flexHoursUsed,
            flexDays = flexDays,
            purchaseDays = if (settings.purchaseStart == null) 0 else settings.purchaseDays.coerceIn(1, 20),
            purchaseTaken = purchaseTaken,
            purchasePlanned = purchasePlanned,
        )
    }

    fun bridges(
        days: Collection<ResolvedDay>,
        today: LocalDate,
        minimumFreeDaysPerVacationDay: Int = 4,
    ): List<BridgeSuggestion> {
        val byDate = days.associateBy { it.date }
        val sorted = days.sortedBy { it.date }
        val runs = mutableListOf<List<ResolvedDay>>()
        val current = mutableListOf<ResolvedDay>()
        for (day in sorted) {
            if (isAlreadyFree(day)) {
                current += day
            } else if (current.isNotEmpty()) {
                runs += current.toList()
                current.clear()
            }
        }
        if (current.isNotEmpty()) runs += current.toList()

        val suggestions = linkedMapOf<List<LocalDate>, BridgeSuggestion>()
        for (run in runs) {
            if (!isInterestingFreeRun(run)) continue
            for (count in 1..2) {
                addBridge(suggestions, byDate, run, count, before = true, today = today)
                addBridge(suggestions, byDate, run, count, before = false, today = today)
            }
        }
        return suggestions.values
            .filter { it.freeDayCount >= minimumFreeDaysPerVacationDay * it.vacationDays.size }
            .sortedWith(
                compareByDescending<BridgeSuggestion> { it.freeDayCount.toDouble() / it.vacationDays.size }
                    .thenBy { it.vacationDays.first() },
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
        val bank = day.bankHoliday
        if (bank != null && bank.afternoonOnly) {
            lines += if (day.contractWorkday) {
                "Bankfeiertag: ${bank.name}, ab Mittag. Der Vormittag bleibt ein Arbeitstag."
            } else {
                "Bankfeiertag: ${bank.name}, ab Mittag. Es entsteht kein Ausgleichstag."
            }
        } else if (bank != null && !day.contractWorkday) {
            lines += "Bankfeiertag: ${bank.name}. Er mindert den Urlaub nicht. Es entsteht kein Ausgleichstag."
        } else if (bank != null && day.entry == null) {
            lines += "Bankfeiertag: ${bank.name}. Der Tag ist frei und mindert den Urlaub nicht."
        } else if (bank != null) {
            lines += "Bankfeiertag: ${bank.name}."
        }
        if (day.purchasedVacation) {
            lines += "Gekaufter Urlaub. Fest ab dem Startdatum gelegt, mindert den Urlaub nicht."
        }
        if (lu != null && !day.contractWorkday) {
            val partTimeWeekday = day.date.dayOfWeek != DayOfWeek.SATURDAY &&
                day.date.dayOfWeek != DayOfWeek.SUNDAY
            lines += if (partTimeWeekday) {
                "Der Feiertag fällt auf einen freien Teilzeittag. Er mindert den Urlaub nicht und legt keinen weiteren Ersatztag an. Der Teilzeitanteil steckt in den Ersatztagen des Jahres."
            } else {
                "Der Feiertag fällt auf einen Samstag oder Sonntag. Er mindert den Urlaub nicht und zählt bei den Ersatztagen."
            }
        } else if (lu != null && day.entry == null) {
            lines += "Der Tag ist frei und mindert den Urlaub nicht."
        } else if (
            de != null && lu == null && day.contractWorkday && day.entry == null &&
            day.bankHoliday?.afternoonOnly != false
        ) {
            lines += "Am Arbeitsort Luxemburg ist das ein Arbeitstag."
        }
        when (day.entry) {
            DayEntryType.URLAUB ->
                lines += when {
                    day.halfDay && day.consumesVacation -> "Zählt als halber Urlaubstag."
                    day.halfDay -> "Halber Urlaubstag. Mindert den Urlaub nicht, weil der Tag ohnehin frei ist."
                    day.consumesVacation -> "Zählt als Urlaubstag."
                    else -> "Mindert den Urlaub nicht, weil der Tag ohnehin frei ist."
                }
            DayEntryType.AUSGLEICH ->
                lines += if (day.consumesAusgleich) {
                    "Zählt als genommener Ausgleichstag."
                } else {
                    "Mindert das Ausgleichskonto nicht, weil der Tag ohnehin frei ist."
                }
            DayEntryType.HOMEOFFICE,
            DayEntryType.DIENSTREISE,
            -> {
                if (day.presetHomeOffice) {
                    lines += "Vorbelegt als Homeoffice, weil dieser Wochentag ab heute so eingestellt ist."
                }
                lines += outsideExplanation(day)
            }
            DayEntryType.GLEITTAG -> {
                lines += "Gleittag. Mindert den Urlaub nicht."
                if (day.consumesFlexHours > 0) {
                    lines += "Verbraucht ${day.consumesFlexHours} Stunden Gleitzeit."
                }
            }
            DayEntryType.KRANKHEIT -> lines += "Krankheit. Mindert den Urlaub nicht."
            null ->
                if (day.homeOfficeExcluded) {
                    lines += "Die Homeoffice-Vorbelegung ist für diesen Tag aufgehoben."
                }
        }
        if (day.schoolClosed) lines += "Schule geschlossen."
        if (lines.isEmpty()) {
            lines += when (day.display) {
                DisplayKind.WOCHENENDE -> "Wochenende."
                DisplayKind.TEILZEIT -> "Vertraglich frei."
                else -> "Arbeitstag in Luxemburg."
            }
        } else if (day.entry == null && day.display == DisplayKind.TEILZEIT && lu == null) {
            lines += "Vertraglich frei."
        } else if (day.entry == null && day.display == DisplayKind.BUERO && lines.none { it.startsWith("Arbeitstag") }) {
            lines += "Arbeitstag in Luxemburg."
        }
        return lines
    }

    fun purchasedVacationDates(settings: CalendarSettings): List<LocalDate> {
        val start = settings.purchaseStart ?: return emptyList()
        val wanted = settings.purchaseDays.coerceIn(1, 20)
        val limit = start.plusDays(400)
        val years = start.year..limit.year
        val holidays = years.flatMap { HolidayCalendar.luxembourg(it) }.map { it.date }.toSet()
        val bankDays = if (settings.bankHolidays) {
            years.flatMap { HolidayCalendar.luxembourgBank(it) }
                .filter { !it.afternoonOnly }
                .map { it.date }
                .toSet()
        } else {
            emptySet()
        }
        val found = mutableListOf<LocalDate>()
        var cursor = start
        while (found.size < wanted && !cursor.isAfter(limit)) {
            val workday = cursor.dayOfWeek !in settings.partTimeOff
            if (workday && cursor !in holidays && cursor !in bankDays) found += cursor
            cursor = cursor.plusDays(1)
        }
        return found
    }

    fun shiftMonth(year: Int, month: Int, delta: Int): YearMonth =
        YearMonth.of(year, month).plusMonths(delta.toLong())

    fun effectivePlace(mark: MarkedDay?): WorkPlace? {
        if (mark == null) return null
        if (mark.type != DayEntryType.HOMEOFFICE && mark.type != DayEntryType.DIENSTREISE) return null
        return mark.place ?: WorkPlace.GERMANY
    }

    fun outsidePlace(mark: MarkedDay?, place: WorkPlace? = effectivePlace(mark)): WorkPlace? {
        if (mark == null || place == null || place == WorkPlace.LUXEMBOURG) return null
        if (mark.type != DayEntryType.HOMEOFFICE && mark.type != DayEntryType.DIENSTREISE) return null
        val minutes = mark.minutes
        if (minutes != null && minutes < OUTSIDE_MINUTE_THRESHOLD) return null
        return place
    }

    private fun outsideExplanation(day: ResolvedDay): String = when (day.outsidePlace) {
        WorkPlace.GERMANY -> "Zählt als Tag in Deutschland."
        WorkPlace.THIRD -> "Zählt als Tag im Drittstaat."
        else -> when {
            day.place == WorkPlace.LUXEMBOURG ->
                "Zählt nicht gegen die Tage außerhalb Luxemburgs. Der Ort ist Luxemburg."
            day.minutes != null && day.minutes < OUTSIDE_MINUTE_THRESHOLD ->
                "Zählt nicht gegen die Tage außerhalb Luxemburgs. Unter 30 Minuten."
            else -> "Zählt nicht gegen die Tage außerhalb Luxemburgs."
        }
    }

    private fun isAlreadyFree(day: ResolvedDay): Boolean {
        if (!day.contractWorkday || day.luxembourgHoliday != null) return true
        if (day.bankHoliday?.afternoonOnly == false) return true
        if (day.purchasedVacation) return true
        return (day.entry == DayEntryType.URLAUB && !day.halfDay) ||
            day.entry == DayEntryType.AUSGLEICH ||
            day.entry == DayEntryType.GLEITTAG ||
            day.entry == DayEntryType.KRANKHEIT
    }

    private fun needsVacation(day: ResolvedDay): Boolean =
        day.contractWorkday &&
            day.luxembourgHoliday == null &&
            day.bankHoliday?.afternoonOnly != false &&
            !day.purchasedVacation &&
            (day.entry == null || day.presetHomeOffice)

    private fun isInterestingFreeRun(run: List<ResolvedDay>): Boolean {
        val holiday = run.any { it.luxembourgHoliday != null }
        val onlyWeekend = run.all {
            it.date.dayOfWeek == DayOfWeek.SATURDAY || it.date.dayOfWeek == DayOfWeek.SUNDAY
        }
        return holiday || !onlyWeekend
    }

    private fun addBridge(
        suggestions: MutableMap<List<LocalDate>, BridgeSuggestion>,
        byDate: Map<LocalDate, ResolvedDay>,
        run: List<ResolvedDay>,
        count: Int,
        before: Boolean,
        today: LocalDate,
    ) {
        val anchor = if (before) run.first().date else run.last().date
        val vacationDays = (1..count).map { offset ->
            if (before) anchor.minusDays(offset.toLong()) else anchor.plusDays(offset.toLong())
        }.sorted()
        if (vacationDays.any { it < today }) return
        if (vacationDays.any { byDate[it]?.let(::needsVacation) != true }) return
        val seed = vacationDays.toMutableSet()
        run.forEach { seed += it.date }
        var from = seed.min()
        var until = seed.max()
        while (byDate[from.minusDays(1)]?.let(::isAlreadyFree) == true) from = from.minusDays(1)
        while (byDate[until.plusDays(1)]?.let(::isAlreadyFree) == true) until = until.plusDays(1)
        val freeDays = ChronoUnit.DAYS.between(from, until).toInt() + 1
        if (freeDays < count + 2) return
        val duringSchool = vacationDays.any { byDate[it]?.schoolClosed == true }
        suggestions.putIfAbsent(
            vacationDays,
            BridgeSuggestion(vacationDays, from, until, duringSchool),
        )
    }

    private fun DayEntryType.toDisplay(): DisplayKind = when (this) {
        DayEntryType.URLAUB -> DisplayKind.URLAUB
        DayEntryType.AUSGLEICH -> DisplayKind.AUSGLEICH
        DayEntryType.HOMEOFFICE -> DisplayKind.HOMEOFFICE
        DayEntryType.DIENSTREISE -> DisplayKind.DIENSTREISE
        DayEntryType.GLEITTAG -> DisplayKind.GLEITTAG
        DayEntryType.KRANKHEIT -> DisplayKind.KRANKHEIT
    }
}
