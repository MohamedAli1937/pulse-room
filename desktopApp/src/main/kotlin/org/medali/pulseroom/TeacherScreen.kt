package org.medali.pulseroom

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import engine.Status

@Composable
fun TeacherScreen(server: RoomServer, roomCode: String) {
    val state by server.state.collectAsState()
    var topicInput by remember { mutableStateOf("") }
    var report by remember { mutableStateOf<LessonSnapshot?>(null) }

    val finished = report
    if (finished != null) {
        ReportScreen(finished, onBack = { report = null })
        return
    }

    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Room code: $roomCode", style = MaterialTheme.typography.headlineMedium)
        Text("Students joined: ${state.participants}")
        Text("Current topic: ${state.topicName ?: "none"}")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(topicInput, { topicInput = it }, label = { Text("Topic name") })
            Button(
                enabled = topicInput.isNotBlank(),
                onClick = { server.startTopic(topicInput.trim()); topicInput = "" },
            ) { Text("Start topic") }
        }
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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { server.addBots(20) }) { Text("Add 20 simulated students") }
            Button(onClick = { report = server.endLesson() }) { Text("End lesson") }
        }
    }
}