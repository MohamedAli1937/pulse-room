package org.medali.pulseroom

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeContentPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import engine.ParticipantScreen
import engine.PulseClient
import engine.QrScanner
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.websocket.WebSockets
import androidx.compose.ui.Modifier

@Composable
fun App(onBack: (() -> Unit)? = null, scanner: QrScanner? = null) {
    MaterialTheme {
        val client = remember {
            PulseClient(HttpClient {
                install(WebSockets)
                install(HttpTimeout) { connectTimeoutMillis = 2_000 }
            })
        }
        Box(
            Modifier
                .background(MaterialTheme.colorScheme.primaryContainer)
                .safeContentPadding()
                .fillMaxSize(),
        ) {
            ParticipantScreen(client, onBack, scanner)
        }
    }
}
