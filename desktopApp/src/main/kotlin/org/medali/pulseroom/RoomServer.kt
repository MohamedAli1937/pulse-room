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
import io.ktor.websocket.readText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress
import java.util.UUID
import kotlin.random.Random

data class TeacherState(
    val code: String = "",
    val topicName: String? = null,
    val counts: Map<Status, Int> = Status.entries.associateWith { 0 },
    val participants: Int = 0,
    val simulated: Int = 0,
    val intervalSec: Int = 30,
    val port: Int = 0,
)

data class LessonSnapshot(
    val topics: List<Topic>,
    val events: List<StatusEvent>,
    val participants: Set<String>,
    val presence: Map<String, List<Interval>>,
)

private fun newCode(): String {
    val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    return (1..5).map { alphabet.random() }.joinToString("")
}

class RoomServer() {
    private val lock = Any()
    private val json = Json
    private var server: EmbeddedServer<*, *>? = null
    private var discoverySocket: DatagramSocket? = null
    private val sessions = mutableSetOf<WebSocketSession>()
    private val clientToPid = mutableMapOf<String, String>()
    private val pidSessions = mutableMapOf<String, WebSocketSession>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val botJobs = mutableListOf<Job>()
    private var stopped = false
    private var boundPort = 0

    private var intervalSec = 30
    private fun createRoom() = Room(
        newCode(),
        cooldownMs = intervalSec * 1000L,
        firstDelayMs = minOf(intervalSec * 1000L, 20_000L),
    )
    private var room = createRoom()

    private val _state = MutableStateFlow(TeacherState())
    val state: StateFlow<TeacherState> = _state

    init { publish() }

    private fun now() = System.currentTimeMillis()

    private fun publish() {
        val active = room.activeParticipantIds
        _state.value = TeacherState(
            code = room.code,
            topicName = room.currentTopic?.name,
            counts = room.currentCounts(),
            participants = active.size,
            simulated = active.count { it.startsWith("bot-") },
            intervalSec = intervalSec,
            port = boundPort,
        )
    }

    private fun broadcast(message: ServerMessage) {
        val text = json.encodeToString(ServerMessage.serializer(), message)
        val targets = synchronized(sessions) { sessions.toList() }
        scope.launch { targets.forEach { runCatching { it.send(Frame.Text(text)) } } }
    }

    fun startTopic(name: String) {
        synchronized(lock) { room.startTopic(name, now()); publish() }
        broadcast(ServerMessage.TopicChanged(name))
    }

    fun setInterval(seconds: Int) {
        synchronized(lock) {
            intervalSec = seconds
            room.cooldownMs = seconds * 1000L
            room.firstDelayMs = minOf(seconds * 1000L, 20_000L)
            publish()
        }
    }

    fun newLesson() {
        botJobs.forEach { it.cancel() }
        botJobs.clear()
        synchronized(lock) { room = createRoom(); clientToPid.clear(); pidSessions.clear(); publish() }
    }

    private fun pickStatus(topicIndex: Int): Status {
        val r = Random.nextInt(100)
        val lostShare = if (topicIndex % 2 == 0) 50 else 15
        return when {
            r < lostShare -> Status.LOST
            r < lostShare + 25 -> Status.UNSURE
            else -> Status.GOT_IT
        }
    }

    fun addBots(count: Int) {
        val ids = synchronized(lock) {
            val start = room.participantIds.count { it.startsWith("bot-") }
            (1..count).map { "bot-${start + it}" }.also { list ->
                list.forEach { room.join(it, now()) }
                publish()
            }
        }
        ids.forEach { id ->
            botJobs += scope.launch {
                while (isActive) {
                    delay(Random.nextLong(3_000, 9_000))
                    synchronized(lock) {
                        val status = pickStatus(room.topics.size)
                        if (room.setStatus(id, status, now()) is SetStatusResult.Accepted) publish()
                    }
                }
            }
        }
    }

    fun endLesson(): LessonSnapshot {
        botJobs.forEach { it.cancel() }
        botJobs.clear()
        val snapshot = synchronized(lock) {
            room.endTopic(now())
            publish()
            LessonSnapshot(room.topics, room.events, room.participantIds, room.presenceIntervals)
        }
        broadcast(ServerMessage.RoomClosed())
        return snapshot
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
                    val code = synchronized(lock) { room.code }
                    if (text == "PULSE?$code") {
                        val reply = "PULSE!$boundPort".toByteArray()
                        s.send(DatagramPacket(reply, reply.size, packet.address, packet.port))
                    }
                }
            } catch (e: Exception) {
                // socket closed on stop
            }
        }
    }

    fun start() {
        val module: Application.() -> Unit = {
            install(WebSockets)
            routing {
                webSocket("/ws") {
                    var pid: String? = null
                    synchronized(sessions) { sessions += this }
                    try {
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
                                        ServerMessage.Rejected("Wrong room code.")
                                    } else {
                                        val known = if (msg.clientId.isNotEmpty()) clientToPid[msg.clientId] else null
                                        val id = pid ?: known ?: UUID.randomUUID().toString()
                                        pid = id
                                        if (msg.clientId.isNotEmpty()) clientToPid[msg.clientId] = id
                                        pidSessions[id] = this
                                        room.join(id, now())
                                        publish()
                                        ServerMessage.Joined(id, room.currentTopic?.name)
                                    }
                                }
                                is ClientMessage.SetStatus -> synchronized(lock) {
                                    val id = pid
                                    if (id == null) {
                                        ServerMessage.Rejected("join first")
                                    } else when (val r = room.setStatus(id, msg.status, now())) {
                                        is SetStatusResult.Accepted -> {
                                            publish()
                                            ServerMessage.StatusAccepted(r.nextAllowedAtMs - now())
                                        }
                                        is SetStatusResult.TooSoon -> ServerMessage.Rejected("too soon", r.retryAfterMs)
                                        SetStatusResult.NoActiveTopic -> ServerMessage.Rejected("no active topic")
                                        SetStatusResult.UnknownParticipant -> ServerMessage.Rejected("unknown participant")
                                    }
                                }
                            }
                            send(Frame.Text(json.encodeToString(ServerMessage.serializer(), reply)))
                        }
                    } finally {
                        synchronized(sessions) { sessions -= this }
                        pid?.let { id ->
                            synchronized(lock) {
                                if (pidSessions[id] === this) {
                                    pidSessions.remove(id)
                                    room.leave(id, now())
                                    publish()
                                }
                            }
                        }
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
        synchronized(lock) { publish() }
        startDiscovery()
        println("Pulse server listening on port $boundPort")
    }

    fun stop() {
        if (stopped) return
        stopped = true
        botJobs.forEach { it.cancel() }
        val text = json.encodeToString(ServerMessage.serializer(), ServerMessage.RoomClosed())
        val targets = synchronized(sessions) { sessions.toList() }
        runBlocking {
            targets.forEach { runCatching { withTimeout(500) { it.send(Frame.Text(text)) } } }
        }
        discoverySocket?.close()
        server?.stop(300, 1000)
        scope.cancel()
    }
}
