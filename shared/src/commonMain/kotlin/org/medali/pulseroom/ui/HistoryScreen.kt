package org.medali.pulseroom.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import engine.LessonRecord
import engine.LessonRepository
import engine.LessonSummary
import engine.formatDate
import engine.formatDuration
import engine.formatTime

@Composable
fun HistoryScreen(repo: LessonRepository, onOpen: (LessonRecord) -> Unit, onBack: () -> Unit) {
    var version by remember { mutableStateOf(0) }
    val summaries = remember(version) { repo.summaries() }
    var query by remember { mutableStateOf("") }
    var toDelete by remember { mutableStateOf<LessonSummary?>(null) }
    val shown = summaries.filter { it.name.contains(query, ignoreCase = true) }

    Centered(720.dp) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Past lessons", Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                TextButton(onClick = onBack, shape = MaterialTheme.shapes.small) { Text("Back") }
            }
            if (summaries.isEmpty()) {
                PulseCard {
                    Text(
                        "No lessons yet. A lesson is saved when you end it, or when you close the room after starting a topic.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                OutlinedTextField(
                    query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    label = { Text("Search by name") },
                )
            }
            shown.forEach { s ->
                PulseCard {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(
                            Modifier.weight(1f).clickable { repo.load(s.id)?.let(onOpen) },
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                "${formatDate(s.startedAtMs)} · ${formatTime(s.startedAtMs)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(s.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${s.topics} topics · ${s.students} students · ${formatDuration(s.durationSec)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(
                            onClick = { toDelete = s },
                            shape = MaterialTheme.shapes.small,
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        ) { Text("Delete") }
                    }
                }
            }
        }
    }

    toDelete?.let { s ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Delete this lesson?") },
            text = { Text("${s.name}, ${formatDate(s.startedAtMs)}. This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = { repo.delete(s.id); toDelete = null; version++ }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Cancel") } },
        )
    }
}
