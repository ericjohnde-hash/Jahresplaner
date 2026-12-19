package de.ericjohnde.jahresplaner.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.ericjohnde.jahresplaner.core.DayMath
import de.ericjohnde.jahresplaner.core.DisplayKind
import de.ericjohnde.jahresplaner.core.MojouHours
import de.ericjohnde.jahresplaner.core.MojouMapper
import de.ericjohnde.jahresplaner.core.ResolvedDay
import de.ericjohnde.jahresplaner.ui.theme.DayPalette
import de.ericjohnde.jahresplaner.ui.theme.LocalDayPalette
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val monthName = DateTimeFormatter.ofPattern("MMMM", Locale.GERMAN)
private val spokenDate = DateTimeFormatter.ofPattern("d. MMMM yyyy", Locale.GERMAN)

@Composable
fun YearRoute(
    viewModel: YearViewModel,
    onOpenSettings: () -> Unit,
    onOpenBridges: () -> Unit,
    onOpenJournal: () -> Unit,
) {
    val state by viewModel.ui.collectAsStateWithLifecycle()
    YearScreen(
        state = state,
        onShiftYear = viewModel::shiftYear,
        onShiftMonth = viewModel::shiftMonth,
        onSetMonth = viewModel::setMonth,
        onSelect = viewModel::select,
        onOpenSettings = onOpenSettings,
        onOpenBridges = onOpenBridges,
        onOpenJournal = onOpenJournal,
        onSaveEntry = viewModel::saveEntry,
        onClearEntry = viewModel::clearEntry,
        onExcludeHomeOffice = viewModel::excludeHomeOffice,
        onAllowHomeOffice = viewModel::allowHomeOffice,
        onSchoolClosed = viewModel::setSchoolClosed,
    )
}

@Composable
fun YearScreen(
    state: YearUiState,
    onShiftYear: (Int) -> Unit,
    onShiftMonth: (Int) -> Unit,
    onSetMonth: (Int) -> Unit,
    onSelect: (LocalDate?) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenBridges: () -> Unit,
    onOpenJournal: () -> Unit,
    onSaveEntry: (LocalDate, de.ericjohnde.jahresplaner.core.DayEntryType, de.ericjohnde.jahresplaner.core.WorkPlace?, Int?, Boolean) -> Unit,
    onClearEntry: (LocalDate) -> Unit,
    onExcludeHomeOffice: (LocalDate) -> Unit,
    onAllowHomeOffice: (LocalDate) -> Unit,
    onSchoolClosed: (LocalDate, Boolean) -> Unit,
) {
    val palette = LocalDayPalette.current
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Jahresplaner") },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = "Einstellungen")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            Stepper(
                label = state.year.toString(),
                description = "Jahr",
                onPrevious = { onShiftYear(-1) },
                onNext = { onShiftYear(1) },
            )
            state.importMessage?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            BalanceCard(state, onOpenBridges, onOpenJournal)
            MonthPager(
                state = state,
                palette = palette,
                onShiftMonth = onShiftMonth,
                onSetMonth = onSetMonth,
                onSelect = onSelect,
                modifier = Modifier.weight(1f),
            )
            Legend(palette, state.settings.bankHolidays, state.settings.purchaseStart != null)
        }
    }
    val selected = state.selected?.let { state.days[it] }
    if (selected != null) {
        DaySheet(
            day = selected,
            imported = state.importedDays[selected.date],
            state = state.settings.state,
            onSave = { type, place, minutes, halfDay ->
                onSaveEntry(selected.date, type, place, minutes, halfDay)
            },
            onClear = { onClearEntry(selected.date) },
            onExcludeHomeOffice = { onExcludeHomeOffice(selected.date) },
            onAllowHomeOffice = { onAllowHomeOffice(selected.date) },
            onSchoolClosed = { onSchoolClosed(selected.date, it) },
            onDismiss = { onSelect(null) },
        )
    }
}

@Composable
private fun Stepper(
    label: String,
    description: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        IconButton(onClick = onPrevious) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "$description zurück")
        }
        Text(
            text = label,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
        IconButton(onClick = onNext) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "$description weiter")
        }
    }
}

@Composable
private fun BalanceCard(state: YearUiState, onOpenBridges: () -> Unit, onOpenJournal: () -> Unit) {
    val balances = state.balances
    val vacationColor = if (balances.vacationRemaining < 0) {
        MaterialTheme.colorScheme.secondary
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val outsideColor = if (balances.outsideDays >= balances.outsideWarningAt) {
        MaterialTheme.colorScheme.secondary
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Resturlaub", style = MaterialTheme.typography.labelMedium)
                    Text(
                        text = DayMath.formatDays(balances.vacationRemaining),
                        style = MaterialTheme.typography.headlineLarge.copy(fontFamily = FontFamily.Serif),
                        color = vacationColor,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Außerhalb", style = MaterialTheme.typography.labelMedium)
                    Text(
                        text = "${balances.outsideDays}/${balances.outsideDayLimit}",
                        style = MaterialTheme.typography.headlineSmall.copy(fontFamily = FontFamily.Serif),
                        color = outsideColor,
                    )
                }
            }
            Text(
                text = "Anspruch ${DayMath.formatDays(balances.vacationEntitlement)} · Übertrag ${DayMath.formatDays(balances.vacationCarryover)} · Ersatztage ${DayMath.formatDays(balances.replacementDays)} · genommen ${DayMath.formatDays(balances.vacationTaken)} · geplant ${DayMath.formatDays(balances.vacationPlanned)}",
                style = MaterialTheme.typography.bodySmall,
            )
            val quotaPercent = MojouMapper.quotaPercent(balances.germanyDays, balances.outsideDayLimit)
            Text(
                text = "Deutschland ${balances.germanyDays} von ${balances.outsideDayLimit} ($quotaPercent %) · Drittstaat ${balances.thirdDays} · geplant ${balances.outsidePlanned} · Quote ${state.settings.outsideQuota.label}",
                style = MaterialTheme.typography.bodySmall,
            )
            val overtime = state.overtime
            if (overtime?.balanceMinutes != null) {
                val asOf = overtime.asOf?.format(DateTimeFormatter.ofPattern("d.M.", Locale.GERMAN))
                Text(
                    text = buildString {
                        append("Überstunden ${MojouHours.format(overtime.balanceMinutes)}")
                        if (asOf != null) append(" Stand $asOf")
                        overtime.overtimeAvailableMinutes?.let { append(" · TU ${MojouHours.format(it)}") }
                        append(" · Journal ${overtime.germanyDays} DE")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.clickable(onClick = onOpenJournal),
                )
            }
            Text(
                text = "Gleitzeit ${balances.flexHoursRemaining} h · Gleittage ${balances.flexDays}",
                style = MaterialTheme.typography.bodySmall,
            )
            if (state.settings.overtimePayoutEnabled) {
                val nextPayout = balances.overtimePayoutDate
                if (nextPayout != null) {
                    Text(
                        "Nächste Überstundenauszahlung ${nextPayout.format(DateTimeFormatter.ofPattern("d. MMMM", Locale.GERMAN))}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            val payoutDate = balances.overtimePayoutDate
            if (balances.flexHoursUnplanned > 0 && payoutDate != null) {
                Text(
                    "Noch ${balances.flexHoursUnplanned} h Überstunden bis zum ${payoutDate.format(DateTimeFormatter.ofPattern("d. MMM", Locale.GERMAN))} abbauen, sonst werden sie ausgezahlt.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            if (balances.carryoverExpired > 0) {
                Text(
                    "${DayMath.formatDays(balances.carryoverExpired)} Übertragstage sind am ${balances.carryoverDeadline.format(DateTimeFormatter.ofPattern("d. MMM", Locale.GERMAN))} verfallen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            } else if (balances.vacationCarryover > 0 && balances.carryoverUnplanned > 0) {
                Text(
                    "Noch ${DayMath.formatDays(balances.carryoverUnplanned)} Übertragtage bis zum ${balances.carryoverDeadline.format(DateTimeFormatter.ofPattern("d. MMM", Locale.GERMAN))} planen, sonst verfallen sie.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            if (state.settings.purchaseStart != null) {
                Text(
                    text = "Urlaubskauf ${balances.purchaseTaken + balances.purchasePlanned} von ${balances.purchaseDays} · geplant ${balances.purchasePlanned}",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (balances.outsideDays > balances.outsideDayLimit) {
                Text(
                    "Die Grenze von ${balances.outsideDayLimit} Tagen ist überschritten.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            } else if (balances.outsideDays >= balances.outsideWarningAt) {
                Text(
                    "Noch ${balances.outsideDayLimit - balances.outsideDays} Tage bis zur Grenze.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            Row {
                androidx.compose.material3.TextButton(onClick = onOpenJournal) {
                    Text("Zeiten")
                }
                androidx.compose.material3.TextButton(onClick = onOpenBridges) {
                    Text("Brückentage")
                }
            }
        }
    }
}

@Composable
private fun MonthPager(
    state: YearUiState,
    palette: DayPalette,
    onShiftMonth: (Int) -> Unit,
    onSetMonth: (Int) -> Unit,
    onSelect: (LocalDate?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val pagerState = rememberPagerState(initialPage = state.month - 1, pageCount = { 12 })
    LaunchedEffect(state.year, state.month) {
        val target = state.month - 1
        if (pagerState.currentPage != target) pagerState.scrollToPage(target)
    }
    LaunchedEffect(pagerState.settledPage) {
        onSetMonth(pagerState.settledPage + 1)
    }
    Column(modifier = modifier.fillMaxWidth()) {
        val shown = LocalDate.of(state.year, state.month, 1)
        Stepper(
            label = shown.format(monthName).replaceFirstChar { it.titlecase(Locale.GERMAN) },
            description = "Monat",
            onPrevious = { onShiftMonth(-1) },
            onNext = { onShiftMonth(1) },
        )
        Text(
            text = "Feiertage: Luxemburg und ${state.settings.state.label}",
            style = MaterialTheme.typography.labelMedium,
            color = palette.muted,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 4.dp),
            textAlign = TextAlign.Center,
        )
        WeekdayHeader(palette)
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) { page ->
            MonthGrid(
                year = state.year,
                month = page + 1,
                today = state.today,
                days = state.days,
                palette = palette,
                onSelect = onSelect,
            )
        }
    }
}

@Composable
private fun WeekdayHeader(palette: DayPalette) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
    ) {
        listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So").forEachIndexed { index, label ->
            Text(
                text = label,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelMedium,
                color = if (index >= 5) palette.muted else palette.ink,
            )
        }
    }
}

@Composable
private fun MonthGrid(
    year: Int,
    month: Int,
    today: LocalDate,
    days: Map<LocalDate, ResolvedDay>,
    palette: DayPalette,
    onSelect: (LocalDate) -> Unit,
) {
    val weeks = DayMath.monthGrid(year, month)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        weeks.forEach { week ->
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                week.forEach { date ->
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        if (date != null) {
                            val day = days[date]
                            if (day != null) {
                                DayCell(day, today, palette) { onSelect(date) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    day: ResolvedDay,
    today: LocalDate,
    palette: DayPalette,
    onClick: () -> Unit,
) {
    val fill = day.display.fill(palette)
    val label = when {
        day.display == DisplayKind.KAUF -> "Kauf"
        day.halfDay &&
            (day.entry == de.ericjohnde.jahresplaner.core.DayEntryType.URLAUB ||
                day.entry == de.ericjohnde.jahresplaner.core.DayEntryType.AUSGLEICH) -> "½"
        day.entry == de.ericjohnde.jahresplaner.core.DayEntryType.AUSGLEICH ->
            de.ericjohnde.jahresplaner.core.DayEntryType.URLAUB.short
        else -> day.entry?.short
            ?: day.luxembourgHoliday?.short
            ?: day.bankHoliday?.short
            ?: if (day.display == DisplayKind.TEILZEIT) "Frei" else day.germanHoliday?.short
            ?: ""
    }
    val description = buildString {
        append(day.date.format(spokenDate))
        append(", ")
        append(label.ifBlank { if (day.display == DisplayKind.WOCHENENDE) "Wochenende" else "Arbeitstag" })
        if (day.bankHoliday != null) append(", Bankfeiertag")
        if (day.halfDay) append(", halber Urlaub")
        if (day.purchasedVacation) append(", gekaufter Urlaub")
        if (day.schoolClosed) append(", Schule geschlossen")
    }
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier = Modifier
            .padding(1.dp)
            .fillMaxSize()
            .clip(shape)
            .background(fill)
            .border(
                width = if (day.date == today) 2.dp else 0.dp,
                color = if (day.date == today) palette.today else Color.Transparent,
                shape = shape,
            )
            .clickable(onClick = onClick)
            .semantics { contentDescription = description },
    ) {
        Text(
            text = day.date.dayOfMonth.toString(),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 4.dp, top = 2.dp),
            fontSize = 13.sp,
            color = palette.ink,
        )
        if (day.germanHoliday != null && day.luxembourgHoliday == null && day.display != DisplayKind.BANK) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(6.dp)
                    .background(palette.deMarker, CircleShape),
            )
        }
        if (day.bankHoliday?.afternoonOnly == true) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(4.dp)
                    .size(6.dp)
                    .background(palette.bank, CircleShape),
            )
        }
        if (day.schoolClosed) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(4.dp)
                    .size(6.dp)
                    .background(palette.school, CircleShape),
            )
        }
        if (label.isNotEmpty()) {
            Text(
                text = label,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 3.dp, end = 2.dp, bottom = 2.dp),
                fontSize = 9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = palette.muted,
            )
        }
    }
}

@Composable
private fun Legend(palette: DayPalette, bankHolidays: Boolean, purchase: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LegendItem("Urlaub", palette.vacation, palette.ink)
        LegendItem("Feiertag", palette.holiday, palette.ink)
        if (bankHolidays) LegendItem("Bank", palette.bank, palette.ink)
        if (purchase) LegendItem("Kauf", palette.purchase, palette.ink)
        LegendItem("Homeoffice", palette.home, palette.ink)
        LegendItem("Reise", palette.trip, palette.ink)
        LegendItem("Schule", palette.school, palette.ink)
    }
}

@Composable
private fun LegendItem(label: String, fill: Color, ink: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier = Modifier
                .size(width = 18.dp, height = 12.dp)
                .background(fill, RoundedCornerShape(4.dp))
                .border(1.dp, ink.copy(alpha = 0.2f), RoundedCornerShape(4.dp)),
        )
        Text(label, style = MaterialTheme.typography.labelMedium, color = ink)
    }
}

private fun DisplayKind.fill(palette: DayPalette): Color = when (this) {
    DisplayKind.BUERO -> palette.office
    DisplayKind.WOCHENENDE -> palette.weekend
    DisplayKind.TEILZEIT -> palette.partTime
    DisplayKind.FEIERTAG -> palette.holiday
    DisplayKind.BANK -> palette.bank
    DisplayKind.KAUF -> palette.purchase
    DisplayKind.URLAUB -> palette.vacation
    DisplayKind.AUSGLEICH -> palette.vacation
    DisplayKind.HOMEOFFICE -> palette.home
    DisplayKind.DIENSTREISE -> palette.trip
    DisplayKind.GLEITTAG -> palette.flex
    DisplayKind.KRANKHEIT -> palette.sick
}
