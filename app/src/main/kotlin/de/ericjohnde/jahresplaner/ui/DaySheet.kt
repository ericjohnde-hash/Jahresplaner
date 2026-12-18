package de.ericjohnde.jahresplaner.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import de.ericjohnde.jahresplaner.core.DayEntryType
import de.ericjohnde.jahresplaner.core.DayMath
import de.ericjohnde.jahresplaner.core.GermanState
import de.ericjohnde.jahresplaner.core.MojouDay
import de.ericjohnde.jahresplaner.core.MojouHours
import de.ericjohnde.jahresplaner.core.MojouMapper
import de.ericjohnde.jahresplaner.core.ResolvedDay
import de.ericjohnde.jahresplaner.core.WorkPlace
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dayTitle = DateTimeFormatter.ofPattern("EEEE, d. MMMM yyyy", Locale.GERMAN)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DaySheet(
    day: ResolvedDay,
    imported: MojouDay? = null,
    state: GermanState,
    onSave: (DayEntryType, WorkPlace?, Int?, Boolean) -> Unit,
    onClear: () -> Unit,
    onExcludeHomeOffice: () -> Unit,
    onAllowHomeOffice: () -> Unit,
    onSchoolClosed: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val tracksPlace = day.entry == DayEntryType.HOMEOFFICE || day.entry == DayEntryType.DIENSTREISE
    var minutesText by remember(day.date, day.minutes) {
        mutableStateOf(day.minutes?.toString().orEmpty())
    }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = day.date.format(dayTitle).replaceFirstChar { it.titlecase(Locale.GERMAN) },
                style = MaterialTheme.typography.titleLarge,
            )
            DayMath.explanations(day, state).forEach { line ->
                Text(text = line, style = MaterialTheme.typography.bodyMedium)
            }
            if (imported != null) {
                Text("Interflex", style = MaterialTheme.typography.titleSmall)
                imported.absenceReason?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                MojouMapper.punchLabel(imported)?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                Text(
                    buildString {
                        append("Soll ${MojouHours.format(imported.targetMinutes)}")
                        append(" · Ist ${MojouHours.format(imported.actualMinutes)}")
                        append(" · Pause ${MojouHours.format(imported.pauseMinutes)}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    "Tagessaldo ${MojouHours.format(imported.dayBalanceMinutes)} · Saldo ${MojouHours.format(imported.balanceMinutes)}",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DayEntryType.entries.filter { it != DayEntryType.AUSGLEICH }.forEach { type ->
                    FilterChip(
                        selected = day.entry == type ||
                            (type == DayEntryType.URLAUB && day.entry == DayEntryType.AUSGLEICH),
                        onClick = {
                            if (day.entry == type) {
                                if (type == DayEntryType.HOMEOFFICE && day.homeOfficeRule) {
                                    onExcludeHomeOffice()
                                } else {
                                    onClear()
                                }
                            } else {
                                val place = if (type == DayEntryType.HOMEOFFICE || type == DayEntryType.DIENSTREISE) {
                                    day.place ?: WorkPlace.GERMANY
                                } else {
                                    null
                                }
                                val minutes = if (place != null) day.minutes else null
                                onSave(type, place, minutes, false)
                            }
                        },
                        label = { Text(type.label) },
                    )
                }
            }
            if (day.entry == DayEntryType.URLAUB || day.entry == DayEntryType.AUSGLEICH) {
                Text("Umfang", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = !day.halfDay,
                        onClick = { onSave(DayEntryType.URLAUB, null, null, false) },
                        label = { Text("Ganzer Tag") },
                    )
                    FilterChip(
                        selected = day.halfDay,
                        onClick = { onSave(DayEntryType.URLAUB, null, null, true) },
                        label = { Text("Halber Tag") },
                    )
                }
            }
            if (tracksPlace) {
                Text("Ort", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WorkPlace.entries.forEach { place ->
                        FilterChip(
                            selected = (day.place ?: WorkPlace.GERMANY) == place,
                            onClick = { onSave(day.entry!!, place, day.minutes, day.halfDay) },
                            label = { Text(place.label) },
                        )
                    }
                }
                OutlinedTextField(
                    value = minutesText,
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }.take(4)
                        minutesText = digits
                        val minutes = digits.toIntOrNull()
                        onSave(day.entry!!, day.place ?: WorkPlace.GERMANY, minutes, day.halfDay)
                    },
                    label = { Text("Minuten außerhalb Luxemburgs") },
                    supportingText = { Text("Leer heißt ganzer Tag. Unter 30 Minuten zählt der Tag nicht.") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Schulschließtag", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Zusätzlich zu den hinterlegten Ferien, zum Beispiel ein beweglicher Ferientag.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Switch(checked = day.customSchoolClosure, onCheckedChange = onSchoolClosed)
            }
            if (day.homeOfficeExcluded) {
                TextButton(onClick = onAllowHomeOffice) {
                    Text("Homeoffice-Vorbelegung wiederherstellen")
                }
            }
            if (day.entry != null) {
                val dismissPreset = day.entry == DayEntryType.HOMEOFFICE && day.homeOfficeRule
                TextButton(onClick = { if (dismissPreset) onExcludeHomeOffice() else onClear() }) {
                    Text(if (day.presetHomeOffice) "Vorbelegung aufheben" else "Eintrag löschen")
                }
            }
        }
    }
}
