package engine

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ParticipantScreen(client: PulseClient, defaultHost: String) {
    var host by remember { mutableStateOf(defaultHost) }
    var code by remember { mutableStateOf("ABC123") }
    var joined by remember { mutableStateOf(false) }
    var topic by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf("") }
    var current by remember { mutableStateOf<Status?>(null) }
    var pending by remember { mutableStateOf<Status?>(null) }
    var waitMs by remember { mutableStateOf(0L) }
    var waitVersion by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(client) {
        client.messages.collect { msg ->
            when (msg) {
                is ServerMessage.Joined -> { joined = true; topic = msg.topicName; info = "" }
                is ServerMessage.StatusAccepted -> {
                    current = pending; waitMs = maxOf(0L, msg.nextChangeAllowedAtMs - System.currentTimeMillis()); waitVersion++; info = ""                }
                is ServerMessage.Rejected -> {
                    info = msg.reason
                    if (msg.retryAfterMs > 0) { waitMs = msg.retryAfterMs; waitVersion++ }
                }
                is ServerMessage.TopicChanged -> { topic = msg.topicName; current = null }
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
            OutlinedTextField(host, { host = it }, label = { Text("Teacher address") })
            OutlinedTextField(code, { code = it.uppercase() }, label = { Text("Room code") })
            Button(onClick = {
                info = "Connecting..."
                scope.launch {
                    try {
                        client.run(host.trim(), 8080, code.trim())
                    } catch (e: Exception) {
                        info = "Connection failed: ${e::class.simpleName}: ${e.message}"
                    }
                    joined = false
                }
            }) { Text("Join") }
        } else {
            Text("Topic: ${topic ?: "waiting for the teacher"}")
            Text("Your status: ${current?.name ?: "NEUTRAL"}")
            val locked = waitMs > 0
            if (locked) Text("Next change in ${(waitMs + 999) / 1000}s")
            listOf(Status.GOT_IT to "Got it", Status.UNSURE to "Unsure", Status.LOST to "Lost").forEach { (s, label) ->
                Button(
                    enabled = !locked,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { pending = s; scope.launch { client.setStatus(s) } },
                ) { Text(label) }
            }
        }
        if (info.isNotEmpty()) Text(info)
    }
}