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
import engine.DemoSession
import engine.LessonRecord
import engine.LessonRepository
import engine.PulseClient
import engine.QrScanner
import engine.ReportExporter
import engine.TeacherSession
import engine.randomId
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.websocket.WebSockets

data class RoomOption(val id: String, val label: String, val hint: String)

class PlatformServices(
    val roomOptions: List<RoomOption>,
    val createSession: (RoomOption) -> TeacherSession,
    val repository: LessonRepository,
    val scanner: QrScanner? = null,
    val exporter: ReportExporter? = null,
    val settingsStore: SettingsStore = MemorySettingsStore(),
    val teachingEffects: @Composable (onBack: () -> Unit) -> Unit = {},
)

val LocalReportExporter = staticCompositionLocalOf<ReportExporter?> { null }

private sealed interface Screen {
    data object Home : Screen
    data class Setup(val option: RoomOption) : Screen
    data class Teacher(val option: RoomOption, val name: String) : Screen
    data object Demo : Screen
    data object History : Screen
    data class Past(val record: LessonRecord) : Screen
    data object Student : Screen
}

@Composable
fun PulseApp(services: PlatformServices) {
    var settings by remember { mutableStateOf(loadSettings(services.settingsStore)) }
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }
    var settingsOpen by remember { mutableStateOf(false) }

    PulseTheme(settings) {
        CompositionLocalProvider(LocalReportExporter provides services.exporter) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Column(Modifier.fillMaxSize().safeContentPadding()) {
                    AppBar(onSettings = { settingsOpen = true })
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        when (val s = screen) {
                            Screen.Home -> HomeScreen(
                                options = services.roomOptions,
                                onCreate = { screen = Screen.Setup(it) },
                                onJoin = { screen = Screen.Student },
                                onHistory = { screen = Screen.History },
                                onDemo = { screen = Screen.Demo },
                            )
                            is Screen.Setup -> SetupScreen(
                                recentNames = remember { services.repository.recentNames() },
                                onStart = { name -> screen = Screen.Teacher(s.option, name) },
                                onBack = { screen = Screen.Home },
                            )
                            is Screen.Teacher -> TeacherHost(
                                repository = services.repository,
                                services = services,
                                lessonName = s.name,
                                create = { services.createSession(s.option) },
                                onExit = { screen = Screen.Home },
                                onNewLesson = { screen = Screen.Setup(s.option) },
                            )
                            Screen.Demo -> TeacherHost(
                                repository = services.repository,
                                services = services,
                                lessonName = "Demo lesson",
                                create = { DemoSession() },
                                onExit = { screen = Screen.Home },
                                onNewLesson = null,
                            )
                            Screen.History -> HistoryScreen(
                                services.repository,
                                onOpen = { screen = Screen.Past(it) },
                                onBack = { screen = Screen.Home },
                            )
                            is Screen.Past -> ReportScreen(
                                s.record.snapshot, onNewLesson = null,
                                onClose = { screen = Screen.History }, closeLabel = "Back",
                            )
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
}

@Composable
private fun AppBar(onSettings: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PulseLogo(24.dp)
            Spacer(Modifier.width(10.dp))
            Text(
                "Pulse Room", Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
            )
            Box(
                Modifier.size(38.dp).clip(MaterialTheme.shapes.small).clickable(onClick = onSettings)
                    .semantics { contentDescription = "Settings" },
                contentAlignment = Alignment.Center,
            ) { GearIcon(MaterialTheme.colorScheme.onSurfaceVariant, iconSize = 20.dp) }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
    }
}

@Composable
private fun HomeScreen(
    options: List<RoomOption>,
    onCreate: (RoomOption) -> Unit,
    onJoin: () -> Unit,
    onHistory: () -> Unit,
    onDemo: () -> Unit,
) {
    Centered(440.dp) {
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PulseLogo(56.dp)
            Spacer(Modifier.height(14.dp))
            Text("Pulse Room", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                "See how your class is following, live.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(28.dp))
            options.forEach { o ->
                Button(
                    onClick = { onCreate(o) },
                    Modifier.fillMaxWidth().height(46.dp),
                    shape = MaterialTheme.shapes.small,
                ) { Text(o.label) }
                Text(
                    o.hint, Modifier.padding(top = 4.dp, bottom = 12.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedButton(
                onClick = onJoin,
                Modifier.fillMaxWidth().height(46.dp),
                shape = MaterialTheme.shapes.small,
            ) { Text("Join a room") }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TextButton(onClick = onHistory, shape = MaterialTheme.shapes.small) { Text("Past lessons") }
                TextButton(onClick = onDemo, shape = MaterialTheme.shapes.small) { Text("Try the demo") }
            }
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
private fun TeacherHost(
    repository: LessonRepository,
    services: PlatformServices,
    lessonName: String,
    create: () -> TeacherSession,
    onExit: () -> Unit,
    onNewLesson: (() -> Unit)?,
) {
    val result = remember { runCatching { create().also { it.host.setLessonName(lessonName) } } }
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

    val state by session.host.state.collectAsState()
    var saved by remember { mutableStateOf(false) }
    var confirmExit by remember { mutableStateOf(false) }

    fun persist() {
        if (saved || session.host.isDemo) return
        val snap = session.host.lastSnapshot() ?: return
        repository.save(LessonRecord(randomId(), snap))
        saved = true
    }
    LaunchedEffect(state.ended) { if (state.ended) persist() }

    services.teachingEffects { confirmExit = true }
    TeacherScreen(session.host, onClose = { confirmExit = true }, onNewLesson = onNewLesson)
    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text(if (state.ended) "Back to home?" else "Close the room?") },
            text = {
                Text(
                    if (state.ended) "The lesson is saved in Past lessons."
                    else "Students will be disconnected. A lesson with topics is saved automatically."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (!state.ended && state.topicsStarted > 0 && !session.host.isDemo) session.host.endLesson()
                    persist()
                    onExit()
                }) { Text(if (state.ended) "Home" else "Close room") }
            },
            dismissButton = { TextButton(onClick = { confirmExit = false }) { Text("Keep teaching") } },
        )
    }
}
