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
fun ParticipantScreen(client: PulseClient, onBack: (() -> Unit)? = null) {
    var code by remember { mutableStateOf("") }
    var manualHost by remember { mutableStateOf("") }
    var showAdvanced by remember { mutableStateOf(false) }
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
    }

    fun leave(message: String) {
        job?.cancel()
        job = null
        resetSession()
        info = message
    }

    LaunchedEffect(client) {
        client.messages.collect { msg ->
            when (msg) {
                is ServerMessage.Joined -> { joined = true; connecting = false; topic = msg.topicName; info = "" }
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
                code, { code = it.uppercase().take(8) },
                label = { Text("Room code") }, singleLine = true,
            )
            if (showAdvanced) {
                OutlinedTextField(
                    manualHost, { manualHost = it },
                    label = { Text("Teacher address (optional)") }, singleLine = true,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    enabled = code.isNotBlank() && !connecting,
                    onClick = {
                        info = ""
                        connecting = true
                        job = scope.launch {
                            try {
                                val result = client.connect(code.trim(), manualHost)
                                resetSession()
                                info = when (result) {
                                    ConnectResult.SESSION_ENDED -> "Connection to the lesson was lost."
                                    ConnectResult.WRONG_CODE -> "Wrong room code."
                                    ConnectResult.NOT_FOUND ->
                                        "No room found for this code. Check that you are on the same Wi-Fi."
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                resetSession()
                                info = "Connection failed: ${e.message}"
                            }
                        }
                    },
                ) { Text(if (connecting) "Searching..." else "Join") }
                TextButton(onClick = { showAdvanced = !showAdvanced }) { Text("Advanced") }
                if (onBack != null) TextButton(onClick = onBack) { Text("Back") }
            }
        } else {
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
