package engine

import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

class RelayTransport(
    private val host: LessonHost,
    private val scope: CoroutineScope,
    private val relayUrl: String,
) : HostTransport {
    private val json = Json
    private val http = HttpClient { install(WebSockets) }
    private val outbox = Channel<String>(Channel.UNLIMITED)
    private val connLock = Any()
    private val conns = mutableSetOf<String>()
    private var job: Job? = null

    override val port: Int get() = 0
    override fun addresses(): List<String> = emptyList()

    private fun enqueue(frame: HostFrame) {
        outbox.trySend(json.encodeToString(HostFrame.serializer(), frame))
    }

    private fun isMine(id: String): Boolean = locked(connLock) { id in conns }

    override fun send(connectionId: String, message: ServerMessage) {
        if (!isMine(connectionId)) return
        enqueue(HostFrame.To(connectionId, json.encodeToString(ServerMessage.serializer(), message)))
    }

    override fun broadcast(message: ServerMessage) {
        enqueue(HostFrame.All(json.encodeToString(ServerMessage.serializer(), message)))
    }

    override fun close(connectionId: String) {
        if (isMine(connectionId)) enqueue(HostFrame.Close(connectionId))
    }

    fun start() {
        job = scope.launch {
            while (isActive) {
                host.reportStatus("online", "Online: connecting to $relayUrl ...")
                var failure = "connection closed"
                try {
                    http.webSocket(urlString = "${relayUrl.trimEnd('/')}/host") {
                        while (outbox.tryReceive().isSuccess) { /* drop frames queued while offline */ }
                        host.reportStatus("online", "Online: connected")
                        val writer = launch { for (text in outbox) send(Frame.Text(text)) }
                        val watcher = launch {
                            host.state.map { it.code }.distinctUntilChanged()
                                .collect { enqueue(HostFrame.Register(it)) }
                        }
                        try {
                            for (frame in incoming) {
                                if (frame is Frame.Text) handle(frame.readText())
                            }
                        } finally {
                            writer.cancel()
                            watcher.cancel()
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    failure = "${e::class.simpleName}: ${e.message}"
                }
                locked(connLock) { conns.clear() }
                host.reportStatus("online", "Online: reconnecting ($failure)")
                delay(2_000)
            }
        }
    }

    private fun handle(text: String) {
        val frame = runCatching { json.decodeFromString(RelayFrame.serializer(), text) }.getOrNull() ?: return
        when (frame) {
            is RelayFrame.Registered ->
                if (!frame.ok) host.reportStatus("online", "Online: ${frame.reason}")
            is RelayFrame.From -> {
                locked(connLock) { conns.add(frame.conn) }
                val msg = runCatching { json.decodeFromString(ClientMessage.serializer(), frame.payload) }.getOrNull()
                if (msg != null) host.onMessage(frame.conn, msg)
            }
            is RelayFrame.Gone -> {
                locked(connLock) { conns.remove(frame.conn) }
                host.onDisconnected(frame.conn)
            }
        }
    }

    fun stop() {
        job?.cancel()
        http.close()
    }
}
