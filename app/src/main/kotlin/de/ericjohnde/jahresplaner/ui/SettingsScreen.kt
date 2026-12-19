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
import de.ericjohnde.jahresplaner.core.MonthDay
import de.ericjohnde.jahresplaner.core.OutsideQuota
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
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
    onEntitlement: (Double) -> Unit,
    onCarryover: (Double) -> Unit,
    onFlexHours: (Int) -> Unit,
    onFlexHoursPerDay: (Int) -> Unit,
    onSchoolInLuxembourg: (Boolean) -> Unit,
    onBankHolidays: (Boolean) -> Unit,
    onBridgeFreeDays: (Int) -> Unit,
    onPurchaseStart: (LocalDate?) -> Unit,
    onPurchaseDays: (Int) -> Unit,
    onHomeOfficeWeekdays: (Set<DayOfWeek>) -> Unit,
    onOutsideQuota: (OutsideQuota) -> Unit,
    onCarryoverDeadline: (Int, Int) -> Unit,
    onOvertimePayoutEnabled: (Boolean) -> Unit = {},
    onOvertimePayoutDates: (List<MonthDay>) -> Unit = {},
    onImportFile: () -> Unit = {},
    onOpenJournal: () -> Unit = {},
    onDismissImportMessage: () -> Unit = {},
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
            Text("Interflex-Journal", style = MaterialTheme.typography.titleMedium)
            Text(
                "Die App liest das Monatsjournal (mojoudata.html). Fehlgründe wie Urlaub, Krankheit, Gleittag und Home Office De* werden nur auf leere Kalendertage gelegt. Deine bisherigen Einträge bleiben. Überstunden kommen aus der Spalte Saldo, die Deutschlandquote aus Home Office De* plus den übrigen Tagen in Deutschland.",
                style = MaterialTheme.typography.bodyMedium,
            )
            TextButton(onClick = onImportFile) {
                Text("Journaldatei wählen")
            }
            TextButton(onClick = onOpenJournal) {
                Text("Importierte Zeiten anzeigen")
            }
            state.importMessage?.let { message ->
                Text(message, style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = onDismissImportMessage) {
                    Text("Hinweis schließen")
                }
            }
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
                "Samstag und Sonntag sind voreingestellt. Markiere weitere Tage, die dein Vertrag frei lässt. Weniger als fünf Arbeitstage kürzen Urlaub und Ersatztage im selben Verhältnis. Vier Arbeitstage sind 80 Prozent.",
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
                "Ersatztage sind die luxemburgischen Feiertage auf Samstag oder Sonntag. Sie fließen in denselben Resturlaub wie Urlaub und Ruhetage. Die App kürzt sie mit dem Teilzeitanteil. Ein Feiertag auf einem zusätzlichen freien Wochentag legt keinen weiteren Tag an. Sonntagsarbeit legt einen Ruhetag in dasselbe Konto. Samstagsarbeit legt ein Viertel Tag auf das Gleitzeitkonto, Faktor 1,25 nach Bankentarif.",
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
            DayAmountField(
                label = "Anspruch bei fünf Arbeitstagen",
                value = state.settings.vacationEntitlement,
                onValue = onEntitlement,
            )
            DayAmountField(
                label = "Übertrag aus dem Vorjahr",
                value = state.settings.vacationCarryover,
                onValue = onCarryover,
            )
            CarryoverDeadlineField(
                year = state.year,
                month = state.settings.carryoverUntilMonth,
                day = state.settings.carryoverUntilDay,
                onSelect = onCarryoverDeadline,
            )
            Text(
                "Nicht genommener Übertrag verfällt nach diesem Tag. Voreingestellt ist der 31. März, Art. L. 233-10 Code du travail.",
                style = MaterialTheme.typography.bodySmall,
            )
            val workdays = DayMath.weeklyWorkdays(state.settings.partTimeOff)
            val effectiveLeave = DayMath.scaleByWorkdays(state.settings.vacationEntitlement, state.settings.partTimeOff)
            Text(
                if (workdays < 5) {
                    "Bei $workdays Arbeitstagen sind das ${workdays * 20} Prozent. Aus ${DayMath.formatDays(state.settings.vacationEntitlement)} Tagen werden ${DayMath.formatDays(effectiveLeave)}."
                } else {
                    "Fünf oder mehr Arbeitstage, der Anspruch gilt unverändert."
                },
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                "Voreingestellt sind 26 Tage, der gesetzliche Mindesturlaub in Luxemburg. Halbe Tage schreibst du mit Komma, zum Beispiel 35,5.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                "Bankentarif 2024 bis 2026, nur wenn dein Vertrag darunter fällt: Zum Grundurlaub kommt ein Alterszuschlag nach dem Geburtsjahr. Von 45 bis 49 Jahren ist das 1 Tag, von 50 bis 54 Jahren 2,5 Tage, ab 55 Jahren 3,5 Tage. Dazu 8,5 Ruhetage. Beides addierst du zum Anspruch, eine eigene Option gibt es dafür nicht. Beispiel ab 45 Jahren: 27 plus 8,5 ergibt 35,5. Die Ersatztage lässt du weg, die zählt der Kalender und kürzt sie bei Teilzeit mit.",
                style = MaterialTheme.typography.bodyMedium,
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
            Text(
                "25 % bleibt unter der allgemeinen EU-Schwelle, die Rente bleibt in Luxemburg. 50 % nutzt das Rahmenabkommen, der Arbeitgeber braucht eine A1. 80 % liegt darüber, nur mit Sondervereinbarung bleibt die luxemburgische Versicherung. 34 Tage ist die steuerliche Grenze im DBA. Die Prozentwerte rechnen sich aus den vertraglichen Arbeitstagen des Jahres, Teilzeit geht in denselben Nenner.",
                style = MaterialTheme.typography.bodyMedium,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutsideQuota.entries.forEach { quota ->
                    FilterChip(
                        selected = state.settings.outsideQuota == quota,
                        onClick = { onOutsideQuota(quota) },
                        label = { Text(quota.label) },
                    )
                }
            }
            val outsideLimit = DayMath.outsideDayLimit(state.year, state.settings)
            val workdaysInYear = DayMath.contractedWorkdays(state.year, state.settings)
            Text(
                if (state.settings.outsideQuota == OutsideQuota.TAX_34) {
                    "Grenze $outsideLimit Tage, unabhängig vom Teilzeitgrad."
                } else {
                    "Bei $workdaysInYear vertraglichen Arbeitstagen sind das $outsideLimit Tage."
                },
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
            Text("Überstundenauszahlung", style = MaterialTheme.typography.titleMedium)
            Text(
                "An den gewählten Tagen wird das Überstundenkonto ausgezahlt und das Gleitzeitkonto geleert. Voreingestellt sind der 1. Mai, der 1. September und der 1. Januar. Wenn dein Vertrag keine Auszahlung kennt, stellst du die Option aus.",
                style = MaterialTheme.typography.bodyMedium,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = !state.settings.overtimePayoutEnabled,
                    onClick = { onOvertimePayoutEnabled(false) },
                    label = { Text("Aus") },
                )
                FilterChip(
                    selected = state.settings.overtimePayoutEnabled,
                    onClick = { onOvertimePayoutEnabled(true) },
                    label = { Text("An") },
                )
            }
            if (state.settings.overtimePayoutEnabled) {
                OvertimePayoutDatesField(
                    year = state.year,
                    dates = state.settings.overtimePayoutDates,
                    onDates = onOvertimePayoutDates,
                )
            }
            Text(
                "Gemeindliche Feiertage fehlen hier, etwa Mariä Himmelfahrt in Teilen Bayerns. Die trägst du selbst als Gleittag ein.",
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun OvertimePayoutDatesField(
    year: Int,
    dates: List<MonthDay>,
    onDates: (List<MonthDay>) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val formatter = remember { DateTimeFormatter.ofPattern("d. MMMM", Locale.GERMAN) }
    val sorted = dates.distinct().sorted()
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        sorted.forEach { date ->
            FilterChip(
                selected = true,
                onClick = { onDates(sorted.filter { it != date }) },
                label = { Text(date.inYear(year).format(formatter)) },
            )
        }
        FilterChip(
            selected = false,
            onClick = { open = true },
            label = { Text("Termin hinzufügen") },
        )
    }
    if (sorted.isEmpty()) {
        Text(
            "Kein Auszahlungstermin. Füge einen hinzu oder stell die Option aus.",
            style = MaterialTheme.typography.bodySmall,
        )
    } else {
        Text(
            "Tippe einen Termin, um ihn zu entfernen.",
            style = MaterialTheme.typography.bodySmall,
        )
    }
    if (open) {
        val initial = LocalDate.of(year, 5, 1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initial)
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            val added = MonthDay(picked.monthValue, picked.dayOfMonth)
                            onDates((sorted + added).distinct().sorted())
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
private fun CarryoverDeadlineField(
    year: Int,
    month: Int,
    day: Int,
    onSelect: (Int, Int) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val formatter = remember { DateTimeFormatter.ofPattern("d. MMMM", Locale.GERMAN) }
    val safeMonth = month.coerceIn(1, 12)
    val shown = LocalDate.of(
        year,
        safeMonth,
        day.coerceIn(1, YearMonth.of(year, safeMonth).lengthOfMonth()),
    )
    Box {
        OutlinedTextField(
            value = shown.format(formatter),
            onValueChange = {},
            readOnly = true,
            enabled = false,
            label = { Text("Übertrag bis") },
            colors = OutlinedTextFieldDefaults.colors(
                disabledTextColor = MaterialTheme.colorScheme.onSurface,
                disabledBorderColor = MaterialTheme.colorScheme.outline,
                disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable { open = true },
        )
    }
    if (open) {
        val initial = shown.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initial)
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            val date = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            onSelect(date.monthValue, date.dayOfMonth)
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
private fun DayAmountField(label: String, value: Double, onValue: (Double) -> Unit) {
    var text by remember(value) { mutableStateOf(DayMath.formatDays(value)) }
    OutlinedTextField(
        value = text,
        onValueChange = { raw ->
            val cleaned = sanitizeDayAmount(raw)
            text = cleaned
            if (!cleaned.endsWith(",") && !cleaned.endsWith(".")) {
                parseDayAmount(cleaned)?.let(onValue)
            }
        },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(),
    )
}

private fun sanitizeDayAmount(raw: String): String {
    val filtered = raw.filter { it.isDigit() || it == ',' || it == '.' }
    val separator = filtered.indexOfFirst { it == ',' || it == '.' }
    if (separator < 0) return filtered.take(3)
    val whole = filtered.substring(0, separator).filter { it.isDigit() }.take(3)
    val fraction = filtered.substring(separator + 1).filter { it.isDigit() }.take(1)
    val mark = if (filtered[separator] == '.') "." else ","
    val kept = if (fraction == "5") "5" else ""
    return "$whole$mark$kept"
}

private fun parseDayAmount(raw: String): Double? {
    val normalized = raw.trim().replace(',', '.')
    if (normalized.isEmpty() || normalized == ".") return 0.0
    val number = normalized.removeSuffix(".").toDoubleOrNull() ?: return null
    val tenths = kotlin.math.round(number * 10.0).toInt()
    if (tenths % 5 != 0) return null
    return tenths.coerceIn(0, 3660) / 10.0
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
