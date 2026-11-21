package org.medali.pulseroom

import engine.*
import io.ktor.server.application.install
import io.ktor.server.cio.CIO
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import io.ktor.server.routing.routing
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.util.UUID

class RoomServer(private val room: Room, private val port: Int = 8080) {
    private val lock = Any()
    private val json = Json
    private var server: EmbeddedServer<*, *>? = null

    private fun now() = System.currentTimeMillis()

    fun startTopic(name: String) = synchronized(lock) { room.startTopic(name, now()) }

    fun start() {
        server = embeddedServer(CIO, port = port, host = "0.0.0.0") {
            install(WebSockets)
            routing {
                webSocket("/ws") {
                    var pid: String? = null
                    for (frame in incoming) {
                        if (frame !is Frame.Text) continue
                        val msg = try {
                            json.decodeFromString(ClientMessage.serializer(), frame.readText())
                        } catch (e: SerializationException) {
                            send(Frame.Text(json.encodeToString(
                                ServerMessage.serializer(), ServerMessage.Rejected("bad message"))))
                            continue
                        }
                        val reply: ServerMessage = when (msg) {
                            is ClientMessage.Join -> synchronized(lock) {
                                if (msg.roomCode != room.code) {
                                    ServerMessage.Rejected("wrong room code")
                                } else {
                                    val id = pid ?: UUID.randomUUID().toString().also { pid = it }
                                    room.join(id, now())
                                    ServerMessage.Joined(id, room.currentTopic?.name)
                                }
                            }
                            is ClientMessage.SetStatus -> synchronized(lock) {
                                val id = pid
                                if (id == null) {
                                    ServerMessage.Rejected("join first")
                                } else when (val r = room.setStatus(id, msg.status, now())) {
                                    is SetStatusResult.Accepted -> { println("status $msg from $id"); ServerMessage.StatusAccepted(r.nextAllowedAtMs - now()) }
                                    is SetStatusResult.TooSoon -> ServerMessage.Rejected("too soon", r.retryAfterMs)
                                    SetStatusResult.NoActiveTopic -> ServerMessage.Rejected("no active topic")
                                    SetStatusResult.UnknownParticipant -> ServerMessage.Rejected("unknown participant")
                                }
                            }
                        }
                        send(Frame.Text(json.encodeToString(ServerMessage.serializer(), reply)))
                    }
                }
            }
        }.also { it.start(wait = false) }
    println("Pulse server listening on port $port")
    }

    fun stop() {
        server?.stop(1000, 2000)
    }
}