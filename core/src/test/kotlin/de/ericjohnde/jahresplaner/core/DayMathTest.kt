package de.ericjohnde.jahresplaner.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
        entitlement: Double = 26.0,
        carryover: Double = 2.0,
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
        assertDays(1.0, balances.vacationPlanned)
        assertDays(0.0, balances.vacationTaken)
        assertDays(32.0, balances.vacationRemaining)

        val past = DayMath.balances(2026, marks, settings(), today)
        assertDays(1.0, past.vacationTaken)
        assertDays(0.0, past.vacationPlanned)
    }

    @Test
    fun todayCountsAsTaken() {
        val marks = listOf(MarkedDay(today, DayEntryType.URLAUB))
        val balances = DayMath.balances(2026, marks, settings(), today)
        assertDays(1.0, balances.vacationTaken)
        assertDays(0.0, balances.vacationPlanned)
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
        assertDays(1.0, balances.vacationPlanned)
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
        assertDays(0.0, balances.vacationPlanned)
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
        assertDays(0.0, balances.vacationPlanned)
    }

    @Test
    fun holidayOnAPartTimeDayLeavesVacationUntouchedAndOwesAusgleich() {
        val nationalDay = LocalDate.of(2027, 6, 23)
        val partTime = settings(off = weekdaysOff + DayOfWeek.WEDNESDAY)
        val marked = DayMath.balances(
            2027,
            listOf(MarkedDay(nationalDay, DayEntryType.URLAUB)),
            partTime,
            today,
        )
        assertDays(0.0, marked.vacationPlanned)
        assertDays(4.0, marked.ausgleichOwed)
        assertDays(20.8, marked.vacationEntitlement)

        val fullTime = DayMath.balances(2027, emptyList(), settings(), today)
        assertDays(5.0, fullTime.ausgleichOwed)
        assertDays(26.0, fullTime.vacationEntitlement)

        val day = DayMath.resolveYear(2027, emptyList(), partTime).getValue(nationalDay)
        assertFalse(day.contractWorkday)
        assertEquals(DisplayKind.FEIERTAG, day.display)
        val lines = day.explanations()
        assertTrue(lines.any { it.contains("Teilzeittag") })
        assertTrue(lines.any { it.contains("mindert den Urlaub nicht") })
        assertTrue(lines.any { it.contains("keinen weiteren Ersatztag") })
    }

    @Test
    fun compensatoryDaysFollowContractFreeLuxembourgHolidays() {
        val balances = DayMath.balances(2027, emptyList(), settings(), today)
        assertDays(5.0, balances.ausgleichOwed)
        assertDays(5.0, balances.replacementDays)
        assertDays(33.0, balances.vacationRemaining)

        val taken = DayMath.balances(
            2027,
            listOf(
                MarkedDay(LocalDate.of(2027, 5, 10), DayEntryType.AUSGLEICH),
                MarkedDay(LocalDate.of(2027, 5, 9), DayEntryType.AUSGLEICH),
            ),
            settings(),
            today,
        )
        assertDays(1.0, taken.vacationPlanned)
        assertDays(32.0, taken.vacationRemaining)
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

    @Test
    fun homeOfficeDefaultsToAGermanyDayAndShortWorkDoesNotCount() {
        val friday = LocalDate.of(2027, 5, 7)
        val full = DayMath.balances(2027, listOf(MarkedDay(friday, DayEntryType.HOMEOFFICE)), settings(), today)
        assertEquals(1, full.germanyPlanned)
        assertEquals(0, full.thirdDays)

        val short = DayMath.balances(
            2027,
            listOf(MarkedDay(friday, DayEntryType.HOMEOFFICE, WorkPlace.GERMANY, 20)),
            settings(),
            today,
        )
        assertEquals(0, short.outsideDays)

        val halfHour = DayMath.balances(
            2027,
            listOf(MarkedDay(friday, DayEntryType.DIENSTREISE, WorkPlace.THIRD, 30)),
            settings(),
            today,
        )
        assertEquals(1, halfHour.thirdPlanned)
        assertEquals(0, halfHour.germanyDays)

        val inLuxembourg = DayMath.balances(
            2027,
            listOf(MarkedDay(friday, DayEntryType.DIENSTREISE, WorkPlace.LUXEMBOURG, null)),
            settings(),
            today,
        )
        assertEquals(0, inLuxembourg.outsideDays)
    }

    @Test
    fun flexDayOnAWorkdayConsumesHours() {
        val wednesday = LocalDate.of(2027, 3, 24)
        val saturday = LocalDate.of(2027, 3, 27)
        val balances = DayMath.balances(
            2027,
            listOf(
                MarkedDay(wednesday, DayEntryType.GLEITTAG),
                MarkedDay(saturday, DayEntryType.GLEITTAG),
            ),
            settings().copy(flexHours = 24, flexHoursPerDay = 8),
            today,
        )
        assertEquals(1, balances.flexDays)
        assertEquals(16, balances.flexHoursRemaining)
    }

    @Test
    fun ascensionFridayIsABridgeOutsideSchoolHolidays() {
        val days = DayMath.resolveYear(2027, emptyList(), settings())
        val bridges = DayMath.bridges(days.values, today)
        val friday = bridges.first { it.vacationDays == listOf(LocalDate.of(2027, 5, 7)) }
        assertEquals(4, friday.freeDayCount)
        assertEquals(LocalDate.of(2027, 5, 6), friday.freeFrom)
        assertEquals(LocalDate.of(2027, 5, 9), friday.freeUntil)
        assertFalse(friday.duringSchoolHoliday)
        val pentecostFriday = bridges.first { it.vacationDays == listOf(LocalDate.of(2027, 5, 14)) }
        assertEquals(LocalDate.of(2027, 5, 14), pentecostFriday.freeFrom)
        assertEquals(LocalDate.of(2027, 5, 17), pentecostFriday.freeUntil)
        assertTrue(bridges.none { it.vacationDays == listOf(LocalDate.of(2027, 5, 21)) })
    }

    @Test
    fun bankHolidayFreesGoodFridayAndLeavesTheChristmasEveMorning() {
        val goodFriday = LocalDate.of(2027, 3, 26)
        val christmasEve = LocalDate.of(2027, 12, 24)
        val on = settings().copy(bankHolidays = true)
        val balances = DayMath.balances(
            2027,
            listOf(
                MarkedDay(goodFriday, DayEntryType.URLAUB),
                MarkedDay(christmasEve, DayEntryType.URLAUB),
            ),
            on,
            today,
        )
        assertDays(1.0, balances.vacationPlanned)
        assertDays(5.0, balances.ausgleichOwed)

        val fridayOff = DayMath.balances(
            2027,
            emptyList(),
            on.copy(partTimeOff = weekdaysOff + DayOfWeek.FRIDAY),
            today,
        )
        assertDays(4.0, fridayOff.ausgleichOwed)

        val year = DayMath.resolveYear(2027, emptyList(), on)
        val friday = year.getValue(goodFriday)
        assertEquals(DisplayKind.BANK, friday.display)
        assertFalse(friday.consumesVacation)
        val fridayLines = friday.explanations()
        assertTrue(fridayLines.any { it.contains("Bankfeiertag") && it.contains("mindert den Urlaub nicht") })
        val eve = year.getValue(christmasEve)
        assertTrue(eve.contractWorkday)
        assertEquals(DisplayKind.BUERO, eve.display)
        assertTrue(eve.explanations().any { it.contains("ab Mittag") })

        val off = DayMath.resolveYear(2027, emptyList(), settings())
        assertEquals(DisplayKind.BUERO, off.getValue(goodFriday).display)
        assertEquals(null, off.getValue(goodFriday).bankHoliday)
    }

    @Test
    fun bankHolidayOnAWeekendDoesNotOweAusgleich() {
        val today2023 = LocalDate.of(2023, 1, 1)
        val off = DayMath.balances(2023, emptyList(), settings().copy(bankHolidays = false), today2023)
        val on = DayMath.balances(2023, emptyList(), settings().copy(bankHolidays = true), today2023)
        assertDays(off.ausgleichOwed, on.ausgleichOwed)
        val eve = DayMath.resolveYear(2023, emptyList(), settings().copy(bankHolidays = true))
            .getValue(LocalDate.of(2023, 12, 24))
        assertEquals(DayOfWeek.SUNDAY, eve.date.dayOfWeek)
        assertTrue(eve.bankHoliday?.afternoonOnly == true)
        assertTrue(eve.explanations().any { it.contains("kein Ausgleichstag") })
    }

    @Test
    fun goodFridayBecomesFreeAndTheBridgeMovesToThursday() {
        val on = DayMath.bridges(
            DayMath.resolveYear(2027, emptyList(), settings().copy(bankHolidays = true)).values,
            today,
        )
        assertTrue(on.any { it.vacationDays == listOf(LocalDate.of(2027, 3, 25)) })
        val off = DayMath.bridges(DayMath.resolveYear(2027, emptyList(), settings()).values, today)
        assertTrue(off.any { it.vacationDays == listOf(LocalDate.of(2027, 3, 26)) })
        assertTrue(off.none { it.vacationDays == listOf(LocalDate.of(2027, 3, 25)) })
    }

    @Test
    fun bridgeListKeepsTheChosenFreeDaysPerVacationDay() {
        val days = DayMath.resolveYear(2027, emptyList(), settings().copy(bankHolidays = true))
        val atFour = DayMath.bridges(days.values, today, 4)
        val ascension = atFour.first { it.vacationDays == listOf(LocalDate.of(2027, 5, 7)) }
        assertEquals(4, ascension.freeDayCount)
        assertEquals(1, ascension.vacationDays.size)

        val atFive = DayMath.bridges(days.values, today, 5)
        assertTrue(atFive.none { it.vacationDays == listOf(LocalDate.of(2027, 5, 7)) })
        assertTrue(atFive.any { it.vacationDays == listOf(LocalDate.of(2027, 3, 25)) })
        assertTrue(atFive.all { it.freeDayCount >= 5 * it.vacationDays.size })
    }

    @Test
    fun purchasedVacationIsFixedOnWorkdaysAndDoesNotIncreaseTheBalance() {
        val start = LocalDate.of(2027, 3, 24)
        val bought = settings().copy(purchaseStart = start, purchaseDays = 3)
        val plain = DayMath.balances(2027, emptyList(), settings(), today)
        val balances = DayMath.balances(2027, emptyList(), bought, today)
        assertDays(plain.vacationEntitlement, balances.vacationEntitlement)
        assertDays(plain.vacationRemaining, balances.vacationRemaining)
        assertDays(0.0, balances.vacationPlanned)
        assertEquals(3, balances.purchaseDays)
        assertEquals(3, balances.purchasePlanned)
        assertEquals(0, balances.purchaseTaken)
        assertEquals(
            listOf(LocalDate.of(2027, 3, 24), LocalDate.of(2027, 3, 25), LocalDate.of(2027, 3, 26)),
            DayMath.purchasedVacationDates(bought),
        )

        val marked = DayMath.balances(
            2027,
            listOf(MarkedDay(start, DayEntryType.URLAUB)),
            bought,
            today,
        )
        assertDays(0.0, marked.vacationPlanned)
        assertDays(plain.vacationRemaining, marked.vacationRemaining)
        val day = DayMath.resolveYear(2027, emptyList(), bought).getValue(start)
        assertEquals(DisplayKind.KAUF, day.display)
        assertTrue(day.explanations().any { it.contains("Gekaufter Urlaub") && it.contains("mindert den Urlaub nicht") })
    }

    @Test
    fun purchasedVacationSkipsWeekendsHolidaysAndPartTime() {
        val fromSaturday = settings().copy(purchaseStart = LocalDate.of(2027, 3, 27), purchaseDays = 2)
        assertEquals(
            listOf(LocalDate.of(2027, 3, 30), LocalDate.of(2027, 3, 31)),
            DayMath.purchasedVacationDates(fromSaturday),
        )

        val wednesdayOff = settings(off = weekdaysOff + DayOfWeek.WEDNESDAY)
            .copy(purchaseStart = LocalDate.of(2027, 3, 24), purchaseDays = 2)
        assertEquals(
            listOf(LocalDate.of(2027, 3, 25), LocalDate.of(2027, 3, 26)),
            DayMath.purchasedVacationDates(wednesdayOff),
        )

        val withBank = settings().copy(
            purchaseStart = LocalDate.of(2027, 3, 24),
            purchaseDays = 3,
            bankHolidays = true,
        )
        assertEquals(
            listOf(LocalDate.of(2027, 3, 24), LocalDate.of(2027, 3, 25), LocalDate.of(2027, 3, 30)),
            DayMath.purchasedVacationDates(withBank),
        )
    }

    @Test
    fun purchasedVacationBeforeTodayCountsAsTaken() {
        val bought = settings().copy(purchaseStart = LocalDate.of(2026, 12, 7), purchaseDays = 2)
        val balances = DayMath.balances(2026, emptyList(), bought, today)
        assertEquals(2, balances.purchaseTaken)
        assertEquals(0, balances.purchasePlanned)
        assertDays(0.0, balances.vacationTaken)
    }

    @Test
    fun purchasedDayIsNotSuggestedAsABridge() {
        val bought = settings().copy(purchaseStart = LocalDate.of(2027, 5, 7), purchaseDays = 1)
        val bridges = DayMath.bridges(DayMath.resolveYear(2027, emptyList(), bought).values, today, 4)
        assertTrue(bridges.none { LocalDate.of(2027, 5, 7) in it.vacationDays })
    }

    @Test
    fun schoolHolidaysMatchOfficialRanges() {
        assertTrue(SchoolCalendar.isClosed("RP", LocalDate.of(2026, 7, 1)))
        assertFalse(SchoolCalendar.isClosed("RP", LocalDate.of(2026, 6, 1)))
        assertTrue(SchoolCalendar.isClosed("LU", LocalDate.of(2027, 7, 16)))
        assertFalse(SchoolCalendar.isClosed("LU", LocalDate.of(2027, 7, 1)))
        assertTrue(SchoolCalendar.isClosed("RP", LocalDate.of(2026, 6, 1), setOf(LocalDate.of(2026, 6, 1))))
    }

    @Test
    fun halfVacationCountsAsHalfADay() {
        val friday = LocalDate.of(2027, 5, 7)
        val monday = LocalDate.of(2027, 5, 10)
        val half = DayMath.balances(
            2027,
            listOf(MarkedDay(friday, DayEntryType.URLAUB, halfDay = true)),
            settings(),
            today,
        )
        assertDays(0.5, half.vacationPlanned)
        assertDays(0.0, half.vacationTaken)
        assertDays(32.5, half.vacationRemaining)

        val twoHalves = DayMath.balances(
            2027,
            listOf(
                MarkedDay(friday, DayEntryType.URLAUB, halfDay = true),
                MarkedDay(monday, DayEntryType.URLAUB, halfDay = true),
            ),
            settings(),
            today,
        )
        assertDays(1.0, twoHalves.vacationPlanned)

        val todayHalf = DayMath.balances(
            2026,
            listOf(MarkedDay(today, DayEntryType.URLAUB, halfDay = true)),
            settings(),
            today,
        )
        assertDays(0.5, todayHalf.vacationTaken)
        assertDays(0.0, todayHalf.vacationPlanned)

        val weekend = DayMath.balances(
            2027,
            listOf(MarkedDay(LocalDate.of(2027, 5, 8), DayEntryType.URLAUB, halfDay = true)),
            settings(),
            today,
        )
        assertDays(0.0, weekend.vacationPlanned)

        val holiday = DayMath.resolveYear(
            2027,
            listOf(MarkedDay(LocalDate.of(2027, 5, 6), DayEntryType.URLAUB, halfDay = true)),
            settings(),
            today = today,
        ).getValue(LocalDate.of(2027, 5, 6))
        assertTrue(holiday.halfDay)
        assertFalse(holiday.consumesVacation)
        assertTrue(holiday.explanations().any { it.contains("Halber Urlaubstag") && it.contains("ohnehin frei") })

        val workday = DayMath.resolveYear(
            2027,
            listOf(MarkedDay(friday, DayEntryType.URLAUB, halfDay = true)),
            settings(),
            today = today,
        ).getValue(friday)
        assertTrue(workday.explanations().any { it.contains("Zählt als halber Urlaubstag.") })
        assertEquals("25,5", DayMath.formatDays(25.5))
        assertEquals("26", DayMath.formatDays(26.0))
        assertEquals("-0,5", DayMath.formatDays(-0.5))
        assertEquals("21,6", DayMath.formatDays(21.6))
        assertEquals("20,8", DayMath.formatDays(20.8))
    }

    @Test
    fun partTimeScalesEnteredLeaveAndWeekendReplacementDays() {
        val mondayOff = settings(
            off = weekdaysOff + DayOfWeek.MONDAY,
            entitlement = 35.5,
            carryover = 0.0,
        )
        val balances = DayMath.balances(2027, emptyList(), mondayOff, today)
        assertEquals(4, DayMath.weeklyWorkdays(mondayOff.partTimeOff))
        assertDays(0.8, DayMath.workdayShare(mondayOff.partTimeOff))
        assertDays(28.4, balances.vacationEntitlement)
        assertDays(4.0, balances.ausgleichOwed)
        assertDays(32.4, balances.vacationRemaining)
    }

    @Test
    fun homeOfficeWeekdaysFillWorkdaysFromToday() {
        val preset = settings().copy(homeOfficeWeekdays = setOf(DayOfWeek.TUESDAY))
        val days = DayMath.resolveYear(2026, emptyList(), preset, today = today)
        val future = days.getValue(LocalDate.of(2026, 12, 15))
        assertEquals(DisplayKind.HOMEOFFICE, future.display)
        assertEquals(WorkPlace.GERMANY, future.outsidePlace)
        assertTrue(future.presetHomeOffice)
        assertTrue(future.explanations().any { it.contains("Vorbelegt als Homeoffice") })

        val past = days.getValue(LocalDate.of(2026, 12, 1))
        assertEquals(DisplayKind.BUERO, past.display)
        assertFalse(past.presetHomeOffice)

        val balances = DayMath.balances(2026, emptyList(), preset, today)
        assertEquals(1, balances.germanyTaken)
        assertEquals(3, balances.germanyPlanned)

        val holiday = DayMath.resolveYear(
            2026,
            emptyList(),
            settings().copy(homeOfficeWeekdays = setOf(DayOfWeek.FRIDAY)),
            today = today,
        ).getValue(LocalDate.of(2026, 12, 25))
        assertEquals(DisplayKind.FEIERTAG, holiday.display)
        assertFalse(holiday.presetHomeOffice)

        val weekend = DayMath.resolveYear(
            2026,
            emptyList(),
            settings().copy(homeOfficeWeekdays = setOf(DayOfWeek.SATURDAY)),
            today = today,
        ).getValue(LocalDate.of(2026, 12, 12))
        assertEquals(DisplayKind.WOCHENENDE, weekend.display)

        val vacationDay = LocalDate.of(2026, 12, 15)
        val marked = DayMath.resolveYear(
            2026,
            listOf(MarkedDay(vacationDay, DayEntryType.URLAUB)),
            preset,
            today = today,
        ).getValue(vacationDay)
        assertEquals(DisplayKind.URLAUB, marked.display)
        assertFalse(marked.presetHomeOffice)
        assertEquals(null, marked.outsidePlace)

        val excluded = DayMath.resolveYear(
            2026,
            emptyList(),
            preset.copy(homeOfficeExcluded = setOf(vacationDay)),
            today = today,
        ).getValue(vacationDay)
        assertEquals(DisplayKind.BUERO, excluded.display)
        assertTrue(excluded.homeOfficeExcluded)
        assertTrue(excluded.explanations().any { it.contains("aufgehoben") })

        val bridges = DayMath.bridges(days.values, today)
        assertTrue(bridges.isNotEmpty())
    }

    @Test
    fun outsideQuotaUsesContractWorkdaysAndPartTime() {
        val full = settings().copy(outsideQuota = OutsideQuota.PCT_25, vacationCarryover = 0.0)
        val part = settings(off = weekdaysOff + DayOfWeek.MONDAY)
            .copy(outsideQuota = OutsideQuota.PCT_25, vacationCarryover = 0.0)
        val fullDays = DayMath.contractedWorkdays(2027, full)
        val partDays = DayMath.contractedWorkdays(2027, part)
        assertTrue(fullDays > partDays)
        assertEquals(fullDays / 4, DayMath.outsideDayLimit(2027, full))
        assertEquals(partDays / 4, DayMath.outsideDayLimit(2027, part))
        assertEquals(34, DayMath.outsideDayLimit(2027, settings().copy(outsideQuota = OutsideQuota.TAX_34)))
        val fifty = DayMath.outsideDayLimit(2027, settings().copy(outsideQuota = OutsideQuota.PCT_50))
        val eighty = DayMath.outsideDayLimit(2027, settings().copy(outsideQuota = OutsideQuota.PCT_80))
        assertTrue(eighty > fifty)
        assertTrue(fifty > DayMath.outsideDayLimit(2027, full))
        val balances = DayMath.balances(2027, emptyList(), full, today)
        assertEquals(DayMath.outsideDayLimit(2027, full), balances.outsideDayLimit)
    }

    @Test
    fun weekendWorkAddsSundayRestAndSaturdayFlex() {
        val sunday = LocalDate.of(2027, 5, 16)
        val saturday = LocalDate.of(2027, 5, 15)
        val balances = DayMath.balances(
            2027,
            listOf(
                MarkedDay(sunday, DayEntryType.HOMEOFFICE),
                MarkedDay(saturday, DayEntryType.DIENSTREISE, WorkPlace.GERMANY),
            ),
            settings().copy(flexHours = 8, flexHoursPerDay = 8, vacationCarryover = 0.0),
            today,
        )
        assertEquals(2, balances.germanyPlanned)
        assertDays(6.0, balances.replacementDays)
        assertEquals(10, balances.flexHoursRemaining)
        val sundayDay = DayMath.resolveYear(
            2027,
            listOf(MarkedDay(sunday, DayEntryType.HOMEOFFICE)),
            settings(),
            today = today,
        ).getValue(sunday)
        assertTrue(sundayDay.weekendWork)
        assertTrue(sundayDay.explanations().any { it.contains("Sonntagsarbeit") })
    }

    @Test
    fun carryoverExpiresAfterTheDeadlineUnlessPlannedBefore() {
        val early = LocalDate.of(2027, 3, 15)
        val late = LocalDate.of(2027, 4, 6)
        val unused = DayMath.balances(
            2027,
            emptyList(),
            settings(carryover = 2.0),
            LocalDate.of(2027, 4, 1),
        )
        assertDays(2.0, unused.carryoverExpired)
        assertDays(2.0, unused.carryoverUnplanned)
        assertDays(31.0, unused.vacationRemaining)

        val planned = DayMath.balances(
            2027,
            listOf(MarkedDay(early, DayEntryType.URLAUB), MarkedDay(early.plusDays(1), DayEntryType.URLAUB)),
            settings(carryover = 2.0),
            LocalDate.of(2027, 2, 1),
        )
        assertDays(0.0, planned.carryoverUnplanned)
        assertDays(0.0, planned.carryoverExpired)

        val tooLate = DayMath.balances(
            2027,
            listOf(MarkedDay(late, DayEntryType.URLAUB), MarkedDay(late.plusDays(1), DayEntryType.URLAUB)),
            settings(carryover = 2.0),
            LocalDate.of(2027, 2, 1),
        )
        assertDays(2.0, tooLate.carryoverUnplanned)
        assertDays(0.0, tooLate.carryoverExpired)
    }

    @Test
    fun overtimePayoutDefaultsAreMaySeptemberJanuary() {
        assertEquals(
            listOf(MonthDay(1, 1), MonthDay(5, 1), MonthDay(9, 1)),
            DayMath.DEFAULT_OVERTIME_PAYOUT_DATES,
        )
        val next = DayMath.nextOvertimePayout(LocalDate.of(2026, 12, 19), settings())
        assertEquals(LocalDate.of(2027, 1, 1), next)
        assertEquals(LocalDate.of(2026, 5, 1), DayMath.nextOvertimePayout(LocalDate.of(2026, 4, 30), settings()))
        assertEquals(LocalDate.of(2026, 5, 1), DayMath.nextOvertimePayout(LocalDate.of(2026, 5, 1), settings()))
        assertEquals(LocalDate.of(2026, 9, 1), DayMath.nextOvertimePayout(LocalDate.of(2026, 5, 2), settings()))
        assertNull(
            DayMath.nextOvertimePayout(
                LocalDate.of(2026, 12, 19),
                settings().copy(overtimePayoutEnabled = false),
            ),
        )
        assertEquals(
            listOf(MonthDay(1, 1), MonthDay(5, 1), MonthDay(9, 1)),
            DayMath.parseOvertimePayoutDates(null),
        )
        assertTrue(DayMath.parseOvertimePayoutDates("").isEmpty())
        assertEquals("1-1,5-1,9-1", DayMath.encodeOvertimePayoutDates(DayMath.DEFAULT_OVERTIME_PAYOUT_DATES))
        assertEquals(LocalDate.of(2026, 9, 1), DayMath.lastOvertimePayout(LocalDate.of(2026, 12, 19), settings()))
        assertEquals(LocalDate.of(2026, 1, 1), DayMath.lastOvertimePayout(LocalDate.of(2026, 4, 30), settings()))
        assertEquals(LocalDate.of(2026, 5, 1), DayMath.lastOvertimePayout(LocalDate.of(2026, 5, 1), settings()))
        assertNull(DayMath.overtimePayoutToClear(LocalDate.of(2026, 12, 19), settings(), null))
        assertEquals(
            LocalDate.of(2027, 1, 1),
            DayMath.overtimePayoutToClear(
                LocalDate.of(2027, 1, 1),
                settings(),
                LocalDate.of(2026, 9, 1),
            ),
        )
        assertNull(
            DayMath.overtimePayoutToClear(
                LocalDate.of(2026, 12, 19),
                settings(),
                LocalDate.of(2026, 9, 1),
            ),
        )
        val beforePayout = DayMath.balances(
            2026,
            emptyList(),
            settings().copy(flexHours = 16, vacationCarryover = 0.0),
            LocalDate.of(2026, 12, 19),
        )
        assertEquals(16, beforePayout.flexHoursRemaining)
        assertEquals(16, beforePayout.flexHoursUnplanned)
        assertEquals(LocalDate.of(2027, 1, 1), beforePayout.overtimePayoutDate)
        val disabled = DayMath.balances(
            2026,
            emptyList(),
            settings().copy(flexHours = 16, overtimePayoutEnabled = false, vacationCarryover = 0.0),
            LocalDate.of(2026, 12, 19),
        )
        assertEquals(16, disabled.flexHoursRemaining)
        assertEquals(0, disabled.flexHoursUnplanned)
        assertNull(disabled.overtimePayoutDate)
    }

    private fun assertDays(expected: Double, actual: Double) {
        assertEquals(expected, actual, 0.001)
    }

    private fun ResolvedDay.explanations(): List<String> = DayMath.explanations(this, GermanState.RP)
}
