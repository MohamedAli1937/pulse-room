package org.medali.pulseroom

import engine.*
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.cio.CIO
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import io.ktor.server.routing.routing
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.WebSocketSession
import io.ktor.websocket.close
import io.ktor.websocket.readText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress
import java.util.concurrent.ConcurrentHashMap

class LocalKtorTransport(
    private val host: LessonHost,
    private val scope: CoroutineScope,
) : HostTransport {
    private val json = Json
    private val outboxes = ConcurrentHashMap<String, Channel<String>>()
    private val sessions = ConcurrentHashMap<String, WebSocketSession>()
    private var server: EmbeddedServer<*, *>? = null
    private var discoverySocket: DatagramSocket? = null
    private var boundPort = 0
    private var stopped = false

    override val port: Int get() = boundPort

    override fun send(connectionId: String, message: ServerMessage) {
        outboxes[connectionId]?.trySend(json.encodeToString(ServerMessage.serializer(), message))
    }

    override fun broadcast(message: ServerMessage) {
        val text = json.encodeToString(ServerMessage.serializer(), message)
        outboxes.values.forEach { it.trySend(text) }
    }

    override fun close(connectionId: String) {
        val session = sessions[connectionId] ?: return
        scope.launch {
            delay(400)
            runCatching { session.close() }
        }
    }

    override fun addresses(): List<String> = localAddresses()

    fun start() {
        val module: Application.() -> Unit = {
            install(WebSockets)
            routing {
                webSocket("/ws") {
                    val id = randomId()
                    val outbox = Channel<String>(Channel.UNLIMITED)
                    outboxes[id] = outbox
                    sessions[id] = this
                    launch {
                        for (text in outbox) runCatching { send(Frame.Text(text)) }
                    }
                    try {
                        for (frame in incoming) {
                            if (frame !is Frame.Text) continue
                            val msg = try {
                                json.decodeFromString(ClientMessage.serializer(), frame.readText())
                            } catch (e: SerializationException) {
                                outbox.trySend(
                                    json.encodeToString(ServerMessage.serializer(), ServerMessage.Rejected("bad message"))
                                )
                                continue
                            }
                            host.onMessage(id, msg)
                        }
                    } finally {
                        sessions.remove(id)
                        outboxes.remove(id)
                        outbox.close()
                        host.onDisconnected(id)
                    }
                }
            }
        }

        var lastError: Throwable? = null
        for (p in HOST_PORTS) {
            try {
                val candidate = embeddedServer(CIO, port = p, host = "0.0.0.0", module = module)
                candidate.start(wait = false)
                server = candidate
                boundPort = p
                break
            } catch (e: Exception) {
                lastError = e
            }
        }
        if (server == null) throw IllegalStateException("No free port among $HOST_PORTS", lastError)
        startDiscovery()
        println("Pulse server listening on port $boundPort")
    }

    private fun startDiscovery() {
        scope.launch {
            var socket: DatagramSocket? = null
            for (p in DISCOVERY_PORTS) {
                try {
                    socket = DatagramSocket(null).apply { bind(InetSocketAddress(p)) }
                    break
                } catch (e: Exception) {
                    socket = null
                }
            }
            val s = socket ?: return@launch
            discoverySocket = s
            try {
                val buffer = ByteArray(128)
                while (isActive) {
                    val packet = DatagramPacket(buffer, buffer.size)
                    s.receive(packet)
                    val text = String(packet.data, 0, packet.length)
                    if (text == "PULSE?") {
                        val reply = "PULSE!$boundPort".toByteArray()
                        s.send(DatagramPacket(reply, reply.size, packet.address, packet.port))
                    }
                }
            } catch (e: Exception) {}
        }
    }

    fun stop() {
        if (stopped) return
        stopped = true
        broadcast(ServerMessage.RoomClosed())
        Thread.sleep(300)
        discoverySocket?.close()
        server?.stop(300, 1000)
    }
}

class LocalSession(relayUrl: String? = null) : TeacherSession {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    override val host = LessonHost(scope, now = { System.currentTimeMillis() })
    private val local = LocalKtorTransport(host, scope)
    private val relay = relayUrl?.let { RelayTransport(host, scope, it) }
    private val all = CompositeTransport(listOfNotNull(local, relay))

    fun start() {
        try {
            host.attach(all)
            local.start()
            relay?.start()
            host.reportStatus("local", "Classroom network: ready")
        } catch (e: Exception) {
            scope.cancel()
            throw e
        }
    }

    override fun stop() {
        all.broadcast(ServerMessage.RoomClosed())
        Thread.sleep(400)
        relay?.stop()
        local.stop()
        scope.cancel()
    }
}
