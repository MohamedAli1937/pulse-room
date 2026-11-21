package engine

import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.WebSocketSession
import io.ktor.websocket.readText
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.serialization.json.Json

class PulseClient(private val http: HttpClient) {
    private val json = Json
    private var session: WebSocketSession? = null
    private val _messages = MutableSharedFlow<ServerMessage>(extraBufferCapacity = 16)
    val messages: SharedFlow<ServerMessage> = _messages

    suspend fun run(host: String, port: Int, roomCode: String) {
        http.webSocket(host = host, port = port, path = "/ws") {
            session = this
            sendMessage(ClientMessage.Join(roomCode))
            for (frame in incoming) {
                if (frame is Frame.Text) {
                    val message = json.decodeFromString(ServerMessage.serializer(), frame.readText())
                    _messages.emit(message)
                }
            }
            session = null
        }
    }

    private suspend fun WebSocketSession.sendMessage(message: ClientMessage) {
        send(
            Frame.Text(
                json.encodeToString(ClientMessage.serializer(), message)
            )
        )
    }

    suspend fun setStatus(status: Status) {
        val activeSession = session ?: return
        activeSession.sendMessage(ClientMessage.SetStatus(status))
    }
}
