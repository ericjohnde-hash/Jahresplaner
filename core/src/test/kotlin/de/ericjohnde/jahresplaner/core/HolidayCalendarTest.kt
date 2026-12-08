package de.ericjohnde.jahresplaner.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class HolidayCalendarTest {
    @Test
    fun easterSundayMatchesKnownYears() {
        assertEquals(LocalDate.of(2024, 3, 31), HolidayCalendar.easterSunday(2024))
        assertEquals(LocalDate.of(2025, 4, 20), HolidayCalendar.easterSunday(2025))
        assertEquals(LocalDate.of(2026, 4, 5), HolidayCalendar.easterSunday(2026))
        assertEquals(LocalDate.of(2027, 3, 28), HolidayCalendar.easterSunday(2027))
        assertEquals(LocalDate.of(2028, 4, 16), HolidayCalendar.easterSunday(2028))
    }

    @Test
    fun luxembourg2026MatchesTheLabourCodeList() {
        assertEquals(
            listOf(
                "2026-01-01",
                "2026-04-06",
                "2026-05-01",
                "2026-05-09",
                "2026-05-14",
                "2026-05-25",
                "2026-06-23",
                "2026-08-15",
                "2026-11-01",
                "2026-12-25",
                "2026-12-26",
            ),
            HolidayCalendar.luxembourg(2026).map { it.date.toString() },
        )
    }

    @Test
    fun luxembourg2027MatchesTheLabourCodeList() {
        val holidays = HolidayCalendar.luxembourg(2027)
        assertEquals(
            listOf(
                "2027-01-01",
                "2027-03-29",
                "2027-05-01",
                "2027-05-06",
                "2027-05-09",
                "2027-05-17",
                "2027-06-23",
                "2027-08-15",
                "2027-11-01",
                "2027-12-25",
                "2027-12-26",
            ),
            holidays.map { it.date.toString() },
        )
        assertEquals("Ostermontag", holidays.first { it.date == LocalDate.of(2027, 3, 29) }.name)
        assertFalse(holidays.any { it.date == LocalDate.of(2027, 3, 26) })
    }

    @Test
    fun luxembourgBankHolidaysFollowTheBankingAgreement() {
        val bank2026 = HolidayCalendar.luxembourgBank(2026)
        assertEquals(listOf("2026-04-03", "2026-12-24"), bank2026.map { it.date.toString() })
        assertEquals("Karfreitag", bank2026[0].name)
        assertFalse(bank2026[0].afternoonOnly)
        assertEquals("Heiligabend", bank2026[1].name)
        assertTrue(bank2026[1].afternoonOnly)

        val bank2027 = HolidayCalendar.luxembourgBank(2027)
        assertEquals(LocalDate.of(2027, 3, 26), bank2027[0].date)
        assertEquals(DayOfWeek.FRIDAY, bank2027[0].date.dayOfWeek)
        assertEquals(LocalDate.of(2027, 12, 24), bank2027[1].date)
    }

    @Test
    fun everyStateIncludesTheNineNationalHolidaysIn2027() {
        val national = listOf(
            LocalDate.of(2027, 1, 1),
            LocalDate.of(2027, 3, 26),
            LocalDate.of(2027, 3, 29),
            LocalDate.of(2027, 5, 1),
            LocalDate.of(2027, 5, 6),
            LocalDate.of(2027, 5, 17),
            LocalDate.of(2027, 10, 3),
            LocalDate.of(2027, 12, 25),
            LocalDate.of(2027, 12, 26),
        )
        for (state in GermanState.entries) {
            val dates = HolidayCalendar.germany(state, 2027).map { it.date }
            for (day in national) {
                assertTrue("$state fehlt $day", day in dates)
            }
        }
    }

    @Test
    fun stateSpecificHolidays() {
        val rp = HolidayCalendar.germany(GermanState.RP, 2027)
        assertEquals("Fronleichnam", rp.first { it.date == LocalDate.of(2027, 5, 27) }.name)
        assertTrue(rp.any { it.date == LocalDate.of(2027, 11, 1) })
        assertFalse(rp.any { it.date.monthValue == 1 && it.date.dayOfMonth == 6 })
        assertFalse(rp.any { it.date == LocalDate.of(2027, 8, 15) })
        assertFalse(rp.any { it.date == LocalDate.of(2027, 10, 31) })

        val saxony = HolidayCalendar.germany(GermanState.SN, 2025)
        val repentance = saxony.first { it.name == "Buß- und Bettag" }
        assertEquals(LocalDate.of(2025, 11, 19), repentance.date)
        assertEquals(DayOfWeek.WEDNESDAY, repentance.date.dayOfWeek)
        assertFalse(saxony.any { it.name == "Fronleichnam" })
        assertTrue(saxony.any { it.date == LocalDate.of(2025, 10, 31) })

        assertTrue(HolidayCalendar.germany(GermanState.BE, 2027).any { it.date == LocalDate.of(2027, 3, 8) })
        assertFalse(HolidayCalendar.germany(GermanState.BE, 2027).any { it.date == LocalDate.of(2027, 11, 1) })
        assertTrue(HolidayCalendar.germany(GermanState.TH, 2027).any { it.date == LocalDate.of(2027, 9, 20) })
        assertTrue(HolidayCalendar.germany(GermanState.SL, 2027).any { it.date == LocalDate.of(2027, 8, 15) })
        assertFalse(HolidayCalendar.germany(GermanState.BY, 2027).any { it.date == LocalDate.of(2027, 8, 15) })

        assertEquals(11, rp.size)
        assertEquals(12, HolidayCalendar.germany(GermanState.BW, 2027).size)
        assertEquals(12, HolidayCalendar.germany(GermanState.SL, 2027).size)
        assertEquals(10, HolidayCalendar.germany(GermanState.BE, 2027).size)
        assertEquals(10, HolidayCalendar.germany(GermanState.HE, 2027).size)
        assertEquals(11, HolidayCalendar.germany(GermanState.SN, 2027).size)
    }

    @Test
    fun repentanceDayStaysInRange() {
        for (year in 2020..2040) {
            val day = HolidayCalendar.repentanceDay(year)
            assertEquals(DayOfWeek.WEDNESDAY, day.dayOfWeek)
            assertEquals(11, day.monthValue)
            assertTrue(day.dayOfMonth in 16..22)
        }
    }
}
