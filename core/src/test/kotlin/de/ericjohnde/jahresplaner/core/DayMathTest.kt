package de.ericjohnde.jahresplaner.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class DayMathTest {
    private val today = LocalDate.of(2026, 12, 8)
    private val weekdaysOff = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)

    private fun settings(
        state: GermanState = GermanState.RP,
        off: Set<DayOfWeek> = weekdaysOff,
        entitlement: Int = 26,
        carryover: Int = 2,
    ) = CalendarSettings(state, off, entitlement, carryover)

    @Test
    fun december2026StartsOnTuesday() {
        val grid = DayMath.monthGrid(2026, 12)
        assertEquals(6, grid.size)
        assertEquals(null, grid[0][0])
        assertEquals(LocalDate.of(2026, 12, 1), grid[0][1])
        assertEquals(LocalDate.of(2026, 12, 8), grid[1][1])
    }

    @Test
    fun january2027StartsOnFriday() {
        val grid = DayMath.monthGrid(2027, 1)
        assertEquals(LocalDate.of(2027, 1, 1), grid[0][4])
    }

    @Test
    fun vacationOnAWorkdayCountsAndWeekendDoesNot() {
        val marks = listOf(
            MarkedDay(LocalDate.of(2027, 12, 24), DayEntryType.URLAUB),
            MarkedDay(LocalDate.of(2027, 12, 25), DayEntryType.URLAUB),
            MarkedDay(LocalDate.of(2026, 1, 2), DayEntryType.URLAUB),
        )
        val balances = DayMath.balances(2027, marks, settings(), today)
        assertEquals(1, balances.vacationPlanned)
        assertEquals(0, balances.vacationTaken)
        assertEquals(27, balances.vacationRemaining)

        val past = DayMath.balances(2026, marks, settings(), today)
        assertEquals(1, past.vacationTaken)
        assertEquals(0, past.vacationPlanned)
    }

    @Test
    fun todayCountsAsTaken() {
        val marks = listOf(MarkedDay(today, DayEntryType.URLAUB))
        val balances = DayMath.balances(2026, marks, settings(), today)
        assertEquals(1, balances.vacationTaken)
        assertEquals(0, balances.vacationPlanned)
    }

    @Test
    fun germanOnlyHolidayStillConsumesVacation() {
        val goodFriday = LocalDate.of(2027, 3, 26)
        val balances = DayMath.balances(
            2027,
            listOf(MarkedDay(goodFriday, DayEntryType.URLAUB)),
            settings(),
            today,
        )
        assertEquals(1, balances.vacationPlanned)
    }

    @Test
    fun luxembourgHolidayDoesNotConsumeVacation() {
        val easterMonday = LocalDate.of(2027, 3, 29)
        val balances = DayMath.balances(
            2027,
            listOf(MarkedDay(easterMonday, DayEntryType.URLAUB)),
            settings(),
            today,
        )
        assertEquals(0, balances.vacationPlanned)
    }

    @Test
    fun partTimeDayDoesNotConsumeVacation() {
        val wednesday = LocalDate.of(2027, 3, 24)
        val balances = DayMath.balances(
            2027,
            listOf(MarkedDay(wednesday, DayEntryType.URLAUB)),
            settings(off = weekdaysOff + DayOfWeek.WEDNESDAY),
            today,
        )
        assertEquals(0, balances.vacationPlanned)
    }

    @Test
    fun compensatoryDaysFollowContractFreeLuxembourgHolidays() {
        val balances = DayMath.balances(2027, emptyList(), settings(), today)
        assertEquals(5, balances.ausgleichOwed)
        assertEquals(5, balances.ausgleichOpen)

        val taken = DayMath.balances(
            2027,
            listOf(
                MarkedDay(LocalDate.of(2027, 5, 10), DayEntryType.AUSGLEICH),
                MarkedDay(LocalDate.of(2027, 5, 9), DayEntryType.AUSGLEICH),
            ),
            settings(),
            today,
        )
        assertEquals(1, taken.ausgleichPlanned)
        assertEquals(4, taken.ausgleichOpen)
    }

    @Test
    fun manualEntryWinsOverHolidayDisplay() {
        val ascension = LocalDate.of(2027, 5, 6)
        val year = DayMath.resolveYear(2027, listOf(MarkedDay(ascension, DayEntryType.URLAUB)), settings())
        val day = year.getValue(ascension)
        assertEquals(DisplayKind.URLAUB, day.display)
        assertEquals("Christi Himmelfahrt", day.luxembourgHoliday?.name)
        assertFalse(day.consumesVacation)
        assertTrue(day.explanations().any { it.contains("ohnehin frei") })
    }

    @Test
    fun rhinelandPalatinateGoodFridayStaysALuxembourgWorkday() {
        val goodFriday = LocalDate.of(2027, 3, 26)
        val day = DayMath.resolveYear(2027, emptyList(), settings()).getValue(goodFriday)
        assertEquals(DisplayKind.BUERO, day.display)
        assertEquals("Karfreitag", day.germanHoliday?.name)
        assertEquals(null, day.luxembourgHoliday)
        val lines = DayMath.explanations(day, GermanState.RP)
        assertTrue(lines.any { it.contains("Rheinland-Pfalz") })
        assertTrue(lines.any { it.contains("Arbeitstag") })
    }

    private fun ResolvedDay.explanations(): List<String> = DayMath.explanations(this, GermanState.RP)
}
