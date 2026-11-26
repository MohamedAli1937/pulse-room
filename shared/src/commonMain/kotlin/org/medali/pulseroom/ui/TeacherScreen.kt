package org.medali.pulseroom.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import engine.LessonController
import engine.TeacherState
import engine.formatCode
import engine.formatDuration
import io.github.alexzhirkevich.qrose.rememberQrCodePainter

@Composable
fun TeacherScreen(server: LessonController, onClose: () -> Unit, onNewLesson: (() -> Unit)?) {
    val state by server.state.collectAsState()

    if (state.ended) {
        val snapshot = remember { server.lastSnapshot() }
        if (snapshot != null) {
            ReportScreen(snapshot, onNewLesson = onNewLesson, onClose = onClose)
            return
        }
    }
    val onEnd = { server.endLesson(); Unit }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth > 860.dp
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.joinBurst) BurstWarning(server)
            if (server.isDemo) DemoGuide(state, server)
            if (wide) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        JoinCard(state, server)
                        MoodCard(state)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        TopicCard(state, server, onEnd, onClose)
                        RoomCard(state, server)
                        ParticipantsCard(state, server)
                        HelpCard(server)
                    }
                }
            } else {
                JoinCard(state, server)
                MoodCard(state)
                TopicCard(state, server, onEnd, onClose)
                RoomCard(state, server)
                ParticipantsCard(state, server)
                HelpCard(server)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JoinCard(state: TeacherState, server: LessonController) {
    PulseCard {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(state.lessonName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Room code", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(formatCode(state.code), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                Text("${state.participants} students")
                state.connectionStatus.forEach {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (state.roomLocked) Pill("Room locked", MaterialTheme.colorScheme.error)
            }
            val link = remember(state.code, state.port) { server.joinLink() }
            Image(
                painter = rememberQrCodePainter(link),
                contentDescription = "QR code to join this room",
                modifier = Modifier.size(160.dp).background(Color.White).padding(8.dp),
            )
        }
    }
}

@Composable
private fun MoodCard(state: TeacherState) {
    PulseCard("Class mood") {
        val topic = state.topicName
        if (topic == null) {
            Text("Waiting for the first topic.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Text(topic, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            MoodBar(state.counts, height = 28.dp)
            StatusLegend(state.counts)
        }
    }
}

@Composable
private fun TopicCard(state: TeacherState, server: LessonController, onEnd: () -> Unit, onClose: () -> Unit) {
    var topicInput by remember { mutableStateOf("") }
    val hasTopic = state.topicName != null
    PulseCard("Topic") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                topicInput, { topicInput = it }, Modifier.weight(1f), singleLine = true,
                label = { Text(if (hasTopic) "Next topic" else "First topic") },
            )
            Button(
                enabled = topicInput.isNotBlank(),
                onClick = { server.startTopic(topicInput.trim()); topicInput = "" },
            ) { Text(if (hasTopic) "Next" else "Start") }
        }
        Text("Students can update every", style = MaterialTheme.typography.labelMedium)
        ChoiceChips(listOf(15, 30, 60), state.intervalSec, { "${it}s" }) { server.setInterval(it) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = hasTopic, onClick = onEnd) { Text("End lesson") }
            OutlinedButton(onClick = onClose) { Text("Close room") }
        }
    }
}

@Composable
private fun RoomCard(state: TeacherState, server: LessonController) {
    CollapsibleCard("Room access") {
        Button(onClick = { server.setLocked(!state.roomLocked) }) {
            Text(if (state.roomLocked) "Unlock room" else "Lock room")
        }
        Text("Maximum students", style = MaterialTheme.typography.labelMedium)
        ChoiceChips(listOf(30, 60, 100, 200), state.maxStudents, { "$it" }) { server.setMaxStudents(it) }
    }
}

@Composable
private fun ParticipantsCard(state: TeacherState, server: LessonController) {
    var confirmRecent by remember { mutableStateOf(false) }
    val real = state.participants
    CollapsibleCard("Participants ($real)") {
        Text(
            "Random nicknames. Statuses are never shown here, so students can answer honestly.",
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        state.participantList.forEach { p ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(p.nickname, fontWeight = FontWeight.SemiBold)
                    Text(
                        "joined ${formatDuration(p.joinedSec)}" +
                            if (p.rejectedRequests > 0) ", ${p.rejectedRequests} rejected" else "",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = { server.remove(p.id) }) { Text("Remove") }
                TextButton(
                    onClick = { server.block(p.id) },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text("Block") }
            }
        }
        OutlinedButton(
            onClick = {
                if (confirmRecent) { server.removeRecentJoins(5); confirmRecent = false } else confirmRecent = true
            },
        ) { Text(if (confirmRecent) "Tap again to confirm" else "Remove everyone who joined in the last 5 minutes") }
        if (state.blockedList.isNotEmpty()) {
            Text("Blocked (${state.blockedList.size})", style = MaterialTheme.typography.titleSmall)
            state.blockedList.forEach { b ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(b.nickname, Modifier.weight(1f))
                    TextButton(onClick = { server.unblock(b.id) }) { Text("Unblock") }
                }
            }
            TextButton(onClick = { server.unblockAll() }) { Text("Unblock all") }
        }
    }
}

@Composable
private fun HelpCard(server: LessonController) {
    CollapsibleCard("Connection help") {
        val addresses = remember { server.connectionHelp() }
        if (addresses.isEmpty()) {
            Text("Online room: students only need the code or the QR code and an internet connection.")
        } else {
            Text(
                "Students on the same Wi-Fi find this room with the code or the QR. " +
                    "If that fails, they can enter this address under Advanced: ${addresses.first()}"
            )
            if (addresses.size > 1) Text("Other addresses to try: " + addresses.drop(1).joinToString(", "))
        }
    }
}

@Composable
private fun BurstWarning(server: LessonController) {
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.errorContainer) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "Many students joined within seconds. If you do not recognize them, lock the room.",
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { server.setLocked(true) }) { Text("Lock room") }
                OutlinedButton(onClick = { server.dismissAlert() }) { Text("Dismiss") }
            }
        }
    }
}

@Composable
private fun DemoGuide(state: TeacherState, server: LessonController) {
    val step = when {
        state.participants == 0 -> 1
        state.topicsStarted == 0 -> 2
        else -> 3
    }
    PulseCard("Demo: how it works") {
        Text(
            "Simulated students are joining. Nothing here is real, and nothing is saved.",
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        listOf(
            "Students join with the code or the QR code",
            "Start a topic and watch the mood bar",
            "End the lesson to see the report",
        ).forEachIndexed { i, text ->
            val current = step == i + 1
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Pill("${i + 1}", if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                Text(text, fontWeight = if (current) FontWeight.Bold else FontWeight.Normal)
            }
        }
        if (state.topicsStarted == 0) {
            Button(onClick = { server.startAutoplay() }) { Text("Play a full lesson automatically") }
        }
    }
}
