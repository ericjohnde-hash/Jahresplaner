package de.ericjohnde.jahresplaner.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.ericjohnde.jahresplaner.JahresplanerApp
import de.ericjohnde.jahresplaner.core.CalendarSettings
import de.ericjohnde.jahresplaner.core.DayEntryType
import de.ericjohnde.jahresplaner.core.DayMath
import de.ericjohnde.jahresplaner.core.GermanState
import de.ericjohnde.jahresplaner.core.MarkedDay
import de.ericjohnde.jahresplaner.core.ResolvedDay
import de.ericjohnde.jahresplaner.core.YearBalances
import de.ericjohnde.jahresplaner.data.DayEntryEntity
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate

data class YearUiState(
    val year: Int,
    val month: Int,
    val today: LocalDate,
    val settings: CalendarSettings,
    val days: Map<LocalDate, ResolvedDay>,
    val balances: YearBalances,
    val selected: LocalDate?,
)

class YearViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as JahresplanerApp
    private val dao = app.database.dayDao()
    private val settingsRepository = app.settingsRepository

    private val today = LocalDate.now()
    private val year = kotlinx.coroutines.flow.MutableStateFlow(today.year)
    private val month = kotlinx.coroutines.flow.MutableStateFlow(today.monthValue)
    private val selected = kotlinx.coroutines.flow.MutableStateFlow<LocalDate?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val marks = year.flatMapLatest { value ->
        dao.observeRange("$value-01-01", "${value + 1}-01-01")
    }

    val ui = combine(year, month, selected, settingsRepository.preferences, marks) { y, m, sel, prefs, entries ->
        val settings = settingsRepository.calendarSettings(prefs, y)
        val marked = entries.mapNotNull { entity ->
            val type = runCatching { DayEntryType.valueOf(entity.type) }.getOrNull() ?: return@mapNotNull null
            MarkedDay(LocalDate.parse(entity.date), type)
        }
        YearUiState(
            year = y,
            month = m,
            today = today,
            settings = settings,
            days = DayMath.resolveYear(y, marked, settings),
            balances = DayMath.balances(y, marked, settings, today),
            selected = sel,
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        initialState(),
    )

    fun shiftYear(delta: Int) {
        year.value += delta
        selected.value = null
    }

    fun shiftMonth(delta: Int) {
        val shifted = DayMath.shiftMonth(year.value, month.value, delta)
        year.value = shifted.year
        month.value = shifted.monthValue
        selected.value = null
    }

    fun setMonth(monthValue: Int) {
        if (monthValue == month.value) return
        month.value = monthValue
        selected.value = null
    }

    fun select(date: LocalDate?) {
        selected.value = date
    }

    fun setEntry(date: LocalDate, type: DayEntryType) {
        viewModelScope.launch {
            dao.upsert(DayEntryEntity(date.toString(), type.name))
        }
    }

    fun clearEntry(date: LocalDate) {
        viewModelScope.launch { dao.delete(date.toString()) }
    }

    fun setState(state: GermanState) {
        viewModelScope.launch { settingsRepository.setState(state) }
    }

    fun setPartTimeOff(days: Set<DayOfWeek>) {
        viewModelScope.launch { settingsRepository.setPartTimeOff(days) }
    }

    fun setEntitlement(days: Int) {
        val selectedYear = year.value
        viewModelScope.launch { settingsRepository.setEntitlement(selectedYear, days) }
    }

    fun setCarryover(days: Int) {
        val selectedYear = year.value
        viewModelScope.launch { settingsRepository.setCarryover(selectedYear, days) }
    }

    private fun initialState(): YearUiState {
        val settings = CalendarSettings(
            state = GermanState.RP,
            partTimeOff = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY),
            vacationEntitlement = 26,
            vacationCarryover = 0,
        )
        return YearUiState(
            year = today.year,
            month = today.monthValue,
            today = today,
            settings = settings,
            days = DayMath.resolveYear(today.year, emptyList(), settings),
            balances = DayMath.balances(today.year, emptyList(), settings, today),
            selected = null,
        )
    }
}
