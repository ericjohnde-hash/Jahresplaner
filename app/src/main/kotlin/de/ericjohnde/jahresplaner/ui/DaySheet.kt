package de.ericjohnde.jahresplaner.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.ericjohnde.jahresplaner.core.DayEntryType
import de.ericjohnde.jahresplaner.core.DayMath
import de.ericjohnde.jahresplaner.core.GermanState
import de.ericjohnde.jahresplaner.core.ResolvedDay
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dayTitle = DateTimeFormatter.ofPattern("EEEE, d. MMMM yyyy", Locale.GERMAN)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DaySheet(
    day: ResolvedDay,
    state: GermanState,
    onSelect: (DayEntryType) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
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
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DayEntryType.entries.forEach { type ->
                    FilterChip(
                        selected = day.entry == type,
                        onClick = {
                            if (day.entry == type) onClear() else onSelect(type)
                        },
                        label = { Text(type.label) },
                    )
                }
            }
            if (day.entry != null) {
                TextButton(onClick = onClear) {
                    Text("Eintrag löschen")
                }
            }
        }
    }
}
