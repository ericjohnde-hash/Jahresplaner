package de.ericjohnde.jahresplaner.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.ericjohnde.jahresplaner.JahresplanerApp
import de.ericjohnde.jahresplaner.core.BridgeSuggestion
import de.ericjohnde.jahresplaner.core.CalendarSettings
import de.ericjohnde.jahresplaner.core.DayEntryType
import de.ericjohnde.jahresplaner.core.DayMath
import de.ericjohnde.jahresplaner.core.GermanState
import de.ericjohnde.jahresplaner.core.MarkedDay
import de.ericjohnde.jahresplaner.core.MonthDay
import de.ericjohnde.jahresplaner.core.MojouDay
import de.ericjohnde.jahresplaner.core.MojouHours
import de.ericjohnde.jahresplaner.core.MojouHtmlParser
import de.ericjohnde.jahresplaner.core.MojouMapper
import de.ericjohnde.jahresplaner.core.OutsideQuota
import de.ericjohnde.jahresplaner.core.OvertimeSummary
import de.ericjohnde.jahresplaner.core.ResolvedDay
import de.ericjohnde.jahresplaner.core.WorkPlace
import de.ericjohnde.jahresplaner.core.YearBalances
import de.ericjohnde.jahresplaner.data.DayEntryEntity
import de.ericjohnde.jahresplaner.data.SchoolClosureEntity
import de.ericjohnde.jahresplaner.data.toDay
import de.ericjohnde.jahresplaner.data.toEntity
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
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
    val importedDays: Map<LocalDate, MojouDay> = emptyMap(),
    val overtime: OvertimeSummary? = null,
    val importMessage: String? = null,
)

class YearViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as JahresplanerApp
    private val dao = app.database.dayDao()
    private val schoolClosures = app.database.schoolClosureDao()
    private val mojouDao = app.database.mojouDao()
    private val settingsRepository = app.settingsRepository

    private val today = LocalDate.now()
    private val year = MutableStateFlow(today.year)
    private val month = MutableStateFlow(today.monthValue)
    private val selected = MutableStateFlow<LocalDate?>(null)
    private val importFeedback = MutableStateFlow<String?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val marks = year.flatMapLatest { value ->
        dao.observeRange("$value-01-01", "${value + 1}-01-01")
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val imported = year.flatMapLatest { value ->
        mojouDao.observeRange("$value-01-01", "${value + 1}-01-01")
    }

    private val closures = schoolClosures.observeAll()

    init {
        viewModelScope.launch {
            settingsRepository.preferences.collect {
                settingsRepository.applyOvertimePayoutClearing(today)
            }
        }
    }

    val ui = combine(
        combine(year, month, selected, importFeedback) { y, m, sel, message ->
            Selection(y, m, sel, message)
        },
        settingsRepository.preferences,
        marks,
        closures,
        imported,
    ) { selection, prefs, entries, closed, mojou ->
        val y = selection.year
        val m = selection.month
        val sel = selection.selected
        val message = selection.message
        val settings = settingsRepository.calendarSettings(prefs, y)
        val extra = closed.map { LocalDate.parse(it.date) }.toSet()
        val marked = entries.mapNotNull { entity ->
            val type = runCatching { DayEntryType.valueOf(entity.type) }.getOrNull() ?: return@mapNotNull null
            val place = entity.place?.let { runCatching { WorkPlace.valueOf(it) }.getOrNull() }
            MarkedDay(LocalDate.parse(entity.date), type, place, entity.minutes, entity.halfDay)
        }
        val days = DayMath.resolveYear(y, marked, settings, extra, today)
        val importedDays = mojou.map { it.toDay() }.associateBy { it.date }
        YearUiState(
            year = y,
            month = m,
            today = today,
            settings = settings,
            days = days,
            balances = DayMath.balances(y, marked, settings, today, extra),
            bridges = DayMath.bridges(days.values, today, settings.bridgeFreeDays),
            selected = sel,
            importedDays = importedDays,
            overtime = importedDays.values.takeIf { it.isNotEmpty() }?.let { MojouMapper.overtime(it.toList()) },
            importMessage = message,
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

    fun setOvertimePayoutEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setOvertimePayoutEnabled(enabled) }
    }

    fun setOvertimePayoutDates(dates: List<MonthDay>) {
        viewModelScope.launch { settingsRepository.setOvertimePayoutDates(dates) }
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

    fun clearImportMessage() {
        importFeedback.value = null
    }

    fun importFromUri(uri: Uri) {
        viewModelScope.launch {
            val html = runCatching {
                app.contentResolver.openInputStream(uri)?.use { stream ->
                    stream.bufferedReader(Charsets.UTF_8).readText()
                }
            }.getOrNull()
            importFeedback.value = if (html == null) {
                "Die Datei konnte nicht gelesen werden."
            } else {
                importJournal(html)
            }
        }
    }

    fun importHtml(html: String) {
        viewModelScope.launch {
            importFeedback.value = importJournal(html)
        }
    }

    private suspend fun importJournal(html: String): String {
        val journal = try {
            MojouHtmlParser.parse(html)
        } catch (_: Exception) {
            return "Das ist kein Interflex-Monatsjournal (mojoudata.html)."
        }
        if (journal.days.isEmpty()) return "Im Journal stehen keine Tage."
        val start = journal.days.minOf { it.date }
        val end = journal.days.maxOf { it.date }
        val existing = dao.datesBetween(start.toString(), end.toString())
            .map { LocalDate.parse(it) }
            .toSet()
        val marks = MojouMapper.marksToInsert(journal.days, existing)
        val skipped = journal.days.count { day ->
            MojouMapper.toMarkedDay(day) != null && day.date in existing
        }
        val entities = marks.map { mark ->
            val tracksPlace = mark.type == DayEntryType.HOMEOFFICE || mark.type == DayEntryType.DIENSTREISE
            if (mark.type == DayEntryType.HOMEOFFICE) settingsRepository.allowHomeOffice(mark.date)
            DayEntryEntity(
                date = mark.date.toString(),
                type = mark.type.name,
                place = if (tracksPlace) (mark.place ?: WorkPlace.GERMANY).name else null,
                minutes = null,
                halfDay = false,
            )
        }
        if (entities.isNotEmpty()) dao.upsertAll(entities)
        mojouDao.upsertAll(journal.days.map { it.toEntity() })
        val overtime = MojouMapper.overtime(journal.days)
        val period = journal.period?.let { "${it.monthValue}/${it.year}" } ?: "${start.monthValue}/${start.year}"
        return buildString {
            append("Interflex $period: ${journal.days.size} Tage gelesen. ")
            append("${marks.size} Kalendertage neu gelegt")
            if (skipped > 0) append(", $skipped unangetastet")
            append(". Überstunden ${MojouHours.format(overtime.balanceMinutes)}")
            overtime.asOf?.let { append(" (Stand ${it.dayOfMonth}.${it.monthValue}.)") }
            overtime.overtimeAvailableMinutes?.let { append(" · TU ${MojouHours.format(it)}") }
            append(". Im Journal ${germanDays(overtime.germanyDays)} Homeoffice Deutschland.")
        }
    }

    private fun germanDays(count: Int): String {
        return if (count == 1) "1 Tag" else "$count Tage"
    }

    private data class Selection(
        val year: Int,
        val month: Int,
        val selected: LocalDate?,
        val message: String?,
    )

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
