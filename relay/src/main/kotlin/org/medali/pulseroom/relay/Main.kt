package org.medali.pulseroom.relay

import engine.HostFrame
import engine.RELAY_PORT
import engine.RelayFrame
import engine.normalizeCode
import engine.randomId
import io.ktor.server.application.install
import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.CloseReason
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readText
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.util.concurrent.ConcurrentHashMap

private const val MAX_MESSAGE_CHARS = 2_000
private const val MAX_STUDENTS_PER_ROOM = 500
private const val MAX_ROOMS = 200

private class HostRoom(val outbox: Channel<String>) {
    val students = ConcurrentHashMap<String, Channel<String>>()
}

private val rooms = ConcurrentHashMap<String, HostRoom>()
private val json = Json

private fun encode(frame: RelayFrame) = json.encodeToString(RelayFrame.serializer(), frame)

fun main() {
    val port = System.getenv("PORT")?.toIntOrNull() ?: RELAY_PORT
    println("Pulse Room relay listening on port $port")
    embeddedServer(CIO, port = port, host = "0.0.0.0") {
        install(WebSockets) {
            pingPeriodMillis = 20_000
            timeoutMillis = 40_000
            maxFrameSize = 16_384
        }
        routing {
            get("/health") { call.respondText("ok") }

            // The teacher's app connects here.
            webSocket("/host") {
                val outbox = Channel<String>(Channel.UNLIMITED)
                val hostRoom = HostRoom(outbox)
                var code: String? = null
                launch { for (text in outbox) runCatching { send(Frame.Text(text)) } }
                try {
                    for (frame in incoming) {
                        if (frame !is Frame.Text) continue
                        val f = runCatching {
                            json.decodeFromString(HostFrame.serializer(), frame.readText())
                        }.getOrNull() ?: continue
                        when (f) {
                            is HostFrame.Register -> {
                                val newCode = normalizeCode(f.code)
                                val ok = rooms.size < MAX_ROOMS || rooms[newCode] === hostRoom
                                val taken = if (ok) rooms.putIfAbsent(newCode, hostRoom) else hostRoom
                                val accepted = ok && (taken == null || taken === hostRoom)
                                if (accepted) {
                                    code?.let { old -> if (old != newCode) rooms.remove(old, hostRoom) }
                                    code = newCode
                                }
                                outbox.trySend(encode(RelayFrame.Registered(accepted, if (accepted) "" else "code unavailable")))
                            }
                            is HostFrame.To -> hostRoom.students[f.conn]?.trySend(f.payload)
                            is HostFrame.All -> hostRoom.students.values.forEach { it.trySend(f.payload) }
                            is HostFrame.Close -> hostRoom.students.remove(f.conn)?.close()
                        }
                    }
                } finally {
                    code?.let { rooms.remove(it, hostRoom) }
                    hostRoom.students.values.forEach { it.close() }
                    hostRoom.students.clear()
                    outbox.close()
                }
            }

            // Students connect here with the room code.
            webSocket("/join/{code}") {
                val code = normalizeCode(call.parameters["code"].orEmpty())
                val room = rooms[code]
                if (room == null || room.students.size >= MAX_STUDENTS_PER_ROOM) {
                    close(CloseReason(4404, "no such room"))
                    return@webSocket
                }
                val conn = randomId()
                val outbox = Channel<String>(Channel.UNLIMITED)
                room.students[conn] = outbox
                launch {
                    for (text in outbox) runCatching { send(Frame.Text(text)) }
                    runCatching { close(CloseReason(CloseReason.Codes.NORMAL, "closed")) }
                }
                try {
                    for (frame in incoming) {
                        if (frame !is Frame.Text) continue
                        val text = frame.readText()
                        if (text.length > MAX_MESSAGE_CHARS) continue
                        room.outbox.trySend(encode(RelayFrame.From(conn, text)))
                    }
                } finally {
                    room.students.remove(conn)
                    room.outbox.trySend(encode(RelayFrame.Gone(conn)))
                    outbox.close()
                }
            }
        }
    }.start(wait = true)
}
