package engine

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.random.Random

/** How a lesson host talks to students. Local server, online relay and demo script each implement this. */
interface HostTransport {
    val port: Int
    fun send(connectionId: String, message: ServerMessage)
    fun broadcast(message: ServerMessage)
    fun connectionHelp(): List<String>
}

fun randomId(): String =
    Random.nextLong().toULong().toString(16) + Random.nextLong().toULong().toString(16)

fun newRoomCode(): String {
    val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    return (1..5).map { alphabet.random() }.joinToString("")
}

class LessonHost(
    private val scope: CoroutineScope,
    private val now: () -> Long,
) : LessonController {
    private val lock = Any()
    private var transport: HostTransport? = null

    private var intervalSec = 30
    private fun createRoom() = Room(
        newRoomCode(),
        cooldownMs = intervalSec * 1000L,
        firstDelayMs = minOf(intervalSec * 1000L, 20_000L),
    )
    private var room = createRoom()

    private val clientToPid = mutableMapOf<String, String>()
    private val connToPid = mutableMapOf<String, String>()
    private val pidToConn = mutableMapOf<String, String>()
    private val botJobs = mutableListOf<Job>()

    private val _state = MutableStateFlow(TeacherState())
    override val state: StateFlow<TeacherState> = _state

    init { publish() }

    fun attach(transport: HostTransport) {
        locked(lock) {
            this.transport = transport
            publish()
        }
    }

    // ---- called by transports ----

    fun onMessage(connectionId: String, message: ClientMessage) {
        val reply = locked(lock) {
            when (message) {
                is ClientMessage.Join -> handleJoin(connectionId, message)
                is ClientMessage.SetStatus -> handleSetStatus(connectionId, message)
            }
        }
        transport?.send(connectionId, reply)
    }

    fun onDisconnected(connectionId: String) {
        locked(lock) { handleDisconnect(connectionId) }
    }

    private fun handleJoin(connectionId: String, msg: ClientMessage.Join): ServerMessage {
        if (msg.roomCode != room.code) return ServerMessage.Rejected("Wrong room code.")
        val known = if (msg.clientId.isNotEmpty()) clientToPid[msg.clientId] else null
        val id = connToPid[connectionId] ?: known ?: randomId()
        connToPid[connectionId] = id
        if (msg.clientId.isNotEmpty()) clientToPid[msg.clientId] = id
        pidToConn[id] = connectionId
        room.join(id, now())
        publish()
        return ServerMessage.Joined(id, room.currentTopic?.name)
    }

    private fun handleSetStatus(connectionId: String, msg: ClientMessage.SetStatus): ServerMessage {
        val id = connToPid[connectionId] ?: return ServerMessage.Rejected("join first")
        return when (val r = room.setStatus(id, msg.status, now())) {
            is SetStatusResult.Accepted -> {
                publish()
                ServerMessage.StatusAccepted(r.nextAllowedAtMs - now())
            }
            is SetStatusResult.TooSoon -> ServerMessage.Rejected("too soon", r.retryAfterMs)
            SetStatusResult.NoActiveTopic -> ServerMessage.Rejected("no active topic")
            SetStatusResult.UnknownParticipant -> ServerMessage.Rejected("unknown participant")
        }
    }

    private fun handleDisconnect(connectionId: String) {
        val id = connToPid.remove(connectionId) ?: return
        // A student who already rejoined on a newer connection must not be marked as gone.
        if (pidToConn[id] == connectionId) {
            pidToConn.remove(id)
            room.leave(id, now())
            publish()
        }
    }

    // ---- called by the teacher's screen ----

    override fun startTopic(name: String) {
        locked(lock) {
            room.startTopic(name, now())
            publish()
        }
        transport?.broadcast(ServerMessage.TopicChanged(name))
    }

    override fun setInterval(seconds: Int) {
        locked(lock) {
            intervalSec = seconds
            room.cooldownMs = seconds * 1000L
            room.firstDelayMs = minOf(seconds * 1000L, 20_000L)
            publish()
        }
    }

    override fun endLesson(): LessonSnapshot {
        cancelBots()
        val snapshot = locked(lock) {
            room.endTopic(now())
            publish()
            LessonSnapshot(room.topics, room.events, room.participantIds, room.presenceIntervals)
        }
        transport?.broadcast(ServerMessage.RoomClosed())
        return snapshot
    }

    override fun newLesson() {
        cancelBots()
        locked(lock) {
            room = createRoom()
            clientToPid.clear()
            connToPid.clear()
            pidToConn.clear()
            publish()
        }
    }

    override fun connectionHelp(): List<String> = transport?.connectionHelp() ?: emptyList()

    // ---- demo bots (testing only; the separate demo sandbox replaces this later) ----

    private fun pickStatus(topicIndex: Int): Status {
        val r = Random.nextInt(100)
        val lostShare = if (topicIndex % 2 == 0) 50 else 15
        return when {
            r < lostShare -> Status.LOST
            r < lostShare + 25 -> Status.UNSURE
            else -> Status.GOT_IT
        }
    }

    private fun botStep(id: String) {
        val status = pickStatus(room.topics.size)
        if (room.setStatus(id, status, now()) is SetStatusResult.Accepted) publish()
    }

    override fun addBots(count: Int) {
        val ids = locked(lock) {
            val start = room.participantIds.count { it.startsWith("bot-") }
            val list = (1..count).map { "bot-${start + it}" }
            list.forEach { room.join(it, now()) }
            publish()
            list
        }
        ids.forEach { id ->
            val job = scope.launch {
                while (isActive) {
                    delay(Random.nextLong(3_000, 9_000))
                    locked(lock) { botStep(id) }
                }
            }
            locked(lock) { botJobs += job }
        }
    }

    private fun cancelBots() {
        val jobs = locked(lock) { botJobs.toList().also { botJobs.clear() } }
        jobs.forEach { it.cancel() }
    }

    private fun publish() {
        val active = room.activeParticipantIds
        _state.value = TeacherState(
            code = room.code,
            topicName = room.currentTopic?.name,
            counts = room.currentCounts(),
            participants = active.size,
            simulated = active.count { it.startsWith("bot-") },
            intervalSec = intervalSec,
            port = transport?.port ?: 0,
        )
    }
}
