package org.medali.pulseroom

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import engine.DEFAULT_RELAY_URL
import org.medali.pulseroom.ui.TeacherScreen

private enum class Mode { HOME, TEACHER, STUDENT }

@Volatile
private var currentSession: LocalSession? = null

fun main() = application {
    var mode by remember { mutableStateOf(Mode.HOME) }
    var online by remember { mutableStateOf(false) }
    Window(
        onCloseRequest = { currentSession?.stop(); exitApplication() },
        title = "Pulse Room",
    ) {
        MaterialTheme {
            when (mode) {
                Mode.HOME -> HomeScreen(
                    onCreate = { withOnline -> online = withOnline; mode = Mode.TEACHER },
                    onJoin = { mode = Mode.STUDENT },
                )
                Mode.TEACHER -> TeacherHost(online, onExit = { mode = Mode.HOME })
                Mode.STUDENT -> App(onBack = { mode = Mode.HOME })
            }
        }
    }
}

@Composable
private fun HomeScreen(onCreate: (Boolean) -> Unit, onJoin: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Pulse Room", style = MaterialTheme.typography.headlineLarge)
        Text("See how your class is following, live.")
        Spacer(Modifier.height(24.dp))
        Button(onClick = { onCreate(false) }) { Text("Create room (classroom)") }
        Spacer(Modifier.height(8.dp))
        Button(onClick = { onCreate(true) }) { Text("Create room + online students") }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onJoin) { Text("Join room") }
    }
}

@Composable
private fun TeacherHost(online: Boolean, onExit: () -> Unit) {
    val result = remember {
        runCatching {
            val relayUrl = if (online) System.getenv("PULSE_RELAY_URL") ?: DEFAULT_RELAY_URL else null
            LocalSession(relayUrl).also { it.start(); currentSession = it }
        }
    }
    val session = result.getOrNull()
    if (session == null) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Could not start the room.", style = MaterialTheme.typography.headlineSmall)
            Text(
                generateSequence(result.exceptionOrNull()) { it.cause }
                    .joinToString("\n") { "${it::class.simpleName}: ${it.message}" }
            )
            Button(onClick = onExit) { Text("Back") }
        }
        return
    }
    DisposableEffect(Unit) {
        onDispose {
            session.stop()
            if (currentSession === session) currentSession = null
        }
    }
    TeacherScreen(session.host, onClose = onExit)
}
