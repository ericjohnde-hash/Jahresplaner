package de.ericjohnde.jahresplaner.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import de.ericjohnde.jahresplaner.core.GermanState
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: YearUiState,
    onBack: () -> Unit,
    onState: (GermanState) -> Unit,
    onPartTime: (Set<DayOfWeek>) -> Unit,
    onEntitlement: (Int) -> Unit,
    onCarryover: (Int) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Einstellungen") },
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
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                "Feiertage am Arbeitsort sind die luxemburgischen. Feiertage deines Bundeslands werden markiert. Liegt so ein Tag nicht auch in Luxemburg, bleibt er ein Arbeitstag.",
                style = MaterialTheme.typography.bodyMedium,
            )
            StateMenu(selected = state.settings.state, onState = onState)
            Text("Vertraglich frei", style = MaterialTheme.typography.titleMedium)
            Text(
                "Diese Wochentage mindern keinen Urlaub. Ein luxemburgischer Feiertag darauf wird zum Ausgleichstag.",
                style = MaterialTheme.typography.bodyMedium,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DayOfWeek.values().forEach { day ->
                    val selected = day in state.settings.partTimeOff
                    FilterChip(
                        selected = selected,
                        onClick = {
                            val next = state.settings.partTimeOff.toMutableSet()
                            if (selected) next.remove(day) else next.add(day)
                            onPartTime(next)
                        },
                        label = {
                            Text(day.getDisplayName(TextStyle.SHORT, Locale.GERMAN))
                        },
                    )
                }
            }
            Text("Urlaub ${state.year}", style = MaterialTheme.typography.titleMedium)
            NumberField(
                label = "Anspruch",
                value = state.settings.vacationEntitlement,
                onValue = onEntitlement,
            )
            NumberField(
                label = "Übertrag aus dem Vorjahr",
                value = state.settings.vacationCarryover,
                onValue = onCarryover,
            )
            Text(
                "Der Anspruch ist mit 26 Tagen voreingestellt, das ist der gesetzliche Mindesturlaub in Luxemburg. Passe ihn an deinen Vertrag an. Gemeindliche Feiertage fehlen hier, etwa Mariä Himmelfahrt in Teilen Bayerns. Die trägst du selbst als Gleittag ein.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StateMenu(selected: GermanState, onState: (GermanState) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = selected.label,
            onValueChange = {},
            readOnly = true,
            label = { Text("Bundesland") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth(),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            GermanState.entries.forEach { state ->
                DropdownMenuItem(
                    text = { Text(state.label) },
                    onClick = {
                        onState(state)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun NumberField(label: String, value: Int, onValue: (Int) -> Unit) {
    var text by remember(value) { mutableStateOf(value.toString()) }
    OutlinedTextField(
        value = text,
        onValueChange = { raw ->
            val digits = raw.filter { it.isDigit() }.take(3)
            text = digits
            onValue(digits.toIntOrNull() ?: 0)
        },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
    )
}
