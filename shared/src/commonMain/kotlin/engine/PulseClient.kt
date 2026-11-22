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

class PulseClient(private val http: HttpClient) {
    private val json = Json
    private val clientId = Random.nextLong().toULong().toString(16) + Random.nextLong().toULong().toString(16)
    private var sendToServer: (suspend (ClientMessage) -> Unit)? = null
    private val _messages = MutableSharedFlow<ServerMessage>(extraBufferCapacity = 16)
    val messages: SharedFlow<ServerMessage> = _messages

    /** Returns true if a teacher was reached (even if the session later ended). */
    suspend fun connect(code: String, manualHost: String?): Boolean {
        if (!manualHost.isNullOrBlank()) return run(manualHost.trim(), code)
        if (run("localhost", code)) return true
        val found = discoverHost(code) ?: return false
        return run(found, code)
    }

    private suspend fun run(host: String, code: String): Boolean {
        var connected = false
        try {
            http.webSocket(host = host, port = HOST_PORT, path = "/ws") {
                connected = true
                sendToServer = { m: ClientMessage -> send(Frame.Text(json.encodeToString(ClientMessage.serializer(), m))) }
                sendToServer?.invoke(ClientMessage.Join(code, clientId))
                for (frame in incoming) {
                    if (frame is Frame.Text) {
                        _messages.emit(json.decodeFromString(ServerMessage.serializer(), frame.readText()))
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // not reachable, or the session dropped
        } finally {
            sendToServer = null
        }
        return connected
    }

    suspend fun setStatus(status: Status) {
        sendToServer?.invoke(ClientMessage.SetStatus(status))
    }
}
