package de.ericjohnde.jahresplaner.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import de.ericjohnde.jahresplaner.core.CalendarSettings
import de.ericjohnde.jahresplaner.core.DayMath
import de.ericjohnde.jahresplaner.core.GermanState
import de.ericjohnde.jahresplaner.core.MonthDay
import de.ericjohnde.jahresplaner.core.OutsideQuota
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.DayOfWeek
import java.time.LocalDate

private val Context.settingsDataStore by preferencesDataStore(name = "settings")

class SettingsRepository(context: Context) {
    private val dataStore = context.applicationContext.settingsDataStore
    private val stateKey = stringPreferencesKey("german_state")
    private val partTimeKey = stringPreferencesKey("part_time_off")
    private val schoolInLuxembourgKey = booleanPreferencesKey("school_in_luxembourg")
    private val bankHolidaysKey = booleanPreferencesKey("bank_holidays")
    private val bridgeFreeDaysKey = intPreferencesKey("bridge_free_days")
    private val purchaseStartKey = stringPreferencesKey("vacation_purchase_start")
    private val purchaseDaysKey = intPreferencesKey("vacation_purchase_days")
    private val outsideLimitKey = intPreferencesKey("outside_day_limit")
    private val outsideQuotaKey = stringPreferencesKey("outside_quota")
    private val carryoverUntilMonthKey = intPreferencesKey("carryover_until_month")
    private val carryoverUntilDayKey = intPreferencesKey("carryover_until_day")
    private val homeOfficeWeekdaysKey = stringPreferencesKey("home_office_weekdays")
    private val homeOfficeExcludedKey = stringSetPreferencesKey("home_office_excluded")
    private val flexHoursPerDayKey = intPreferencesKey("flex_hours_per_day")
    private val overtimePayoutEnabledKey = booleanPreferencesKey("overtime_payout_enabled")
    private val overtimePayoutDatesKey = stringPreferencesKey("overtime_payout_dates")
    private val overtimePayoutClearedKey = stringPreferencesKey("overtime_payout_cleared")

    val preferences: Flow<Preferences> = dataStore.data

    fun calendarSettings(preferences: Preferences, year: Int): CalendarSettings {
        val state = preferences[stateKey]
            ?.let { code -> GermanState.entries.firstOrNull { it.name == code } }
            ?: GermanState.RP
        val partTimeRaw = preferences[partTimeKey]
        val partTimeOff = if (partTimeRaw == null) {
            setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
        } else {
            partTimeRaw.split(',')
                .mapNotNull { token -> runCatching { DayOfWeek.valueOf(token) }.getOrNull() }
                .toSet()
        }
        return CalendarSettings(
            state = state,
            partTimeOff = partTimeOff,
            vacationEntitlement = dayAmount(preferences, "entitlement_halves_$year", "entitlement_$year", 26),
            vacationCarryover = dayAmount(preferences, "carryover_halves_$year", "carryover_$year", 0),
            flexHours = preferences[intPreferencesKey("flex_hours_$year")] ?: 0,
            flexHoursPerDay = preferences[flexHoursPerDayKey] ?: 8,
            outsideDayLimit = preferences[outsideLimitKey] ?: 34,
            outsideQuota = preferences[outsideQuotaKey]
                ?.let { token -> runCatching { OutsideQuota.valueOf(token) }.getOrNull() }
                ?: OutsideQuota.TAX_34,
            carryoverUntilMonth = (preferences[carryoverUntilMonthKey] ?: 3).coerceIn(1, 12),
            carryoverUntilDay = (preferences[carryoverUntilDayKey] ?: 31).coerceIn(1, 31),
            schoolInLuxembourg = preferences[schoolInLuxembourgKey] ?: false,
            bankHolidays = preferences[bankHolidaysKey] ?: false,
            bridgeFreeDays = (preferences[bridgeFreeDaysKey] ?: 4).coerceIn(4, 8),
            purchaseStart = preferences[purchaseStartKey]?.let { raw ->
                runCatching { LocalDate.parse(raw) }.getOrNull()
            },
            purchaseDays = (preferences[purchaseDaysKey] ?: 1).coerceIn(1, 20),
            homeOfficeWeekdays = preferences[homeOfficeWeekdaysKey]
                ?.split(',')
                ?.mapNotNull { token -> runCatching { DayOfWeek.valueOf(token) }.getOrNull() }
                ?.toSet()
                ?: emptySet(),
            homeOfficeExcluded = preferences[homeOfficeExcludedKey]
                .orEmpty()
                .mapNotNull { raw -> runCatching { LocalDate.parse(raw) }.getOrNull() }
                .toSet(),
            overtimePayoutEnabled = preferences[overtimePayoutEnabledKey] ?: true,
            overtimePayoutDates = DayMath.parseOvertimePayoutDates(preferences[overtimePayoutDatesKey]),
        )
    }

    suspend fun setState(state: GermanState) {
        dataStore.edit { it[stateKey] = state.name }
    }

    suspend fun setPartTimeOff(days: Set<DayOfWeek>) {
        dataStore.edit { prefs ->
            prefs[partTimeKey] = days.sortedBy { it.value }.joinToString(",") { it.name }
        }
    }

    suspend fun setEntitlement(year: Int, days: Double) {
        dataStore.edit { prefs ->
            prefs[intPreferencesKey("entitlement_halves_$year")] = dayHalves(days)
            prefs.remove(intPreferencesKey("entitlement_$year"))
        }
    }

    suspend fun setCarryover(year: Int, days: Double) {
        dataStore.edit { prefs ->
            prefs[intPreferencesKey("carryover_halves_$year")] = dayHalves(days)
            prefs.remove(intPreferencesKey("carryover_$year"))
        }
    }

    suspend fun setFlexHours(year: Int, hours: Int) {
        dataStore.edit { it[intPreferencesKey("flex_hours_$year")] = hours.coerceIn(0, 999) }
    }

    suspend fun setFlexHoursPerDay(hours: Int) {
        dataStore.edit { it[flexHoursPerDayKey] = hours.coerceIn(1, 24) }
    }

    suspend fun setOvertimePayoutEnabled(enabled: Boolean) {
        dataStore.edit { it[overtimePayoutEnabledKey] = enabled }
    }

    suspend fun setOvertimePayoutDates(dates: List<MonthDay>) {
        dataStore.edit { it[overtimePayoutDatesKey] = DayMath.encodeOvertimePayoutDates(dates) }
    }

    suspend fun applyOvertimePayoutClearing(today: LocalDate) {
        dataStore.edit { prefs ->
            val settings = calendarSettings(prefs, today.year)
            val last = DayMath.lastOvertimePayout(today, settings) ?: return@edit
            val cleared = prefs[overtimePayoutClearedKey]
                ?.let { raw -> runCatching { LocalDate.parse(raw) }.getOrNull() }
            if (cleared == null) {
                prefs[overtimePayoutClearedKey] = last.toString()
                return@edit
            }
            val due = DayMath.overtimePayoutToClear(today, settings, cleared) ?: return@edit
            prefs[intPreferencesKey("flex_hours_${due.year}")] = 0
            prefs[overtimePayoutClearedKey] = due.toString()
        }
    }

    suspend fun setOutsideDayLimit(days: Int) {
        dataStore.edit { it[outsideLimitKey] = days.coerceIn(1, 366) }
    }

    suspend fun setOutsideQuota(quota: OutsideQuota) {
        dataStore.edit { it[outsideQuotaKey] = quota.name }
    }

    suspend fun setCarryoverDeadline(month: Int, day: Int) {
        dataStore.edit { prefs ->
            prefs[carryoverUntilMonthKey] = month.coerceIn(1, 12)
            prefs[carryoverUntilDayKey] = day.coerceIn(1, 31)
        }
    }

    suspend fun setSchoolInLuxembourg(enabled: Boolean) {
        dataStore.edit { it[schoolInLuxembourgKey] = enabled }
    }

    suspend fun setBankHolidays(enabled: Boolean) {
        dataStore.edit { it[bankHolidaysKey] = enabled }
    }

    suspend fun setBridgeFreeDays(days: Int) {
        dataStore.edit { it[bridgeFreeDaysKey] = days.coerceIn(4, 8) }
    }

    suspend fun setPurchaseStart(date: LocalDate?) {
        dataStore.edit { prefs ->
            if (date == null) prefs.remove(purchaseStartKey) else prefs[purchaseStartKey] = date.toString()
        }
    }

    private fun dayAmount(
        preferences: Preferences,
        halvesName: String,
        legacyName: String,
        defaultDays: Int,
    ): Double {
        preferences[intPreferencesKey(halvesName)]?.let { halves ->
            return halves.coerceIn(0, 732) / 2.0
        }
        return (preferences[intPreferencesKey(legacyName)] ?: defaultDays).toDouble()
    }

    private fun dayHalves(days: Double): Int =
        kotlin.math.round(days.coerceIn(0.0, 366.0) * 2.0).toInt()

    suspend fun setPurchaseDays(days: Int) {
        dataStore.edit { it[purchaseDaysKey] = days.coerceIn(1, 20) }
    }

    suspend fun setHomeOfficeWeekdays(days: Set<DayOfWeek>) {
        dataStore.edit { prefs ->
            prefs[homeOfficeWeekdaysKey] = days.sortedBy { it.value }.joinToString(",") { it.name }
        }
    }

    suspend fun excludeHomeOffice(date: LocalDate) {
        dataStore.edit { prefs ->
            val current = prefs[homeOfficeExcludedKey].orEmpty()
            prefs[homeOfficeExcludedKey] = current + date.toString()
        }
    }

    suspend fun allowHomeOffice(date: LocalDate) {
        dataStore.edit { prefs ->
            val current = prefs[homeOfficeExcludedKey].orEmpty()
            if (date.toString() in current) {
                prefs[homeOfficeExcludedKey] = current - date.toString()
            }
        }
    }
}
