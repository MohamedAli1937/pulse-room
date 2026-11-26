package org.medali.pulseroom.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import engine.ConnectResult
import engine.JoinLink
import engine.PulseClient
import engine.QrScanner
import engine.ServerMessage
import engine.Status
import engine.formatCode
import engine.isValidCode
import engine.normalizeCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun StudentScreen(client: PulseClient, scanner: QrScanner?, onBack: () -> Unit) {
    var code by remember { mutableStateOf("") }
    var manualHost by remember { mutableStateOf("") }
    var relayUrl by remember { mutableStateOf("") }
    var showAdvanced by remember { mutableStateOf(false) }
    var joined by remember { mutableStateOf(false) }
    var connecting by remember { mutableStateOf(false) }
    var reconnecting by remember { mutableStateOf(false) }
    var topic by remember { mutableStateOf<String?>(null) }
    var nickname by remember { mutableStateOf("") }
    var info by remember { mutableStateOf("") }
    var current by remember { mutableStateOf<Status?>(null) }
    var pending by remember { mutableStateOf<Status?>(null) }
    var waitMs by remember { mutableStateOf(0L) }
    var waitTotal by remember { mutableStateOf(0L) }
    var waitVersion by remember { mutableStateOf(0) }
    var job by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    val palette = LocalStatusPalette.current

    fun resetSession() {
        joined = false; connecting = false; reconnecting = false
        topic = null; nickname = ""; current = null; pending = null
        waitMs = 0L; waitTotal = 0L
    }

    fun leave(message: String) {
        job?.cancel()
        job = null
        resetSession()
        info = message
    }

    fun startJoin(codeText: String, link: JoinLink? = null) {
        info = ""
        connecting = true
        job = scope.launch {
            var failures = 0
            try {
                while (true) {
                    val result = client.connect(normalizeCode(codeText), manualHost, link, relayUrl)
                    if (result == ConnectResult.SESSION_ENDED) {
                        failures = 0
                    } else {
                        failures += 1
                        if (!joined || failures > 5) {
                            val text = when (result) {
                                ConnectResult.WRONG_CODE -> client.rejectionReason ?: "Wrong room code."
                                else ->
                                    if (joined) "Connection to the lesson was lost."
                                    else "No room found for this code. Check the code and your connection."
                            }
                            resetSession()
                            info = text
                            return@launch
                        }
                    }
                    reconnecting = true
                    delay(if (failures == 0) 1_500 else 2_500)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                resetSession()
                info = "Connection failed: ${e.message}"
            }
        }
    }

    LaunchedEffect(client) {
        client.messages.collect { msg ->
            when (msg) {
                is ServerMessage.Joined -> {
                    joined = true; connecting = false; reconnecting = false
                    topic = msg.topicName; nickname = msg.nickname; info = ""
                }
                is ServerMessage.StatusAccepted -> {
                    current = pending; waitMs = msg.cooldownMs; waitTotal = msg.cooldownMs; waitVersion++; info = ""
                }
                is ServerMessage.Rejected -> {
                    if (!joined || reconnecting) leave(msg.reason)
                    else {
                        info = msg.reason
                        if (msg.retryAfterMs > 0) {
                            waitMs = msg.retryAfterMs
                            waitTotal = maxOf(waitTotal, msg.retryAfterMs)
                            waitVersion++
                        }
                    }
                }
                is ServerMessage.TopicChanged -> { topic = msg.topicName; current = null }
                is ServerMessage.RoomClosed -> leave("The teacher ended the lesson.")
                is ServerMessage.Removed -> leave("The teacher removed you from the lesson.")
            }
        }
    }

    LaunchedEffect(waitVersion) {
        while (waitMs > 0) {
            delay(250)
            waitMs = maxOf(0L, waitMs - 250)
        }
    }

    Centered(560.dp) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!joined) {
                PulseCard("Join a lesson") {
                    OutlinedTextField(
                        code,
                        { code = it.uppercase().filter { c -> c.isLetterOrDigit() || c == '-' }.take(9) },
                        Modifier.fillMaxWidth(),
                        singleLine = true,
                        textStyle = MaterialTheme.typography.titleLarge,
                        label = { Text("Room code") },
                    )
                    if (showAdvanced) {
                        OutlinedTextField(
                            manualHost, { manualHost = it }, Modifier.fillMaxWidth(), singleLine = true,
                            label = { Text("Teacher address (optional)") },
                        )
                        OutlinedTextField(
                            relayUrl, { relayUrl = it }, Modifier.fillMaxWidth(), singleLine = true,
                            label = { Text("Online relay address (optional)") },
                        )
                    }
                    Button(
                        enabled = isValidCode(normalizeCode(code)) && !connecting,
                        onClick = { startJoin(code) },
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                    ) { Text(if (connecting) "Searching..." else "Join") }
                    if (scanner != null) {
                        OutlinedButton(
                            enabled = !connecting,
                            onClick = {
                                scanner.scan { text ->
                                    val link = text?.let { JoinLink.parse(it) }
                                    if (link == null) {
                                        info = "That is not a Pulse Room QR code."
                                    } else {
                                        code = formatCode(link.code)
                                        startJoin(link.code, link)
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) { Text("Scan QR code") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { showAdvanced = !showAdvanced }) { Text("Advanced") }
                        TextButton(onClick = onBack) { Text("Back") }
                    }
                }
            } else {
                Surface(
                    Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "Topic", style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            topic ?: "Waiting for the teacher to start",
                            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        if (nickname.isNotEmpty()) {
                            Text(
                                "You are $nickname", style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
                val locked = waitMs > 0
                val progress = if (waitTotal > 0) 1f - waitMs.toFloat() / waitTotal else 1f
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                Text(
                    if (locked) "Next change in ${(waitMs + 999) / 1000}s" else "How are you following this topic?",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                listOf(Status.GOT_IT to "Got it", Status.UNSURE to "Unsure", Status.LOST to "Lost").forEach { (s, label) ->
                    StatusButton(
                        label = label,
                        color = palette.of(s),
                        selected = current == s,
                        enabled = !locked && topic != null && !reconnecting,
                    ) {
                        pending = s
                        scope.launch { client.setStatus(s) }
                    }
                }
                OutlinedButton(onClick = { leave("") }, Modifier.fillMaxWidth()) { Text("Leave room") }
            }
            if (reconnecting) InfoBanner("Reconnecting...", error = false)
            if (info.isNotEmpty()) InfoBanner(info)
        }
    }
}

@Composable
private fun StatusButton(label: String, color: Color, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    val content = if (color.luminance() > 0.55f) Color(0xFF111827) else Color.White
    Box(
        Modifier.fillMaxWidth().height(84.dp).clip(shape)
            .background(color.copy(alpha = if (enabled || selected) 1f else 0.35f))
            .then(if (selected) Modifier.border(4.dp, MaterialTheme.colorScheme.onSurface, shape) else Modifier)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label + if (selected) "  ✓" else "",
            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = content,
        )
    }
}
