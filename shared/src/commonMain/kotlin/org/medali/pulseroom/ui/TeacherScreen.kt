package org.medali.pulseroom.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import engine.LessonController
import engine.Status
import engine.TeacherState
import engine.formatCode
import engine.formatDuration
import io.github.alexzhirkevich.qrose.rememberQrCodePainter
import kotlinx.coroutines.delay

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

    Centered(1040.dp) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val wide = maxWidth > 760.dp
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (state.joinBurst) BurstWarning(server)
                if (server.isDemo) DemoGuide(state, server)
                JoinCard(state, server)
                TopicAndMoodCard(state, server, wide, onEnd, onClose)
                if (wide) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Box(Modifier.weight(1f)) { RoomCard(state, server) }
                        Box(Modifier.weight(1f)) { ParticipantsCard(state, server) }
                    }
                } else {
                    RoomCard(state, server)
                    ParticipantsCard(state, server)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JoinCard(state: TeacherState, server: LessonController) {
    val addresses = remember { server.connectionHelp() }
    val clipboard = LocalClipboardManager.current
    var showAddress by remember { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1_500)
            copied = false
        }
    }

    PulseCard {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(end = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(state.lessonName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    if (state.roomLocked) Pill("Room locked", MaterialTheme.colorScheme.error)
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(formatCode(state.code), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                    Text("${state.participants} students", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                state.connectionStatus.forEach {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(2.dp))
                if (addresses.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TextButton(
                            onClick = { showAddress = !showAddress },
                            shape = MaterialTheme.shapes.small,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(
                                if (showAddress) "Hide address" else "Connection address",
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                        if (showAddress) {
                            val primaryAddress = addresses.first()
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            ) {
                                Row(
                                    Modifier.padding(start = 10.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        primaryAddress,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    TextButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(primaryAddress))
                                            copied = true
                                        },
                                        shape = MaterialTheme.shapes.small,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    ) { Text(if (copied) "Copied" else "Copy", style = MaterialTheme.typography.labelMedium) }
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        "Online room · join with code or QR",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            val link = remember(state.code, state.port) { server.joinLink() }
            Surface(
                shape = MaterialTheme.shapes.small,
                color = Color.White,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.8f)),
            ) {
                Image(
                    painter = rememberQrCodePainter(link),
                    contentDescription = "QR code to join this room",
                    modifier = Modifier.size(124.dp).padding(8.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TopicAndMoodCard(
    state: TeacherState,
    server: LessonController,
    wide: Boolean,
    onEnd: () -> Unit,
    onClose: () -> Unit,
) {
    var topicInput by remember { mutableStateOf("") }
    val hasTopic = state.topicName != null
    val currentCounts by rememberUpdatedState(state.counts)
    val currentParticipants by rememberUpdatedState(state.participants)
    val timeline = remember(state.topicName) { mutableStateListOf<Map<Status, Int>>() }

    LaunchedEffect(state.topicName) {
        if (state.topicName == null) return@LaunchedEffect
        while (true) {
            val snapshot = if (currentCounts.values.sum() > 0) {
                currentCounts.toMap()
            } else {
                mapOf(Status.NEUTRAL to currentParticipants.coerceAtLeast(1))
            }
            timeline.add(snapshot)
            if (timeline.size > 60) timeline.removeAt(0)
            delay(2_000)
        }
    }

    PulseCard("Lesson & live timeline") {
        val actionRow: @Composable () -> Unit = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(
                    enabled = topicInput.isNotBlank(),
                    onClick = { server.startTopic(topicInput.trim()); topicInput = "" },
                    shape = MaterialTheme.shapes.small,
                ) { Text(if (hasTopic) "Next" else "Start") }
                Button(enabled = hasTopic, onClick = onEnd, shape = MaterialTheme.shapes.small) { Text("End lesson") }
                OutlinedButton(onClick = onClose, shape = MaterialTheme.shapes.small) { Text("Close room") }
            }
        }

        if (wide) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    topicInput, { topicInput = it }, Modifier.weight(1f), singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    label = { Text(if (hasTopic) "Next topic" else "First topic") },
                )
                actionRow()
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    topicInput, { topicInput = it }, Modifier.fillMaxWidth(), singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    label = { Text(if (hasTopic) "Next topic" else "First topic") },
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    actionRow()
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))

        val topic = state.topicName
        if (topic == null) {
            Text(
                "Waiting for the first topic. Responses start as grey (no response) and develop over time.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(topic, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "Live · ${formatDuration(timeline.size * 2)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            LiveMoodTimeline(timeline)
            StatusLegend(state.counts)
        }
    }
}

@Composable
private fun LiveMoodTimeline(timeline: List<Map<Status, Int>>) {
    val palette = LocalStatusPalette.current
    val track = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    val grid = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f)
    val shape = MaterialTheme.shapes.small

    Canvas(
        Modifier.fillMaxWidth().height(88.dp).clip(shape)
            .background(track)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f), shape),
    ) {
        val slots = maxOf(30, timeline.size)
        val w = size.width / slots
        timeline.forEachIndexed { i, counts ->
            val total = counts.values.sum()
            if (total <= 0) {
                drawRect(palette.none, Offset(i * w, 0f), Size(w + 1f, size.height))
            } else {
                var y = size.height
                listOf(Status.GOT_IT, Status.UNSURE, Status.LOST, Status.NEUTRAL).forEach { s ->
                    val h = size.height * (counts[s] ?: 0) / total
                    y -= h
                    if (h > 0f) drawRect(palette.of(s), Offset(i * w, y), Size(w + 1f, h))
                }
            }
        }
        drawLine(
            grid, Offset(0f, size.height * 0.5f), Offset(size.width, size.height * 0.5f), 1.5f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoomCard(state: TeacherState, server: LessonController) {
    CollapsibleCard("Parameters", initiallyOpen = true) {
        ParamRow("Update every") {
            ChoiceChips(listOf(15, 30, 60), state.intervalSec, { "${it}s" }) { server.setInterval(it) }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
        ParamRow("Max students") {
            ChoiceChips(listOf(30, 60, 100, 200), state.maxStudents, { "$it" }) { server.setMaxStudents(it) }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
        ParamRow("Room access") {
            OutlinedButton(onClick = { server.setLocked(!state.roomLocked) }, shape = MaterialTheme.shapes.small) {
                Text(if (state.roomLocked) "Unlock room" else "Lock room")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ParamRow(label: String, control: @Composable () -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        control()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ParticipantsCard(state: TeacherState, server: LessonController) {
    var confirmRecent by remember { mutableStateOf(false) }
    val real = state.participants
    CollapsibleCard("Participants ($real)", initiallyOpen = true) {
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Random nicknames. Statuses stay private.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(
                shape = MaterialTheme.shapes.small,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.height(32.dp),
                onClick = {
                    if (confirmRecent) { server.removeRecentJoins(5); confirmRecent = false } else confirmRecent = true
                },
            ) {
                Text(
                    if (confirmRecent) "Tap again to confirm" else "Remove recent (5m)",
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
        if (state.participantList.isNotEmpty()) {
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                state.participantList.forEach { p ->
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                    ) {
                        Column(
                            Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(p.nickname, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            Text(
                                formatDuration(p.joinedSec) +
                                    if (p.rejectedRequests > 0) " · ${p.rejectedRequests} rej" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                TextButton(
                                    onClick = { server.remove(p.id) },
                                    shape = MaterialTheme.shapes.small,
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                    modifier = Modifier.height(28.dp),
                                ) { Text("Remove", style = MaterialTheme.typography.labelSmall) }
                                TextButton(
                                    onClick = { server.block(p.id) },
                                    shape = MaterialTheme.shapes.small,
                                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                    modifier = Modifier.height(28.dp),
                                ) { Text("Block", style = MaterialTheme.typography.labelSmall) }
                            }
                        }
                    }
                }
            }
        }
        if (state.blockedList.isNotEmpty()) {
            Text("Blocked (${state.blockedList.size})", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.blockedList.forEach { b ->
                    Chip(b.nickname, selected = false) { server.unblock(b.id) }
                }
            }
            TextButton(onClick = { server.unblockAll() }, shape = MaterialTheme.shapes.small) { Text("Unblock all") }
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
                Button(onClick = { server.setLocked(true) }, shape = MaterialTheme.shapes.small) { Text("Lock room") }
                OutlinedButton(onClick = { server.dismissAlert() }, shape = MaterialTheme.shapes.small) { Text("Dismiss") }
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
            "Start a topic and watch the mood timeline",
            "End the lesson to see the report",
        ).forEachIndexed { i, text ->
            val current = step == i + 1
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Pill("${i + 1}", if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                Text(text, fontWeight = if (current) FontWeight.Bold else FontWeight.Normal)
            }
        }
        if (state.topicsStarted == 0) {
            Button(onClick = { server.startAutoplay() }, shape = MaterialTheme.shapes.small) {
                Text("Play a full lesson automatically")
            }
        }
    }
}
