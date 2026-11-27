package org.medali.pulseroom

import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.res.loadImageBitmap
import androidx.compose.ui.res.useResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import engine.DEFAULT_RELAY_URL
import engine.FileLessonStorage
import engine.LessonRepository
import org.medali.pulseroom.ui.PlatformServices
import org.medali.pulseroom.ui.PulseApp
import org.medali.pulseroom.ui.RoomOption
import java.io.File

@Volatile
private var currentSession: LocalSession? = null

fun main() = application {
    val services = remember {
        PlatformServices(
            roomOptions = listOf(
                RoomOption("local", "Create classroom room", "Students join on the same Wi-Fi."),
                RoomOption("hybrid", "Create room + online students", "Students can also join from anywhere."),
            ),
            createSession = { option ->
                val relayUrl = if (option.id == "hybrid") System.getenv("PULSE_RELAY_URL") ?: DEFAULT_RELAY_URL else null
                LocalSession(relayUrl).also { it.start(); currentSession = it }
            },
            repository = LessonRepository(
                FileLessonStorage(File(System.getProperty("user.home"), ".pulse-room/lessons").path)
            ),
            exporter = DesktopReportExporter(),
            settingsStore = PrefsSettingsStore(),
        )
    }
    val icon = remember { BitmapPainter(useResource("icon.png", ::loadImageBitmap)) }
    Window(
        onCloseRequest = { currentSession?.stop(); exitApplication() },
        title = "Pulse Room",
        state = rememberWindowState(width = 1100.dp, height = 800.dp),
        icon = icon,
    ) {
        PulseApp(services)
    }
}
