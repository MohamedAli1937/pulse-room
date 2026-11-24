package org.medali.pulseroom.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import engine.LessonController
import engine.LessonSnapshot
import engine.Status
import engine.formatCode
import io.github.alexzhirkevich.qrose.rememberQrCodePainter

@Composable
fun TeacherScreen(server: LessonController, onClose: () -> Unit) {
    val state by server.state.collectAsState()
    var topicInput by remember { mutableStateOf("") }
    var report by remember { mutableStateOf<LessonSnapshot?>(null) }
    var showHelp by remember { mutableStateOf(false) }

    val finished = report
    if (finished != null) {
        ReportScreen(finished, onNewLesson = { server.newLesson(); report = null })
        return
    }

    val real = state.participants - state.simulated
    val hasTopic = state.topicName != null

    Column(
        Modifier.padding(24.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Room code", style = MaterialTheme.typography.titleMedium)
                Text(formatCode(state.code), style = MaterialTheme.typography.displaySmall)
                Text("Students joined: $real" + if (state.simulated > 0) " (+${state.simulated} simulated)" else "")
            }
            val link = remember(state.code, state.port) { server.joinLink() }
            Image(
                painter = rememberQrCodePainter(link),
                contentDescription = "QR code to join this room",
                modifier = Modifier.size(180.dp).background(Color.White).padding(8.dp),
            )
        }
        TextButton(onClick = { showHelp = !showHelp }) {
            Text(if (showHelp) "Hide connection help" else "Connection help")
        }
        if (showHelp) {
            val addresses = remember { server.connectionHelp() }
            Text(
                "Students on the same Wi-Fi find this room automatically with the code. " +
                    "If that fails, they can enter this address under Advanced: " +
                    (addresses.firstOrNull() ?: "not found")
            )
            if (addresses.size > 1) {
                Text("If it does not work, try: " + addresses.drop(1).joinToString(", "))
            }
        }

        if (!hasTopic) Text("Students can join now. Start the first topic when you are ready.")
        else Text("Current topic: ${state.topicName}", style = MaterialTheme.typography.titleMedium)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                topicInput, { topicInput = it },
                label = { Text(if (hasTopic) "Next topic" else "First topic") },
            )
            Button(
                enabled = topicInput.isNotBlank(),
                onClick = { server.startTopic(topicInput.trim()); topicInput = "" },
            ) { Text(if (hasTopic) "Next topic" else "Start topic") }
        }

        if (hasTopic) {
            val total = state.participants.coerceAtLeast(1)
            listOf(
                Status.GOT_IT to "Got it",
                Status.UNSURE to "Unsure",
                Status.LOST to "Lost",
                Status.NEUTRAL to "No response",
            ).forEach { (s, label) ->
                val n = state.counts[s] ?: 0
                Text("$label: $n")
                LinearProgressIndicator(progress = { n.toFloat() / total }, modifier = Modifier.fillMaxWidth())
            }
        }

        Text("Students can change their status every:")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(15, 30, 60).forEach { s ->
                if (state.intervalSec == s) Button(onClick = { server.setInterval(s) }) { Text("${s}s") }
                else OutlinedButton(onClick = { server.setInterval(s) }) { Text("${s}s") }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = hasTopic, onClick = { report = server.endLesson() }) { Text("End lesson") }
            OutlinedButton(onClick = onClose) { Text("Close room") }
        }

        Text("Demo mode (testing)", style = MaterialTheme.typography.titleMedium)
        OutlinedButton(onClick = { server.addBots(20) }) { Text("Demo: add 20 simulated students") }
    }
}
