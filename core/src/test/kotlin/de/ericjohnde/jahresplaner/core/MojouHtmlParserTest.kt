package de.ericjohnde.jahresplaner.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class MojouHtmlParserTest {
    private val html = javaClass.getResourceAsStream("/mojoudata.html")!!
        .bufferedReader(Charsets.UTF_8)
        .readText()

    private val journal by lazy { MojouHtmlParser.parse(html) }

    @Test
    fun readsTheInterflexMonthAndColumns() {
        assertTrue(MojouHtmlParser.isMojou(html))
        assertEquals(YearMonth.of(2026, 12), journal.period)
        assertEquals(17, journal.days.size)
        assertEquals(LocalDate.of(2026, 12, 1), journal.days.first().date)
        assertEquals(LocalDate.of(2026, 12, 17), journal.days.last().date)
    }

    @Test
    fun sickLeaveKeepsSollIstAndRunningSaldo() {
        val day = journal.days.first { it.date == LocalDate.of(2026, 12, 1) }
        assertEquals("Krank m. Attest", day.absenceReason)
        assertEquals(8 * 60, day.targetMinutes)
        assertEquals(0, day.dayBalanceMinutes)
        assertEquals(8 * 60, day.actualMinutes)
        assertEquals(23 * 60 + 1, day.balanceMinutes)
        assertEquals(88 * 60 + 36, day.overtimeAvailableMinutes)
        assertEquals(DayEntryType.KRANKHEIT to null, MojouMapper.mapAbsence(day.absenceReason))
    }

    @Test
    fun vacationAndFlexUseTheAbsenceColumn() {
        val vacation = journal.days.first { it.date == LocalDate.of(2026, 12, 8) }
        assertEquals("Urlaub", vacation.absenceReason)
        assertEquals(80 * 60 + 36, vacation.overtimeAvailableMinutes)
        assertEquals(DayEntryType.URLAUB, MojouMapper.toMarkedDay(vacation)?.type)

        val flex = journal.days.first { it.date == LocalDate.of(2026, 12, 16) }
        assertEquals("Gleittag", flex.absenceReason)
        assertEquals(-8 * 60, flex.dayBalanceMinutes)
        assertEquals(16 * 60 + 45, flex.balanceMinutes)
        assertEquals(DayEntryType.GLEITTAG, MojouMapper.toMarkedDay(flex)?.type)
    }

    @Test
    fun officeDayKeepsClockPairsAndDailyOvertime() {
        val day = journal.days.first { it.date == LocalDate.of(2026, 12, 9) }
        assertNull(day.absenceReason)
        assertEquals(8 * 60, day.targetMinutes)
        assertEquals(1 * 60 + 47, day.dayBalanceMinutes)
        assertEquals(9 * 60 + 47, day.actualMinutes)
        assertEquals(30, day.pauseMinutes)
        assertEquals(24 * 60 + 48, day.balanceMinutes)
        assertEquals("7:34", day.punches.first().inbound)
        assertEquals("12:30", day.punches.first().outbound)
        assertEquals("13:00", day.punches.last().inbound)
        assertEquals("17:51", day.punches.last().outbound)
        assertNull(MojouMapper.toMarkedDay(day))
    }

    @Test
    fun germanyHomeOfficeUsesDeStar() {
        val day = journal.days.first { it.date == LocalDate.of(2026, 12, 10) }
        assertEquals("Home Office De*", day.absenceReason)
        assertEquals("1.00 h", day.remark)
        assertEquals(8 * 60, day.targetMinutes)
        assertEquals(21, day.dayBalanceMinutes)
        assertEquals(8 * 60 + 21, day.actualMinutes)
        assertEquals(25 * 60 + 9, day.balanceMinutes)
        val mark = MojouMapper.toMarkedDay(day)
        assertEquals(DayEntryType.HOMEOFFICE, mark?.type)
        assertEquals(WorkPlace.GERMANY, mark?.place)
        assertTrue(day.punches.any { it.reason == "Home Office" })
    }

    @Test
    fun openDayKeepsEmptySollAndRunningSaldo() {
        val day = journal.days.first { it.date == LocalDate.of(2026, 12, 17) }
        assertNull(day.absenceReason)
        assertNull(day.targetMinutes)
        assertEquals(-8 * 60, day.dayBalanceMinutes)
        assertNull(day.actualMinutes)
        assertEquals(16 * 60 + 45, day.balanceMinutes)
        assertEquals("8:47", day.punches.first().inbound)
        assertNull(day.punches.first().outbound)
    }

    @Test
    fun mondayShowsCalendarWeekAndNoAbsence() {
        val day = journal.days.first { it.date == LocalDate.of(2026, 12, 7) }
        assertEquals(50, day.calendarWeek)
        assertNull(day.absenceReason)
        assertEquals(0, day.targetMinutes)
    }

    @Test
    fun overtimeAndGermanyQuotaComeFromTheJournal() {
        val overtime = MojouMapper.overtime(journal.days)
        assertEquals(LocalDate.of(2026, 12, 17), overtime.asOf)
        assertEquals(16 * 60 + 45, overtime.balanceMinutes)
        assertEquals(80 * 60 + 36, overtime.overtimeAvailableMinutes)
        assertEquals(1, overtime.germanyDays)
        assertEquals(1, overtime.gleittage)
        assertEquals(3, MojouMapper.quotaPercent(1, 34))
    }

    @Test
    fun existingCalendarMarksAreNotReplaced() {
        val existing = setOf(LocalDate.of(2026, 12, 8), LocalDate.of(2026, 12, 10))
        val inserted = MojouMapper.marksToInsert(journal.days, existing)
        assertTrue(inserted.none { it.date == LocalDate.of(2026, 12, 8) })
        assertTrue(inserted.none { it.date == LocalDate.of(2026, 12, 10) })
        assertTrue(inserted.any { it.date == LocalDate.of(2026, 12, 1) && it.type == DayEntryType.KRANKHEIT })
        assertTrue(inserted.any { it.date == LocalDate.of(2026, 12, 16) && it.type == DayEntryType.GLEITTAG })
    }

    @Test
    fun homeOfficeWithoutGermanyMarkerStaysLuxembourg() {
        val mapped = MojouMapper.mapAbsence("Home Office")
        assertEquals(DayEntryType.HOMEOFFICE to WorkPlace.LUXEMBOURG, mapped)
    }

    @Test
    fun clockHoursUseHoursDotMinutes() {
        assertEquals(23 * 60 + 1, MojouHours.parse("23.01"))
        assertEquals(-54, MojouHours.parse("-0.54"))
        assertEquals(-8 * 60, MojouHours.parse("-8.00"))
        assertEquals(30, MojouHours.parse("0.30"))
        assertNull(MojouHours.parse(""))
        assertNull(MojouHours.parse(" "))
        assertEquals("16:45", MojouHours.format(16 * 60 + 45))
        assertEquals("-0:54", MojouHours.format(-54))
    }
}
