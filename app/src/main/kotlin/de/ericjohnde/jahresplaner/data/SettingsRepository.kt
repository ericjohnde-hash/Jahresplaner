package de.ericjohnde.jahresplaner.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import de.ericjohnde.jahresplaner.core.CalendarSettings
import de.ericjohnde.jahresplaner.core.GermanState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.DayOfWeek

private val Context.settingsDataStore by preferencesDataStore(name = "settings")

class SettingsRepository(context: Context) {
    private val dataStore = context.applicationContext.settingsDataStore
    private val stateKey = stringPreferencesKey("german_state")
    private val partTimeKey = stringPreferencesKey("part_time_off")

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
            vacationEntitlement = preferences[intPreferencesKey("entitlement_$year")] ?: 26,
            vacationCarryover = preferences[intPreferencesKey("carryover_$year")] ?: 0,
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

    suspend fun setEntitlement(year: Int, days: Int) {
        dataStore.edit { it[intPreferencesKey("entitlement_$year")] = days.coerceIn(0, 366) }
    }

    suspend fun setCarryover(year: Int, days: Int) {
        dataStore.edit { it[intPreferencesKey("carryover_$year")] = days.coerceIn(0, 366) }
    }
}
