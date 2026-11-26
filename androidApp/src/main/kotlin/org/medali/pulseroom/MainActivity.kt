package org.medali.pulseroom

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import engine.DEFAULT_RELAY_URL
import engine.OnlineSession
import org.medali.pulseroom.ui.PlatformServices
import org.medali.pulseroom.ui.PulseApp
import org.medali.pulseroom.ui.RoomOption

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val services = PlatformServices(
            roomOptions = listOf(
                RoomOption("online", "Create online room", "Students join with the code, from anywhere."),
            ),
            createSession = { OnlineSession(DEFAULT_RELAY_URL).also { it.start() } },
            scanner = AndroidQrScanner(this),
            settingsStore = AndroidSettingsStore(this),
            teachingEffects = { onBack ->
                KeepScreenOn()
                BackHandler { onBack() }
            },
        )
        setContent { PulseApp(services) }
    }
}
