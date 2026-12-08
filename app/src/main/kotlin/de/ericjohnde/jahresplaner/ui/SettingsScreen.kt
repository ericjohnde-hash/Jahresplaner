package de.ericjohnde.jahresplaner.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import de.ericjohnde.jahresplaner.core.DayMath
import de.ericjohnde.jahresplaner.core.GermanState
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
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
    onFlexHours: (Int) -> Unit,
    onFlexHoursPerDay: (Int) -> Unit,
    onOutsideLimit: (Int) -> Unit,
    onSchoolInLuxembourg: (Boolean) -> Unit,
    onBankHolidays: (Boolean) -> Unit,
    onBridgeFreeDays: (Int) -> Unit,
    onPurchaseStart: (LocalDate?) -> Unit,
    onPurchaseDays: (Int) -> Unit,
    onHomeOfficeWeekdays: (Set<DayOfWeek>) -> Unit,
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
            Text("Bankfeiertage", style = MaterialTheme.typography.titleMedium)
            Text(
                "Karfreitag ist dann frei und mindert keinen Urlaub. Heiligabend gilt ab Mittag, der Vormittag bleibt ein Arbeitstag. Am Wochenende entsteht kein Ausgleichstag.",
                style = MaterialTheme.typography.bodyMedium,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = !state.settings.bankHolidays,
                    onClick = { onBankHolidays(false) },
                    label = { Text("Aus") },
                )
                FilterChip(
                    selected = state.settings.bankHolidays,
                    onClick = { onBankHolidays(true) },
                    label = { Text("An") },
                )
            }
            Text("Keine Arbeitstage", style = MaterialTheme.typography.titleMedium)
            Text(
                "Samstag und Sonntag sind voreingestellt. Markiere weitere Tage, die dein Vertrag frei lässt, etwa einen Teilzeittag. Diese Tage mindern keinen Urlaub.",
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
            Text(
                "Fällt ein luxemburgischer Feiertag auf einen solchen Tag, bleibt das Urlaubskonto unberührt. Es entsteht ein Ausgleichstag, kein zusätzlicher Urlaubstag. Den nimmst du an einem Arbeitstag als Ausgleich.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text("Homeoffice ab heute", style = MaterialTheme.typography.titleMedium)
            Text(
                "Die gewählten Wochentage stehen ab heute als Homeoffice im Kalender. Das gilt für Arbeitstage ohne eigenen Eintrag und zählt als Tag in Deutschland. Feiertage und freie Tage bleiben aus. Einen einzelnen Tag hebst du im Kalender auf.",
                style = MaterialTheme.typography.bodyMedium,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DayOfWeek.values().forEach { day ->
                    val selected = day in state.settings.homeOfficeWeekdays
                    FilterChip(
                        selected = selected,
                        onClick = {
                            val next = state.settings.homeOfficeWeekdays.toMutableSet()
                            if (selected) next.remove(day) else next.add(day)
                            onHomeOfficeWeekdays(next)
                        },
                        label = {
                            Text(day.getDisplayName(TextStyle.SHORT, Locale.GERMAN))
                        },
                    )
                }
            }
            Text("Schulferien", style = MaterialTheme.typography.titleMedium)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = !state.settings.schoolInLuxembourg,
                    onClick = { onSchoolInLuxembourg(false) },
                    label = { Text(state.settings.state.label) },
                )
                FilterChip(
                    selected = state.settings.schoolInLuxembourg,
                    onClick = { onSchoolInLuxembourg(true) },
                    label = { Text("Luxemburg") },
                )
            }
            Text("Brückentage", style = MaterialTheme.typography.titleMedium)
            BridgeDayMenu(selected = state.settings.bridgeFreeDays, onSelect = onBridgeFreeDays)
            Text(
                "Die Liste zeigt Vorschläge mit mindestens so vielen freien Tagen je Urlaubstag. Bei 5 bleiben auch bessere stehen, schwächere entfallen.",
                style = MaterialTheme.typography.bodyMedium,
            )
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
            Text("Urlaubskauf", style = MaterialTheme.typography.titleMedium)
            Text(
                "Startdatum und Anzahl. Die Tage liegen fest auf den nächsten Arbeitstagen und erhöhen den Urlaubsanspruch nicht. Wochenende, Teilzeit und luxemburgische Feiertage werden übersprungen.",
                style = MaterialTheme.typography.bodyMedium,
            )
            PurchaseDateField(selected = state.settings.purchaseStart, onSelect = onPurchaseStart)
            PurchaseDayMenu(selected = state.settings.purchaseDays, onSelect = onPurchaseDays)
            val placed = DayMath.purchasedVacationDates(state.settings)
            if (placed.isNotEmpty()) {
                val placedFormat = DateTimeFormatter.ofPattern("d. MMM", Locale.GERMAN)
                Text(
                    "Gelegt auf ${placed.joinToString(", ") { it.format(placedFormat) }}.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Text("Tage außerhalb Luxemburgs", style = MaterialTheme.typography.titleMedium)
            NumberField(
                label = "Grenze",
                value = state.settings.outsideDayLimit,
                onValue = onOutsideLimit,
            )
            Text(
                "Voreingestellt sind 34 Tage. Ab vier Tagen davor färbt sich der Zähler.",
                style = MaterialTheme.typography.bodySmall,
            )
            Text("Gleitzeit ${state.year}", style = MaterialTheme.typography.titleMedium)
            NumberField(
                label = "Stunden auf dem Konto",
                value = state.settings.flexHours,
                onValue = onFlexHours,
            )
            NumberField(
                label = "Stunden pro Gleittag",
                value = state.settings.flexHoursPerDay,
                onValue = onFlexHoursPerDay,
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BridgeDayMenu(selected: Int, onSelect: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val value = selected.coerceIn(4, 8)
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = value.toString(),
            onValueChange = {},
            readOnly = true,
            label = { Text("Freie Tage je Urlaubstag") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth(),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            (4..8).forEach { days ->
                DropdownMenuItem(
                    text = { Text(days.toString()) },
                    onClick = {
                        onSelect(days)
                        expanded = false
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PurchaseDateField(selected: LocalDate?, onSelect: (LocalDate?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val formatter = remember { DateTimeFormatter.ofPattern("d. MMMM yyyy", Locale.GERMAN) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.weight(1f)) {
            OutlinedTextField(
                value = selected?.format(formatter).orEmpty(),
                onValueChange = {},
                readOnly = true,
                enabled = false,
                label = { Text("Startdatum") },
                placeholder = { Text("Kein Datum") },
                colors = OutlinedTextFieldDefaults.colors(
                    disabledTextColor = MaterialTheme.colorScheme.onSurface,
                    disabledBorderColor = MaterialTheme.colorScheme.outline,
                    disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    disabledPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clickable { open = true },
            )
        }
        if (selected != null) {
            TextButton(onClick = { onSelect(null) }) { Text("Löschen") }
        }
    }
    if (open) {
        val initial = selected?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initial)
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            onSelect(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
                        }
                        open = false
                    },
                ) { Text("Übernehmen") }
            },
            dismissButton = {
                TextButton(onClick = { open = false }) { Text("Abbrechen") }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PurchaseDayMenu(selected: Int, onSelect: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val value = selected.coerceIn(1, 20)
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = value.toString(),
            onValueChange = {},
            readOnly = true,
            label = { Text("Gekaufte Tage") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth(),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            (1..20).forEach { days ->
                DropdownMenuItem(
                    text = { Text(days.toString()) },
                    onClick = {
                        onSelect(days)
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
