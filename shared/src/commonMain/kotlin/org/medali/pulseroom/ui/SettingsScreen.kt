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
    Centered(860.dp) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Settings", Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                TextButton(onClick = { onChange(UiSettings()) }, shape = MaterialTheme.shapes.small) {
                    Text("Reset")
                }
                Button(onClick = onClose, shape = MaterialTheme.shapes.small) { Text("Done") }
            }
            PulseCard {
                SettingRow("Appearance") {
                    ChoiceChips(
                        ThemeMode.entries, settings.mode,
                        { when (it) { ThemeMode.SYSTEM -> "System"; ThemeMode.LIGHT -> "Light"; ThemeMode.DARK -> "Dark" } },
                    ) { onChange(settings.copy(mode = it)) }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                SettingRow("Accent color", settings.accent.label) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Accent.entries.forEach { a ->
                            Box(
                                Modifier.size(28.dp).clip(CircleShape).background(a.color)
                                    .then(
                                        if (a == settings.accent) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                        else Modifier
                                    )
                                    .clickable { onChange(settings.copy(accent = a)) },
                            )
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                SettingRow("Text size") {
                    ChoiceChips(TextScale.entries, settings.textScale, { it.label }) { onChange(settings.copy(textScale = it)) }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Color-blind friendly status colors",
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Switch(settings.colorBlindSafe, { onChange(settings.copy(colorBlindSafe = it)) })
                }
            }
            PulseCard("Preview") {
                val sample = mapOf(Status.GOT_IT to 12, Status.UNSURE to 5, Status.LOST to 3, Status.NEUTRAL to 4)
                MoodBar(sample, height = 16.dp)
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(Modifier.weight(1f)) { StatusLegend(sample) }
                    Button(onClick = {}, shape = MaterialTheme.shapes.small) { Text("Sample button") }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingRow(title: String, subtitle: String? = null, control: @Composable () -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.padding(end = 16.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        control()
    }
}
