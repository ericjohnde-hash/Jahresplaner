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
fun YearRoute(viewModel: YearViewModel, onOpenSettings: () -> Unit) {
    val state by viewModel.ui.collectAsStateWithLifecycle()
    YearScreen(
        state = state,
        onShiftYear = viewModel::shiftYear,
        onShiftMonth = viewModel::shiftMonth,
        onSetMonth = viewModel::setMonth,
        onSelect = viewModel::select,
        onOpenSettings = onOpenSettings,
        onSetEntry = viewModel::setEntry,
        onClearEntry = viewModel::clearEntry,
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
    onSetEntry: (LocalDate, de.ericjohnde.jahresplaner.core.DayEntryType) -> Unit,
    onClearEntry: (LocalDate) -> Unit,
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
            BalanceCard(state)
            MonthPager(
                state = state,
                palette = palette,
                onShiftMonth = onShiftMonth,
                onSetMonth = onSetMonth,
                onSelect = onSelect,
                modifier = Modifier.weight(1f),
            )
            Legend(palette)
        }
    }
    val selected = state.selected?.let { state.days[it] }
    if (selected != null) {
        DaySheet(
            day = selected,
            state = state.settings.state,
            onSelect = { onSetEntry(selected.date, it) },
            onClear = { onClearEntry(selected.date) },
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
private fun BalanceCard(state: YearUiState) {
    val balances = state.balances
    val vacationColor = if (balances.vacationRemaining < 0) {
        MaterialTheme.colorScheme.secondary
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val ausgleichColor = if (balances.ausgleichOpen < 0) {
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
                        text = balances.vacationRemaining.toString(),
                        style = MaterialTheme.typography.headlineLarge.copy(fontFamily = FontFamily.Serif),
                        color = vacationColor,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Ausgleich offen", style = MaterialTheme.typography.labelMedium)
                    Text(
                        text = balances.ausgleichOpen.toString(),
                        style = MaterialTheme.typography.headlineSmall.copy(fontFamily = FontFamily.Serif),
                        color = ausgleichColor,
                    )
                }
            }
            Text(
                text = "Anspruch ${balances.vacationEntitlement} · Übertrag ${balances.vacationCarryover} · genommen ${balances.vacationTaken} · geplant ${balances.vacationPlanned}",
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                text = "Ausgleich aus Feiertagen ${balances.ausgleichOwed} · genommen ${balances.ausgleichTaken} · geplant ${balances.ausgleichPlanned}",
                style = MaterialTheme.typography.bodySmall,
            )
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
    val label = day.entry?.short
        ?: day.luxembourgHoliday?.short
        ?: if (day.display == DisplayKind.TEILZEIT) "Frei" else day.germanHoliday?.short
        ?: ""
    val description = buildString {
        append(day.date.format(spokenDate))
        append(", ")
        append(label.ifBlank { if (day.display == DisplayKind.WOCHENENDE) "Wochenende" else "Arbeitstag" })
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
        if (day.germanHoliday != null && day.luxembourgHoliday == null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(6.dp)
                    .background(palette.deMarker, CircleShape),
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
private fun Legend(palette: DayPalette) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LegendItem("Urlaub", palette.vacation, palette.ink)
        LegendItem("Feiertag", palette.holiday, palette.ink)
        LegendItem("Ausgleich", palette.ausgleich, palette.ink)
        LegendItem("Homeoffice", palette.home, palette.ink)
        LegendItem("Reise", palette.trip, palette.ink)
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
    DisplayKind.URLAUB -> palette.vacation
    DisplayKind.AUSGLEICH -> palette.ausgleich
    DisplayKind.HOMEOFFICE -> palette.home
    DisplayKind.DIENSTREISE -> palette.trip
    DisplayKind.GLEITTAG -> palette.flex
    DisplayKind.KRANKHEIT -> palette.sick
}
