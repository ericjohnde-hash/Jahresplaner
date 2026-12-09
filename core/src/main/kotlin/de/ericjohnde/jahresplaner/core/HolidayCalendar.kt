package de.ericjohnde.jahresplaner.core

import java.time.DayOfWeek
import java.time.LocalDate

data class Holiday(
    val date: LocalDate,
    val name: String,
    val short: String,
    val afternoonOnly: Boolean = false,
)

/**
 * Gesetzliche Feiertage.
 *
 * Luxemburg: die elf Tage aus Art. L. 232-2 Code du travail. Karfreitag ist dort
 * kein gesetzlicher Feiertag. Fällt ein Feiertag auf Samstag oder Sonntag, zählt
 * [DayMath] ihn als Ersatztag und kürzt die Summe bei Teilzeit. Ein Feiertag auf
 * einem zusätzlichen freien Wochentag mindert den Urlaub nicht und legt keinen
 * weiteren Ersatztag an.
 *
 * Deutschland: die bundesweiten Feiertage plus die landesweiten. Gemeindliche
 * Feiertage fehlen, darunter Mariä Himmelfahrt in Teilen Bayerns, Fronleichnam
 * in Teilen Sachsens und Thüringens und das Augsburger Friedensfest.
 *
 * Bankfeiertage: Karfreitag und Heiligabend ab Mittag, Artikel 19.3.A.b der
 * Kollektivvereinbarung der Bankangestellten. Sie gelten nur, wenn sie in den
 * Einstellungen eingeschaltet sind, und erzeugen am Wochenende keinen Ausgleichstag.
 */
object HolidayCalendar {
    fun easterSunday(year: Int): LocalDate {
        val a = year % 19
        val b = year / 100
        val c = year % 100
        val d = b / 4
        val e = b % 4
        val f = (b + 8) / 25
        val g = (b - f + 1) / 3
        val h = (19 * a + b - d - g + 15) % 30
        val i = c / 4
        val k = c % 4
        val l = (32 + 2 * e + 2 * i - h - k) % 7
        val m = (a + 11 * h + 22 * l) / 451
        val month = (h + l - 7 * m + 114) / 31
        val day = (h + l - 7 * m + 114) % 31 + 1
        return LocalDate.of(year, month, day)
    }

    fun luxembourg(year: Int): List<Holiday> {
        val easter = easterSunday(year)
        return listOf(
            fixed(year, 1, 1, "Neujahr", "Neujahr"),
            movable(easter.plusDays(1), "Ostermontag", "Ostern"),
            fixed(year, 5, 1, "Tag der Arbeit", "1. Mai"),
            fixed(year, 5, 9, "Europatag", "Europa"),
            movable(easter.plusDays(39), "Christi Himmelfahrt", "Himmelf."),
            movable(easter.plusDays(50), "Pfingstmontag", "Pfingsten"),
            fixed(year, 6, 23, "Nationalfeiertag", "National"),
            fixed(year, 8, 15, "Mariä Himmelfahrt", "Mariä"),
            fixed(year, 11, 1, "Allerheiligen", "Allerh."),
            fixed(year, 12, 25, "1. Weihnachtstag", "Weihn."),
            fixed(year, 12, 26, "2. Weihnachtstag", "2. Weihn."),
        ).sortedBy { it.date }
    }

    fun luxembourgBank(year: Int): List<Holiday> {
        val easter = easterSunday(year)
        return listOf(
            movable(easter.minusDays(2), "Karfreitag", "Karfr."),
            Holiday(LocalDate.of(year, 12, 24), "Heiligabend", "ab 12", afternoonOnly = true),
        )
    }

    fun germany(state: GermanState, year: Int): List<Holiday> {
        val easter = easterSunday(year)
        val days = mutableListOf(
            fixed(year, 1, 1, "Neujahr", "Neujahr"),
            movable(easter.minusDays(2), "Karfreitag", "Karfr."),
            movable(easter.plusDays(1), "Ostermontag", "Ostern"),
            fixed(year, 5, 1, "Tag der Arbeit", "1. Mai"),
            movable(easter.plusDays(39), "Christi Himmelfahrt", "Himmelf."),
            movable(easter.plusDays(50), "Pfingstmontag", "Pfingsten"),
            fixed(year, 10, 3, "Tag der Deutschen Einheit", "Einheit"),
            fixed(year, 12, 25, "1. Weihnachtstag", "Weihn."),
            fixed(year, 12, 26, "2. Weihnachtstag", "2. Weihn."),
        )
        if (state in setOf(GermanState.BW, GermanState.BY, GermanState.ST)) {
            days += fixed(year, 1, 6, "Heilige Drei Könige", "Könige")
        }
        if (state in setOf(GermanState.BE, GermanState.MV)) {
            days += fixed(year, 3, 8, "Internationaler Frauentag", "Frauen")
        }
        if (state in setOf(
                GermanState.BW,
                GermanState.BY,
                GermanState.HE,
                GermanState.NW,
                GermanState.RP,
                GermanState.SL,
            )
        ) {
            days += movable(easter.plusDays(60), "Fronleichnam", "Fronleich.")
        }
        if (state == GermanState.SL) {
            days += fixed(year, 8, 15, "Mariä Himmelfahrt", "Mariä")
        }
        if (state == GermanState.TH) {
            days += fixed(year, 9, 20, "Weltkindertag", "Kinder")
        }
        if (state in setOf(
                GermanState.BB,
                GermanState.HB,
                GermanState.HH,
                GermanState.MV,
                GermanState.NI,
                GermanState.SN,
                GermanState.ST,
                GermanState.SH,
                GermanState.TH,
            )
        ) {
            days += fixed(year, 10, 31, "Reformationstag", "Reform.")
        }
        if (state in setOf(
                GermanState.BW,
                GermanState.BY,
                GermanState.NW,
                GermanState.RP,
                GermanState.SL,
            )
        ) {
            days += fixed(year, 11, 1, "Allerheiligen", "Allerh.")
        }
        if (state == GermanState.SN) {
            days += movable(repentanceDay(year), "Buß- und Bettag", "Bußtag")
        }
        return days.sortedBy { it.date }
    }

    /** Mittwoch vor dem 23. November, immer zwischen dem 16. und 22. November. */
    fun repentanceDay(year: Int): LocalDate {
        var date = LocalDate.of(year, 11, 22)
        while (date.dayOfWeek != DayOfWeek.WEDNESDAY) {
            date = date.minusDays(1)
        }
        return date
    }

    private fun fixed(year: Int, month: Int, day: Int, name: String, short: String): Holiday =
        Holiday(LocalDate.of(year, month, day), name, short)

    private fun movable(date: LocalDate, name: String, short: String): Holiday =
        Holiday(date, name, short)
}
