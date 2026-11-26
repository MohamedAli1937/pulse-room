package org.medali.pulseroom.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import engine.Status

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(settings: UiSettings, onChange: (UiSettings) -> Unit, onClose: () -> Unit) {
    Centered(600.dp) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Settings", Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                Button(onClick = onClose) { Text("Done") }
            }
            PulseCard("Appearance") {
                ChoiceChips(
                    ThemeMode.entries, settings.mode,
                    { when (it) { ThemeMode.SYSTEM -> "System"; ThemeMode.LIGHT -> "Light"; ThemeMode.DARK -> "Dark" } },
                ) { onChange(settings.copy(mode = it)) }
            }
            PulseCard("Accent color") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Accent.entries.forEach { a ->
                        Box(
                            Modifier.size(40.dp).clip(CircleShape).background(a.color)
                                .then(
                                    if (a == settings.accent) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    else Modifier
                                )
                                .clickable { onChange(settings.copy(accent = a)) },
                        )
                    }
                }
                Text(settings.accent.label, style = MaterialTheme.typography.labelMedium)
            }
            PulseCard("Text size") {
                ChoiceChips(TextScale.entries, settings.textScale, { it.label }) { onChange(settings.copy(textScale = it)) }
            }
            PulseCard("Accessibility") {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Color-blind friendly status colors", Modifier.weight(1f))
                    Switch(settings.colorBlindSafe, { onChange(settings.copy(colorBlindSafe = it)) })
                }
            }
            PulseCard("Preview") {
                val sample = mapOf(Status.GOT_IT to 12, Status.UNSURE to 5, Status.LOST to 3, Status.NEUTRAL to 4)
                MoodBar(sample, height = 24.dp)
                StatusLegend(sample)
                Button(onClick = {}) { Text("Sample button") }
            }
            OutlinedButton(onClick = { onChange(UiSettings()) }) { Text("Reset to defaults") }
        }
    }
}
