package de.ericjohnde.jahresplaner.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.ericjohnde.jahresplaner.core.MojouDay
import de.ericjohnde.jahresplaner.core.MojouHours
import de.ericjohnde.jahresplaner.core.MojouMapper
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dayFormat = DateTimeFormatter.ofPattern("EEEE, d. MMMM", Locale.GERMAN)
private val monthFormat = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.GERMAN)
private val asOfFormat = DateTimeFormatter.ofPattern("d. MMM", Locale.GERMAN)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JournalScreen(
    state: YearUiState,
    onBack: () -> Unit,
    onOpenDay: (LocalDate) -> Unit,
) {
    val days = state.importedDays.values.sortedBy { it.date }
    val overtime = state.overtime
    val quotaPercent = MojouMapper.quotaPercent(state.balances.germanyDays, state.balances.outsideDayLimit)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Zeiten ${state.year}") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Deutschlandquote ${state.balances.germanyDays} von ${state.balances.outsideDayLimit} ($quotaPercent %) · Quote ${state.settings.outsideQuota.label}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (state.settings.overtimePayoutEnabled) {
                        val nextPayout = state.balances.overtimePayoutDate
                        if (nextPayout != null) {
                            Text(
                                "Nächste Überstundenauszahlung ${nextPayout.format(asOfFormat)}",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                    val payoutDate = state.balances.overtimePayoutDate
                    if (state.balances.flexHoursUnplanned > 0 && payoutDate != null) {
                        Text(
                            "Noch ${state.balances.flexHoursUnplanned} h Überstunden bis zum ${payoutDate.format(asOfFormat)} abbauen, sonst werden sie ausgezahlt.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                    if (overtime != null) {
                        val periodStart = overtime.periodStart
                        val periodEnd = overtime.periodEnd
                        if (periodStart != null && periodEnd != null) {
                            Text(
                                "Journal ${periodStart.format(asOfFormat)}–${periodEnd.format(asOfFormat)}",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        Text(
                            "Überstunden ${MojouHours.format(overtime.balanceMinutes)}" +
                                (overtime.asOf?.let { " Stand ${it.format(asOfFormat)}" } ?: "") +
                                " · TU ${MojouHours.format(overtime.overtimeAvailableMinutes)}",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        if (overtime.lastDayBalanceMinutes != null) {
                            Text(
                                "Letzter Tagessaldo ${MojouHours.format(overtime.lastDayBalanceMinutes)}",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        Text(
                            "Im Journal ${germanDays(overtime.germanyDays)} Homeoffice Deutschland · ${flexDays(overtime.gleittage)}",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (overtime.overtimeUnusedMinutes != null || overtime.overtimeUsedMinutes != null) {
                            Text(
                                "ÜZ ungenutzt ${MojouHours.format(overtime.overtimeUnusedMinutes)} · genutzt ${MojouHours.format(overtime.overtimeUsedMinutes)}",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
                }
            }
            if (days.isEmpty()) {
                item {
                    Text(
                        "Noch kein Journal für ${state.year}. In den Einstellungen eine mojoudata.html wählen oder die Datei aus der Mail teilen.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                }
            } else {
                val grouped = days.groupBy { it.date.withDayOfMonth(1) }
                grouped.forEach { (monthStart, monthDays) ->
                    item {
                        Text(
                            monthStart.format(monthFormat).replaceFirstChar { it.titlecase(Locale.GERMAN) },
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                        )
                    }
                    items(monthDays, key = { it.date }) { day ->
                        JournalDayRow(day = day, onOpenDay = onOpenDay)
                    }
                }
            }
        }
    }
}

@Composable
private fun JournalDayRow(
    day: MojouDay,
    onOpenDay: (LocalDate) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpenDay(day.date) }
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            day.date.format(dayFormat).replaceFirstChar { it.titlecase(Locale.GERMAN) },
            style = MaterialTheme.typography.bodyLarge,
        )
        val heading = listOfNotNull(day.absenceReason, day.remark).joinToString(" · ")
        if (heading.isNotEmpty()) {
            Text(heading, style = MaterialTheme.typography.bodyMedium)
        }
        MojouMapper.punchLabel(day)?.let { punches ->
            Text(punches, style = MaterialTheme.typography.bodyMedium)
        }
        Text(
            "Soll ${MojouHours.format(day.targetMinutes)} · Ist ${MojouHours.format(day.actualMinutes)} · Pause ${MojouHours.format(day.pauseMinutes)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
        )
        Text(
            "Tagessaldo ${MojouHours.format(day.dayBalanceMinutes)} · Saldo ${MojouHours.format(day.balanceMinutes)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
        )
    }
    HorizontalDivider()
}

private fun germanDays(count: Int): String {
    return if (count == 1) "1 Tag" else "$count Tage"
}

private fun flexDays(count: Int): String {
    return if (count == 1) "1 Gleittag" else "$count Gleittage"
}
