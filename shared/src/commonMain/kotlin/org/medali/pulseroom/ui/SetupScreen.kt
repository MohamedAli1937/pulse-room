package org.medali.pulseroom.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import engine.currentTimeMillis
import engine.formatDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SetupScreen(recentNames: List<String>, onStart: (String) -> Unit, onBack: () -> Unit) {
    var name by remember { mutableStateOf("") }
    Centered(520.dp) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PulseCard("Name your lesson") {
                OutlinedTextField(
                    name, { name = it.take(60) }, Modifier.fillMaxWidth(), singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    label = { Text("Lesson name") },
                )
                if (recentNames.isNotEmpty()) {
                    Text("Recent", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        recentNames.forEach { n -> Chip(n, name == n) { name = n } }
                    }
                }
                Text(
                    formatDate(currentTimeMillis()),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    enabled = name.isNotBlank(),
                    onClick = { onStart(name.trim()) },
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    shape = MaterialTheme.shapes.small,
                ) { Text("Start room") }
                TextButton(onClick = onBack, shape = MaterialTheme.shapes.small) { Text("Back") }
            }
        }
    }
}
