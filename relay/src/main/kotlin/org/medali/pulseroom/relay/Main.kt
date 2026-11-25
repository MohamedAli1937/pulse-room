package org.medali.pulseroom.relay

import engine.HostFrame
import engine.RELAY_PORT
import engine.RelayFrame
import engine.ServerMessage
import engine.normalizeCode
import engine.randomId
import io.ktor.server.application.install
import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import io.ktor.server.plugins.origin
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.server.websocket.DefaultWebSocketServerSession
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.CloseReason
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readText
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

private const val MAX_MESSAGE_CHARS = 2_000
private const val MAX_STUDENTS_PER_ROOM = 500
private const val MAX_ROOMS = 200
private const val MAX_FAILED_JOINS_PER_MIN = 40
private const val BLOCK_MS = 120_000L
private const val MAX_CONNECT_RATE_PER_MIN = 300
private const val MAX_STUDENT_CONNECTIONS_PER_IP = 200
private const val MAX_HOSTS_PER_IP = 3
private const val MAX_MESSAGES_PER_WINDOW = 20
private const val MESSAGE_WINDOW_MS = 10_000L

private class HostRoom(val outbox: Channel<String>) {
    val students = ConcurrentHashMap<String, Channel<String>>()
}

private val rooms = ConcurrentHashMap<String, HostRoom>()
private val json = Json

private val failedJoins = RateLimiter(60_000)
private val connectRate = RateLimiter(60_000)
private val blockedUntil = ConcurrentHashMap<String, Long>()
private val studentConns = ConcurrentHashMap<String, AtomicInteger>()
private val hostConns = ConcurrentHashMap<String, AtomicInteger>()

private fun encode(frame: RelayFrame) = json.encodeToString(RelayFrame.serializer(), frame)

private fun counter(map: ConcurrentHashMap<String, AtomicInteger>, ip: String) =
    map.computeIfAbsent(ip) { AtomicInteger(0) }

private fun isBlocked(ip: String, now: Long): Boolean {
    val until = blockedUntil[ip] ?: return false
    if (until > now) return true
    blockedUntil.remove(ip, until)
    return false
}

private suspend fun DefaultWebSocketServerSession.refuse(reason: String) {
    runCatching {
        send(Frame.Text(json.encodeToString(ServerMessage.serializer(), ServerMessage.Rejected(reason))))
    }
    runCatching { close(CloseReason(4429, "refused")) }
}

fun main() {
    val port = System.getenv("PORT")?.toIntOrNull() ?: RELAY_PORT
    val bind = System.getenv("BIND") ?: "0.0.0.0"
    println("Pulse Room relay listening on $bind:$port")
    embeddedServer(CIO, port = port, host = bind) {
        install(WebSockets) {
            pingPeriodMillis = 20_000
            timeoutMillis = 40_000
            maxFrameSize = 16_384
        }
        launch {
            while (true) {
                delay(60_000)
                val now = System.currentTimeMillis()
                failedJoins.cleanup(now)
                connectRate.cleanup(now)
                blockedUntil.entries.removeIf { it.value < now }
                studentConns.entries.removeIf { it.value.get() <= 0 }
                hostConns.entries.removeIf { it.value.get() <= 0 }
            }
        }
        routing {
            get("/health") { call.respondText("ok") }

            webSocket("/host") {
                val ip = pickClientIp(call.request.origin.remoteHost, call.request.headers["X-Forwarded-For"])
                val now = System.currentTimeMillis()
                val hostsHere = counter(hostConns, ip)
                if (isBlocked(ip, now) ||
                    connectRate.hit(ip, now) > MAX_CONNECT_RATE_PER_MIN ||
                    hostsHere.get() >= MAX_HOSTS_PER_IP
                ) {
                    runCatching {
                        send(Frame.Text(encode(RelayFrame.Registered(false, "too many rooms or attempts from this address"))))
                    }
                    runCatching { close(CloseReason(4429, "refused")) }
                    return@webSocket
                }
                hostsHere.incrementAndGet()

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
                    hostsHere.decrementAndGet()
                    code?.let { rooms.remove(it, hostRoom) }
                    hostRoom.students.values.forEach { it.close() }
                    hostRoom.students.clear()
                    outbox.close()
                }
            }

            webSocket("/join/{code}") {
                val ip = pickClientIp(call.request.origin.remoteHost, call.request.headers["X-Forwarded-For"])
                val now = System.currentTimeMillis()
                val here = counter(studentConns, ip)
                if (isBlocked(ip, now) ||
                    connectRate.hit(ip, now) > MAX_CONNECT_RATE_PER_MIN ||
                    here.get() >= MAX_STUDENT_CONNECTIONS_PER_IP
                ) {
                    refuse("Too many attempts. Wait a couple of minutes and try again.")
                    return@webSocket
                }

                val code = normalizeCode(call.parameters["code"].orEmpty())
                val room = rooms[code]
                if (room == null) {
                    if (failedJoins.hit(ip, now) >= MAX_FAILED_JOINS_PER_MIN) {
                        blockedUntil[ip] = now + BLOCK_MS
                    }
                    close(CloseReason(4404, "no such room"))
                    return@webSocket
                }
                if (room.students.size >= MAX_STUDENTS_PER_ROOM) {
                    refuse("This room is full.")
                    return@webSocket
                }

                here.incrementAndGet()
                val conn = randomId()
                val outbox = Channel<String>(Channel.UNLIMITED)
                room.students[conn] = outbox
                launch {
                    for (text in outbox) runCatching { send(Frame.Text(text)) }
                    runCatching { close(CloseReason(CloseReason.Codes.NORMAL, "closed")) }
                }
                var windowStart = now
                var count = 0
                try {
                    for (frame in incoming) {
                        if (frame !is Frame.Text) continue
                        val t = System.currentTimeMillis()
                        if (t - windowStart > MESSAGE_WINDOW_MS) {
                            windowStart = t
                            count = 0
                        }
                        count += 1
                        if (count > MAX_MESSAGES_PER_WINDOW) {
                            runCatching { close(CloseReason(4429, "slow down")) }
                            break
                        }
                        val text = frame.readText()
                        if (text.length > MAX_MESSAGE_CHARS) continue
                        room.outbox.trySend(encode(RelayFrame.From(conn, text)))
                    }
                } finally {
                    here.decrementAndGet()
                    room.students.remove(conn)
                    room.outbox.trySend(encode(RelayFrame.Gone(conn)))
                    outbox.close()
                }
            }
        }
    }.start(wait = true)
}
