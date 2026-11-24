package engine

import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.serialization.json.Json
import kotlin.random.Random

enum class ConnectResult { SESSION_ENDED, WRONG_CODE, NOT_FOUND }

private enum class Attempt { UNREACHABLE, WRONG_CODE, SESSION }

class PulseClient(private val http: HttpClient) {
    private val json = Json
    private val clientId = Random.nextLong().toULong().toString(16) + Random.nextLong().toULong().toString(16)
    private var sendToServer: (suspend (ClientMessage) -> Unit)? = null
    private val _messages = MutableSharedFlow<ServerMessage>(extraBufferCapacity = 16)
    val messages: SharedFlow<ServerMessage> = _messages

    private var lastRejection: String? = null
    val rejectionReason: String? get() = lastRejection

    private fun noteRejection(reason: String) {
        if (reason != REJECT_WRONG_CODE || lastRejection == null) lastRejection = reason
    }

    suspend fun connect(
        code: String,
        manualHost: String?,
        link: JoinLink? = null,
        relayOverride: String? = null,
    ): ConnectResult {
        lastRejection = null
        var wrongCode = false

        suspend fun tryUrl(url: String): Boolean {
            when (run(url, code)) {
                Attempt.SESSION -> return true
                Attempt.WRONG_CODE -> wrongCode = true
                Attempt.UNREACHABLE -> {}
            }
            return false
        }

        suspend fun tryHost(host: String, ports: List<Int>): Boolean {
            for (p in ports) if (tryUrl("ws://$host:$p/ws")) return true
            return false
        }

        if (link != null && link.port > 0) {
            for (h in link.hosts) if (tryHost(h, listOf(link.port))) return ConnectResult.SESSION_ENDED
        }
        if (!manualHost.isNullOrBlank()) {
            val text = manualHost.trim()
            val explicit = text.substringAfter(':', "").toIntOrNull()
            val host = text.substringBefore(':')
            if (tryHost(host, if (explicit != null) listOf(explicit) else HOST_PORTS)) {
                return ConnectResult.SESSION_ENDED
            }
        } else {
            if (tryHost("localhost", HOST_PORTS)) return ConnectResult.SESSION_ENDED
            for (f in discoverHosts()) {
                if (tryHost(f.host, listOf(f.port))) return ConnectResult.SESSION_ENDED
            }
        }
        val relay = relayOverride?.trim().orEmpty().ifEmpty { DEFAULT_RELAY_URL }
        if (tryUrl("${relay.trimEnd('/')}/join/$code")) return ConnectResult.SESSION_ENDED

        return if (wrongCode) ConnectResult.WRONG_CODE else ConnectResult.NOT_FOUND
    }

    private suspend fun run(url: String, code: String): Attempt {
        var outcome = Attempt.UNREACHABLE
        try {
            http.webSocket(urlString = url) {
                sendToServer = { m -> send(Frame.Text(json.encodeToString(ClientMessage.serializer(), m))) }
                sendToServer?.invoke(ClientMessage.Join(code, clientId))

                var first: ServerMessage? = null
                for (frame in incoming) {
                    if (frame is Frame.Text) {
                        first = json.decodeFromString(ServerMessage.serializer(), frame.readText())
                        break
                    }
                }
                if (first == null) return@webSocket
                if (first is ServerMessage.Rejected) {
                    noteRejection(first.reason)
                    outcome = Attempt.WRONG_CODE
                    return@webSocket
                }
                outcome = Attempt.SESSION
                _messages.emit(first)
                for (frame in incoming) {
                    if (frame is Frame.Text) {
                        _messages.emit(json.decodeFromString(ServerMessage.serializer(), frame.readText()))
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
        } finally {
            sendToServer = null
        }
        return outcome
    }

    suspend fun setStatus(status: Status) {
        sendToServer?.invoke(ClientMessage.SetStatus(status))
    }
}
