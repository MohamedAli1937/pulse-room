package org.medali.pulseroom.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import engine.PulseClient
import engine.QrScanner
import engine.TeacherSession
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.websocket.WebSockets

data class RoomOption(val id: String, val label: String, val hint: String)

class PlatformServices(
    val roomOptions: List<RoomOption>,
    val createSession: (RoomOption) -> TeacherSession,
    val scanner: QrScanner? = null,
    val settingsStore: SettingsStore = MemorySettingsStore(),
    val teachingEffects: @Composable (onBack: () -> Unit) -> Unit = {},
)

private sealed interface Screen {
    data object Home : Screen
    data class Teacher(val option: RoomOption) : Screen
    data object Student : Screen
}

@Composable
fun PulseApp(services: PlatformServices) {
    var settings by remember { mutableStateOf(loadSettings(services.settingsStore)) }
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }
    var settingsOpen by remember { mutableStateOf(false) }

    PulseTheme(settings) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().safeContentPadding()) {
                AppBar(onSettings = { settingsOpen = true })
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when (val s = screen) {
                        Screen.Home -> HomeScreen(
                            options = services.roomOptions,
                            onCreate = { screen = Screen.Teacher(it) },
                            onJoin = { screen = Screen.Student },
                        )
                        is Screen.Teacher -> TeacherHost(services, s.option, onExit = { screen = Screen.Home })
                        Screen.Student -> StudentRoute(services.scanner, onBack = { screen = Screen.Home })
                    }
                    if (settingsOpen) {
                        Surface(
                            Modifier.fillMaxSize().pointerInput(Unit) {},
                            color = MaterialTheme.colorScheme.background,
                        ) {
                            SettingsScreen(
                                settings,
                                onChange = { settings = it; saveSettings(services.settingsStore, it) },
                                onClose = { settingsOpen = false },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppBar(onSettings: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PulseLogo(28.dp)
        Spacer(Modifier.width(10.dp))
        Text(
            "Pulse Room", Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
        )
        Box(
            Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onSettings)
                .semantics { contentDescription = "Settings" },
            contentAlignment = Alignment.Center,
        ) { GearIcon(MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun HomeScreen(options: List<RoomOption>, onCreate: (RoomOption) -> Unit, onJoin: () -> Unit) {
    Centered(480.dp) {
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PulseLogo(72.dp)
            Spacer(Modifier.height(12.dp))
            Text("Pulse Room", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            Text(
                "See how your class is following, live.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(28.dp))
            options.forEach { o ->
                Button(onClick = { onCreate(o) }, Modifier.fillMaxWidth().height(52.dp)) { Text(o.label) }
                Text(
                    o.hint, Modifier.padding(top = 4.dp, bottom = 12.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedButton(onClick = onJoin, Modifier.fillMaxWidth().height(52.dp)) { Text("Join a room") }
        }
    }
}

@Composable
private fun StudentRoute(scanner: QrScanner?, onBack: () -> Unit) {
    val client = remember {
        PulseClient(HttpClient {
            install(WebSockets)
            install(HttpTimeout) { connectTimeoutMillis = 2_000 }
        })
    }
    StudentScreen(client, scanner, onBack)
}

@Composable
private fun TeacherHost(services: PlatformServices, option: RoomOption, onExit: () -> Unit) {
    val result = remember { runCatching { services.createSession(option) } }
    val session = result.getOrNull()
    if (session == null) {
        Centered(600.dp) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PulseCard("Could not start the room") {
                    Text(
                        generateSequence(result.exceptionOrNull()) { it.cause }
                            .joinToString("\n") { "${it::class.simpleName}: ${it.message}" }
                    )
                    Button(onClick = onExit) { Text("Back") }
                }
            }
        }
        return
    }
    DisposableEffect(session) { onDispose { session.stop() } }
    var confirmExit by remember { mutableStateOf(false) }
    services.teachingEffects { confirmExit = true }
    TeacherScreen(session.host, onClose = { confirmExit = true })
    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text("Close the room?") },
            text = { Text("Students will be disconnected.") },
            confirmButton = { TextButton(onClick = onExit) { Text("Close room") } },
            dismissButton = { TextButton(onClick = { confirmExit = false }) { Text("Keep teaching") } },
        )
    }
}
