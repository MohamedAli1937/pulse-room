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
import io.ktor.websocket.WebSocketSession
import io.ktor.websocket.readText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.random.Random
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.util.UUID

data class TeacherState(
    val topicName: String? = null,
    val counts: Map<Status, Int> = Status.entries.associateWith { 0 },
    val participants: Int = 0,
)

data class LessonSnapshot(
    val topics: List<Topic>,
    val events: List<StatusEvent>,
    val participants: Set<String>,
)

class RoomServer(private val room: Room, private val port: Int = 8080) {
    private val lock = Any()
    private val json = Json
    private var server: EmbeddedServer<*, *>? = null
    private val sessions = mutableSetOf<WebSocketSession>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(TeacherState())

    private val botJobs = mutableListOf<Job>()

    val state: StateFlow<TeacherState> = _state

    private fun now() = System.currentTimeMillis()

    private fun publish() {
        _state.value = TeacherState(room.currentTopic?.name, room.currentCounts(), room.participantIds.size)
    }

    fun startTopic(name: String) {
        synchronized(lock) { room.startTopic(name, now()); publish() }
        val text = json.encodeToString(ServerMessage.serializer(), ServerMessage.TopicChanged(name))
        val targets = synchronized(sessions) { sessions.toList() }
        scope.launch { targets.forEach { runCatching { it.send(Frame.Text(text)) } } }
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
        return synchronized(lock) {
            room.endTopic(now())
            publish()
            LessonSnapshot(room.topics, room.events, room.participantIds)
        }
    }

    fun start() {
        server = embeddedServer(CIO, port = port, host = "0.0.0.0") {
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
                                        ServerMessage.Rejected("wrong room code")
                                    } else {
                                        val id = pid ?: UUID.randomUUID().toString().also { pid = it }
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
                    }
                }
            }
        }.also { it.start(wait = false) }
        println("Pulse server listening on port $port")
    }

    fun stop() {
        server?.stop(1000, 2000)
        scope.cancel()
    }
}