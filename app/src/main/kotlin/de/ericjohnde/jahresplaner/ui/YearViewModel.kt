package de.ericjohnde.jahresplaner.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.ericjohnde.jahresplaner.JahresplanerApp
import de.ericjohnde.jahresplaner.core.BridgeSuggestion
import de.ericjohnde.jahresplaner.core.CalendarSettings
import de.ericjohnde.jahresplaner.core.DayEntryType
import de.ericjohnde.jahresplaner.core.DayMath
import de.ericjohnde.jahresplaner.core.GermanState
import de.ericjohnde.jahresplaner.core.MarkedDay
import de.ericjohnde.jahresplaner.core.OutsideQuota
import de.ericjohnde.jahresplaner.core.ResolvedDay
import de.ericjohnde.jahresplaner.core.WorkPlace
import de.ericjohnde.jahresplaner.core.YearBalances
import de.ericjohnde.jahresplaner.data.DayEntryEntity
import de.ericjohnde.jahresplaner.data.SchoolClosureEntity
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
    val bridges: List<BridgeSuggestion>,
    val selected: LocalDate?,
)

class YearViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as JahresplanerApp
    private val dao = app.database.dayDao()
    private val schoolClosures = app.database.schoolClosureDao()
    private val settingsRepository = app.settingsRepository

    private val today = LocalDate.now()
    private val year = kotlinx.coroutines.flow.MutableStateFlow(today.year)
    private val month = kotlinx.coroutines.flow.MutableStateFlow(today.monthValue)
    private val selected = kotlinx.coroutines.flow.MutableStateFlow<LocalDate?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val marks = year.flatMapLatest { value ->
        dao.observeRange("$value-01-01", "${value + 1}-01-01")
    }

    private val closures = schoolClosures.observeAll()

    val ui = combine(
        combine(year, month, selected) { y, m, sel -> Triple(y, m, sel) },
        settingsRepository.preferences,
        marks,
        closures,
    ) { selection, prefs, entries, closed ->
        val (y, m, sel) = selection
        val settings = settingsRepository.calendarSettings(prefs, y)
        val extra = closed.map { LocalDate.parse(it.date) }.toSet()
        val marked = entries.mapNotNull { entity ->
            val type = runCatching { DayEntryType.valueOf(entity.type) }.getOrNull() ?: return@mapNotNull null
            val place = entity.place?.let { runCatching { WorkPlace.valueOf(it) }.getOrNull() }
            MarkedDay(LocalDate.parse(entity.date), type, place, entity.minutes, entity.halfDay)
        }
        val days = DayMath.resolveYear(y, marked, settings, extra, today)
        YearUiState(
            year = y,
            month = m,
            today = today,
            settings = settings,
            days = days,
            balances = DayMath.balances(y, marked, settings, today, extra),
            bridges = DayMath.bridges(days.values, today, settings.bridgeFreeDays),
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

    fun focus(date: LocalDate) {
        year.value = date.year
        month.value = date.monthValue
        selected.value = date
    }

    fun saveEntry(date: LocalDate, type: DayEntryType, place: WorkPlace?, minutes: Int?, halfDay: Boolean = false) {
        viewModelScope.launch {
            if (type == DayEntryType.HOMEOFFICE) settingsRepository.allowHomeOffice(date)
            val tracksPlace = type == DayEntryType.HOMEOFFICE || type == DayEntryType.DIENSTREISE
            dao.upsert(
                DayEntryEntity(
                    date = date.toString(),
                    type = type.name,
                    place = if (tracksPlace) (place ?: WorkPlace.GERMANY).name else null,
                    minutes = if (tracksPlace) minutes else null,
                    halfDay = (type == DayEntryType.URLAUB || type == DayEntryType.AUSGLEICH) && halfDay,
                ),
            )
        }
    }

    fun excludeHomeOffice(date: LocalDate) {
        viewModelScope.launch {
            dao.delete(date.toString())
            settingsRepository.excludeHomeOffice(date)
        }
    }

    fun allowHomeOffice(date: LocalDate) {
        viewModelScope.launch { settingsRepository.allowHomeOffice(date) }
    }

    fun clearEntry(date: LocalDate) {
        viewModelScope.launch { dao.delete(date.toString()) }
    }

    fun setSchoolClosed(date: LocalDate, closed: Boolean) {
        viewModelScope.launch {
            if (closed) schoolClosures.insert(SchoolClosureEntity(date.toString()))
            else schoolClosures.delete(date.toString())
        }
    }

    fun setState(state: GermanState) {
        viewModelScope.launch { settingsRepository.setState(state) }
    }

    fun setPartTimeOff(days: Set<DayOfWeek>) {
        viewModelScope.launch { settingsRepository.setPartTimeOff(days) }
    }

    fun setEntitlement(days: Double) {
        val selectedYear = year.value
        viewModelScope.launch { settingsRepository.setEntitlement(selectedYear, days) }
    }

    fun setCarryover(days: Double) {
        val selectedYear = year.value
        viewModelScope.launch { settingsRepository.setCarryover(selectedYear, days) }
    }

    fun setFlexHours(hours: Int) {
        val selectedYear = year.value
        viewModelScope.launch { settingsRepository.setFlexHours(selectedYear, hours) }
    }

    fun setFlexHoursPerDay(hours: Int) {
        viewModelScope.launch { settingsRepository.setFlexHoursPerDay(hours) }
    }

    fun setOutsideDayLimit(days: Int) {
        viewModelScope.launch { settingsRepository.setOutsideDayLimit(days) }
    }

    fun setOutsideQuota(quota: OutsideQuota) {
        viewModelScope.launch { settingsRepository.setOutsideQuota(quota) }
    }

    fun setCarryoverDeadline(month: Int, day: Int) {
        viewModelScope.launch { settingsRepository.setCarryoverDeadline(month, day) }
    }

    fun setSchoolInLuxembourg(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setSchoolInLuxembourg(enabled) }
    }

    fun setBankHolidays(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setBankHolidays(enabled) }
    }

    fun setBridgeFreeDays(days: Int) {
        viewModelScope.launch { settingsRepository.setBridgeFreeDays(days) }
    }

    fun setPurchaseStart(date: LocalDate?) {
        viewModelScope.launch { settingsRepository.setPurchaseStart(date) }
    }

    fun setPurchaseDays(days: Int) {
        viewModelScope.launch { settingsRepository.setPurchaseDays(days) }
    }

    fun setHomeOfficeWeekdays(days: Set<DayOfWeek>) {
        viewModelScope.launch { settingsRepository.setHomeOfficeWeekdays(days) }
    }

    private fun initialState(): YearUiState {
        val settings = CalendarSettings(
            state = GermanState.RP,
            partTimeOff = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY),
            vacationEntitlement = 26.0,
            vacationCarryover = 0.0,
        )
        val days = DayMath.resolveYear(today.year, emptyList(), settings, today = today)
        return YearUiState(
            year = today.year,
            month = today.monthValue,
            today = today,
            settings = settings,
            days = days,
            balances = DayMath.balances(today.year, emptyList(), settings, today),
            bridges = DayMath.bridges(days.values, today, settings.bridgeFreeDays),
            selected = null,
        )
    }
}
