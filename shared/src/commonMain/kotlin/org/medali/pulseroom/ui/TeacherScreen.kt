package org.medali.pulseroom.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import engine.formatDuration
import io.github.alexzhirkevich.qrose.rememberQrCodePainter

@Composable
private fun ChoiceRow(options: List<Int>, selected: Int, label: (Int) -> String, onSelect: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { o ->
            if (o == selected) Button(onClick = { onSelect(o) }) { Text(label(o)) }
            else OutlinedButton(onClick = { onSelect(o) }) { Text(label(o)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TeacherScreen(server: LessonController, onClose: () -> Unit) {
    val state by server.state.collectAsState()
    var topicInput by remember { mutableStateOf("") }
    var report by remember { mutableStateOf<LessonSnapshot?>(null) }
    var showHelp by remember { mutableStateOf(false) }
    var showParticipants by remember { mutableStateOf(false) }
    var confirmRecent by remember { mutableStateOf(false) }

    val finished = report
    if (finished != null) {
        ReportScreen(finished, onNewLesson = { server.newLesson(); report = null }, onClose = onClose)
        return
    }

    val real = state.participants - state.simulated
    val hasTopic = state.topicName != null

    Column(
        Modifier.padding(24.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Room code", style = MaterialTheme.typography.titleMedium)
                Text(formatCode(state.code), style = MaterialTheme.typography.displaySmall)
                Text("Students joined: $real" + if (state.simulated > 0) " (+${state.simulated} simulated)" else "")
                state.connectionStatus.forEach { Text(it) }
                if (state.roomLocked) Text("Room locked: no new students can join.")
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
            if (addresses.isEmpty()) {
                Text(
                    "This is an online room. Students only need the room code or the QR code " +
                            "and an internet connection."
                )
            } else {
                Text(
                    "Students on the same Wi-Fi find this room with the code or the QR. " +
                            "If that fails, they can enter this address under Advanced: ${addresses.first()}"
                )
                if (addresses.size > 1) {
                    Text("If it does not work, try: " + addresses.drop(1).joinToString(", "))
                }
                if (state.connectionStatus.any { it.startsWith("Online") }) {
                    Text("Students elsewhere join online with just the code.")
                }
            }
        }

        if (state.joinBurst) {
            Text(
                "Many students joined within seconds. If you do not recognize them, " +
                    "lock the room or remove the recent joins.",
                color = Color(0xFFE53935),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { server.setLocked(true) }) { Text("Lock room") }
                OutlinedButton(onClick = { server.dismissAlert() }) { Text("Dismiss") }
            }
        }

        if (!hasTopic) Text("Students can join now. Start the first topic when you are ready.")
        else Text("Current topic: ${state.topicName}", style = MaterialTheme.typography.titleMedium)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                topicInput, { topicInput = it },
                label = { Text(if (hasTopic) "Next topic" else "First topic") },
                modifier = Modifier.weight(1f),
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
        ChoiceRow(listOf(15, 30, 60), state.intervalSec, { "${it}s" }) { server.setInterval(it) }

        Text("Room access", style = MaterialTheme.typography.titleMedium)
        Button(onClick = { server.setLocked(!state.roomLocked) }) {
            Text(if (state.roomLocked) "Unlock room" else "Lock room")
        }
        Text("Maximum students:")
        ChoiceRow(listOf(30, 60, 100, 200), state.maxStudents, { "$it" }) { server.setMaxStudents(it) }

        TextButton(onClick = { showParticipants = !showParticipants }) {
            Text(if (showParticipants) "Hide participants" else "Participants ($real)")
        }
        if (showParticipants) {
            Text(
                "Names are random nicknames. Statuses are never shown here, so students can answer honestly. " +
                    "Remove lets a student rejoin. Block also bars that device and leaves its answers out of the report. You can unblock later."
            )
            state.participantList.forEach { p ->
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        p.nickname + " (joined ${formatDuration(p.joinedSec)}" +
                            (if (p.rejectedRequests > 0) ", ${p.rejectedRequests} rejected" else "") + ")"
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { server.remove(p.id) }) { Text("Remove") }
                        OutlinedButton(onClick = { server.block(p.id) }) { Text("Block") }
                    }
                }
            }
            OutlinedButton(
                onClick = {
                    if (confirmRecent) {
                        server.removeRecentJoins(5)
                        confirmRecent = false
                    } else {
                        confirmRecent = true
                    }
                },
            ) {
                Text(
                    if (confirmRecent) "Tap again: remove and block everyone who joined in the last 5 minutes"
                    else "Remove everyone who joined in the last 5 minutes"
                )
            }
            if (state.blockedList.isNotEmpty()) {
                Text("Blocked (${state.blockedList.size})", style = MaterialTheme.typography.titleSmall)
                state.blockedList.forEach { b ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(b.nickname, Modifier.weight(1f))
                        OutlinedButton(onClick = { server.unblock(b.id) }) { Text("Unblock") }
                    }
                }
                TextButton(onClick = { server.unblockAll() }) { Text("Unblock all") }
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
