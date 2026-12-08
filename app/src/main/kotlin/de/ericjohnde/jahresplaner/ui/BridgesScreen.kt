package de.ericjohnde.jahresplaner.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import de.ericjohnde.jahresplaner.core.BridgeSuggestion
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dayFormat = DateTimeFormatter.ofPattern("E, d. MMM", Locale.GERMAN)
private val shortFormat = DateTimeFormatter.ofPattern("d. MMM", Locale.GERMAN)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BridgesScreen(
    state: YearUiState,
    onBack: () -> Unit,
    onOpenDay: (LocalDate) -> Unit,
) {
    val outside = state.bridges.filter { !it.duringSchoolHoliday }
    val during = state.bridges.filter { it.duringSchoolHoliday }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Brückentage ${state.year}") },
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                "Mindestens ${state.settings.bridgeFreeDays} freie Tage je Urlaubstag, ab heute.",
                style = MaterialTheme.typography.bodyMedium,
            )
            BridgeSection("Außerhalb der Schulferien", outside, onOpenDay)
            BridgeSection("In den Schulferien", during, onOpenDay)
            if (outside.isEmpty() && during.isEmpty()) {
                Text(
                    "Im restlichen Jahr liegt kein Brückentag mit mindestens ${state.settings.bridgeFreeDays} freien Tagen je Urlaubstag.",
                )
            }
        }
    }
}

@Composable
private fun BridgeSection(
    title: String,
    bridges: List<BridgeSuggestion>,
    onOpenDay: (LocalDate) -> Unit,
) {
    if (bridges.isEmpty()) return
    Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
    bridges.forEach { bridge ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpenDay(bridge.vacationDays.first()) }
                .padding(vertical = 8.dp),
        ) {
            Text(bridge.vacationDays.joinToString(" · ") { it.format(dayFormat) }, style = MaterialTheme.typography.bodyLarge)
            val cost = bridge.vacationDays.size
            val costLabel = if (cost == 1) "1 Urlaubstag" else "$cost Urlaubstage"
            Text(
                "${bridge.freeDayCount} freie Tage für $costLabel, ${bridge.freeFrom.format(shortFormat)}–${bridge.freeUntil.format(shortFormat)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
            )
        }
        HorizontalDivider()
    }
}
