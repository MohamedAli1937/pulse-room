package org.medali.pulseroom

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeContentPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import engine.ParticipantScreen
import engine.PulseClient
import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.WebSockets

@Composable
@Preview
fun App() {
    MaterialTheme {
        val client = remember { PulseClient(HttpClient { install(WebSockets) }) }
        Box(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.primaryContainer)
                .safeContentPadding()
                .fillMaxSize(),
        ) {
            ParticipantScreen(client, defaultHost = "10.0.2.2")
        }
    }
}