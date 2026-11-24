package engine

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ParticipantScreen(client: PulseClient, onBack: (() -> Unit)? = null, scanner: QrScanner? = null) {
    var code by remember { mutableStateOf("") }
    var manualHost by remember { mutableStateOf("") }
    var relayUrl by remember { mutableStateOf("") }
    var showAdvanced by remember { mutableStateOf(false) }
    var nickname by remember { mutableStateOf("") }
    var joined by remember { mutableStateOf(false) }
    var connecting by remember { mutableStateOf(false) }
    var topic by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf("") }
    var current by remember { mutableStateOf<Status?>(null) }
    var pending by remember { mutableStateOf<Status?>(null) }
    var waitMs by remember { mutableStateOf(0L) }
    var waitVersion by remember { mutableStateOf(0) }
    var job by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()

    fun resetSession() {
        joined = false; connecting = false; topic = null
        current = null; pending = null; waitMs = 0L
        nickname = ""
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
            try {
                val result = client.connect(normalizeCode(codeText), manualHost, link, relayUrl)
                resetSession()
                info = when (result) {
                    ConnectResult.SESSION_ENDED -> "Connection to the lesson was lost."
                    ConnectResult.WRONG_CODE -> client.rejectionReason ?: "Wrong room code."
                    ConnectResult.NOT_FOUND -> "No room found for this code. Check the code and your connection."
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
                    joined = true; connecting = false; topic = msg.topicName; nickname = msg.nickname; info = ""
                }
                is ServerMessage.Removed -> leave("The teacher removed you from the lesson.")
                is ServerMessage.StatusAccepted -> {
                    current = pending; waitMs = msg.cooldownMs; waitVersion++; info = ""
                }
                is ServerMessage.Rejected -> {
                    if (!joined) leave(msg.reason)
                    else {
                        info = msg.reason
                        if (msg.retryAfterMs > 0) { waitMs = msg.retryAfterMs; waitVersion++ }
                    }
                }
                is ServerMessage.TopicChanged -> { topic = msg.topicName; current = null }
                is ServerMessage.RoomClosed -> leave("The teacher ended the lesson.")
            }
        }
    }

    LaunchedEffect(waitVersion) {
        while (waitMs > 0) {
            delay(250)
            waitMs = maxOf(0L, waitMs - 250)
        }
    }

    Column(
        modifier = Modifier.padding(24.dp).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!joined) {
            Text("Join a lesson", style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(
                code,
                { code = it.uppercase().filter { c -> c.isLetterOrDigit() || c == '-' }.take(9) },
                label = { Text("Room code") }, singleLine = true,
            )
            if (showAdvanced) {
                OutlinedTextField(
                    manualHost, { manualHost = it },
                    label = { Text("Teacher address (optional)") }, singleLine = true,
                )
                OutlinedTextField(
                    relayUrl, { relayUrl = it },
                    label = { Text("Online relay address (optional)") }, singleLine = true,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    enabled = isValidCode(normalizeCode(code)) && !connecting,
                    onClick = { startJoin(code) },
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
                    ) { Text("Scan QR") }
                }
                TextButton(onClick = { showAdvanced = !showAdvanced }) { Text("Advanced") }
                if (onBack != null) TextButton(onClick = onBack) { Text("Back") }
            }
        } else {
            if (nickname.isNotEmpty()) Text("You are: $nickname")
            Text("Topic: ${topic ?: "waiting for the teacher to start"}")
            Text("Your status: ${current?.name ?: "NEUTRAL"}")
            val locked = waitMs > 0
            if (locked) Text("Next change in ${(waitMs + 999) / 1000}s")
            listOf(Status.GOT_IT to "Got it", Status.UNSURE to "Unsure", Status.LOST to "Lost")
                .forEach { (s, label) ->
                    Button(
                        enabled = !locked && topic != null,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { pending = s; scope.launch { client.setStatus(s) } },
                    ) { Text(label) }
                }
            OutlinedButton(onClick = { leave("") }) { Text("Leave room") }
        }
        if (info.isNotEmpty()) Text(info)
    }
}
