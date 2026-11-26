package org.medali.pulseroom

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import engine.DEFAULT_RELAY_URL
import engine.FileLessonStorage
import engine.LessonRepository
import engine.OnlineSession
import org.medali.pulseroom.ui.PlatformServices
import org.medali.pulseroom.ui.PulseApp
import org.medali.pulseroom.ui.RoomOption
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val services = PlatformServices(
            roomOptions = listOf(
                RoomOption("online", "Create online room", "Students join with the code, from anywhere."),
            ),
            createSession = { OnlineSession(DEFAULT_RELAY_URL).also { it.start() } },
            repository = LessonRepository(FileLessonStorage(File(filesDir, "lessons").path)),
            scanner = AndroidQrScanner(this),
            exporter = AndroidReportExporter(this),
            settingsStore = AndroidSettingsStore(this),
            teachingEffects = { onBack ->
                KeepScreenOn()
                BackHandler { onBack() }
            },
        )
        setContent { PulseApp(services) }
    }
}
