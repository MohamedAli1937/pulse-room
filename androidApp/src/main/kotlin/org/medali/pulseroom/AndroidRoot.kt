package org.medali.pulseroom

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeContentPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import engine.DEFAULT_RELAY_URL
import engine.OnlineSession
import engine.QrScanner
import org.medali.pulseroom.ui.TeacherScreen

private enum class Mode { HOME, TEACHER, STUDENT }

@Composable
fun AndroidRoot(scanner: QrScanner) {
    var mode by remember { mutableStateOf(Mode.HOME) }
    MaterialTheme {
        when (mode) {
            Mode.HOME -> AndroidHome(
                onCreate = { mode = Mode.TEACHER },
                onJoin = { mode = Mode.STUDENT },
            )
            Mode.TEACHER -> AndroidTeacher(onExit = { mode = Mode.HOME })
            Mode.STUDENT -> App(onBack = { mode = Mode.HOME }, scanner = scanner)
        }
    }
}

@Composable
private fun AndroidHome(onCreate: () -> Unit, onJoin: () -> Unit) {
    Column(
        Modifier.fillMaxSize().safeContentPadding().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Pulse Room", style = MaterialTheme.typography.headlineLarge)
        Text("See how your class is following, live.")
        Spacer(Modifier.height(24.dp))
        Button(onClick = onCreate) { Text("Create online room") }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onJoin) { Text("Join room") }
        Spacer(Modifier.height(24.dp))
        Text(
            "Online rooms need an internet connection. Keep the app open while teaching.",
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}

@Composable
private fun AndroidTeacher(onExit: () -> Unit) {
    val session = remember { OnlineSession(DEFAULT_RELAY_URL).also { it.start() } }
    DisposableEffect(Unit) { onDispose { session.stop() } }
    var confirmExit by remember { mutableStateOf(false) }

    KeepScreenOn()
    BackHandler { confirmExit = true }

    Box(Modifier.fillMaxSize().safeContentPadding()) {
        TeacherScreen(session.host, onClose = { confirmExit = true })
    }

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
