package org.medali.pulseroom.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import engine.LessonStats
import engine.LocalCoach
import engine.QuickQuestion

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickAnswersCard(stats: LessonStats) {
    var answer by remember { mutableStateOf<String?>(null) }
    PulseCard("Quick answers") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            QuickQuestion.entries.forEach { q -> Chip(q.label, selected = false) { answer = LocalCoach.quickAnswer(q, stats) } }
        }
        answer?.let {
            Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.secondaryContainer) {
                Text(it, Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onSecondaryContainer)
            }
        }
    }
}
