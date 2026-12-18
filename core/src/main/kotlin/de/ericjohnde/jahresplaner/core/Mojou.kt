package de.ericjohnde.jahresplaner.core

import java.time.LocalDate
import java.time.YearMonth

data class MojouPunch(
    val inbound: String?,
    val outbound: String?,
    val remark: String?,
    val reason: String?,
)

data class MojouDay(
    val date: LocalDate,
    val calendarWeek: Int? = null,
    val remark: String? = null,
    val absenceReason: String? = null,
    val targetMinutes: Int? = null,
    val dayBalanceMinutes: Int? = null,
    val actualMinutes: Int? = null,
    val pauseMinutes: Int? = null,
    val balanceMinutes: Int? = null,
    val saturdayBonusMinutes: Int? = null,
    val holidayBonusMinutes: Int? = null,
    val overtimeAvailableMinutes: Int? = null,
    val remainingVacationMinutes: Int? = null,
    val residualVacationMinutes: Int? = null,
    val overtimeUnusedMinutes: Int? = null,
    val overtimeUsedMinutes: Int? = null,
    val punches: List<MojouPunch> = emptyList(),
)

data class MojouJournal(
    val period: YearMonth?,
    val days: List<MojouDay>,
)

data class OvertimeSummary(
    val asOf: LocalDate?,
    val periodStart: LocalDate?,
    val periodEnd: LocalDate?,
    val balanceMinutes: Int?,
    val lastDayBalanceMinutes: Int?,
    val overtimeAvailableMinutes: Int?,
    val overtimeUnusedMinutes: Int?,
    val overtimeUsedMinutes: Int?,
    val germanyDays: Int,
    val gleittage: Int,
)

object MojouHours {
    private val clock = Regex("^(-)?(\\d+)\\.(\\d{2})$")

    fun parse(raw: String?): Int? {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return null
        val match = clock.matchEntire(text) ?: return null
        val sign = if (match.groupValues[1] == "-") -1 else 1
        val hours = match.groupValues[2].toInt()
        val minutes = match.groupValues[3].toInt()
        return sign * (hours * 60 + minutes)
    }

    fun format(minutes: Int?): String {
        if (minutes == null) return "—"
        val sign = if (minutes < 0) "-" else ""
        val abs = kotlin.math.abs(minutes)
        return "%s%d:%02d".format(sign, abs / 60, abs % 60)
    }
}

object MojouMapper {
    fun toMarkedDay(day: MojouDay): MarkedDay? {
        val mapped = mapAbsence(day.absenceReason) ?: return null
        return MarkedDay(day.date, mapped.first, mapped.second)
    }

    fun mapAbsence(reason: String?): Pair<DayEntryType, WorkPlace?>? {
        val text = reason?.trim().orEmpty()
        if (text.isEmpty()) return null
        val lower = text.lowercase()
        return when {
            lower.startsWith("urlaub") -> DayEntryType.URLAUB to null
            lower.startsWith("gleit") -> DayEntryType.GLEITTAG to null
            lower.startsWith("krank") -> DayEntryType.KRANKHEIT to null
            lower.startsWith("ausgleich") -> DayEntryType.AUSGLEICH to null
            lower.startsWith("dienstreise") -> DayEntryType.DIENSTREISE to placeFromReason(text)
            isHomeOffice(lower) -> DayEntryType.HOMEOFFICE to placeFromReason(text)
            else -> null
        }
    }

    fun marksToInsert(days: List<MojouDay>, existingDates: Set<LocalDate>): List<MarkedDay> {
        return days.mapNotNull { day ->
            if (day.date in existingDates) return@mapNotNull null
            toMarkedDay(day)
        }
    }

    fun overtime(days: List<MojouDay>): OvertimeSummary {
        val chronological = days.sortedBy { it.date }
        val last = chronological.lastOrNull { it.balanceMinutes != null }
        return OvertimeSummary(
            asOf = last?.date,
            periodStart = chronological.firstOrNull()?.date,
            periodEnd = chronological.lastOrNull()?.date,
            balanceMinutes = last?.balanceMinutes,
            lastDayBalanceMinutes = last?.dayBalanceMinutes,
            overtimeAvailableMinutes = last?.overtimeAvailableMinutes,
            overtimeUnusedMinutes = last?.overtimeUnusedMinutes,
            overtimeUsedMinutes = last?.overtimeUsedMinutes,
            germanyDays = chronological.count { mapAbsence(it.absenceReason)?.second == WorkPlace.GERMANY },
            gleittage = chronological.count { mapAbsence(it.absenceReason)?.first == DayEntryType.GLEITTAG },
        )
    }

    fun quotaPercent(used: Int, limit: Int): Int {
        if (limit <= 0) return 0
        return (used * 100 + limit / 2) / limit
    }

    fun punchLabel(day: MojouDay): String? {
        val pairs = day.punches.mapNotNull { punch ->
            if (punch.inbound == null && punch.outbound == null) {
                null
            } else {
                "${punch.inbound ?: "—"}–${punch.outbound ?: "—"}"
            }
        }
        return pairs.takeIf { it.isNotEmpty() }?.joinToString(" · ")
    }

    private fun isHomeOffice(lower: String): Boolean {
        return lower.startsWith("home office") || lower.startsWith("homeoffice")
    }

    private fun placeFromReason(reason: String): WorkPlace {
        val lower = reason.lowercase()
        return when {
            looksThird(lower) -> WorkPlace.THIRD
            looksGermany(lower) -> WorkPlace.GERMANY
            else -> WorkPlace.LUXEMBOURG
        }
    }

    private fun looksGermany(lower: String): Boolean {
        return lower.contains("deutschland") ||
            lower.contains("germany") ||
            Regex("""(?:^|[\s(])de\*?(?:$|[\s)])""").containsMatchIn(lower) ||
            lower.contains("de*")
    }

    private fun looksThird(lower: String): Boolean {
        return lower.contains("dritt") || lower.contains("third")
    }
}
