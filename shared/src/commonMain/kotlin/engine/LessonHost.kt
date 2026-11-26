package engine

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.random.Random

interface HostTransport {
    val port: Int
    fun send(connectionId: String, message: ServerMessage)
    fun broadcast(message: ServerMessage)
    fun close(connectionId: String)
    fun addresses(): List<String>
}

fun randomId(): String =
    Random.nextLong().toULong().toString(16) + Random.nextLong().toULong().toString(16)

private class Member(val id: String, val nickname: String, val joinedAtMs: Long) {
    var rejected = 0
}

class LessonHost(
    @Suppress("unused") private val scope: CoroutineScope,
    private val now: () -> Long,
    private val wallClock: () -> Long = now,
    private val floodJoins: Int = 40,
    private val floodWindowMs: Long = 10_000,
    private val demo: Boolean = false,
) : LessonController {
    private val lock = Any()
    private var transport: HostTransport? = null

    private var lessonName = ""
    private val startedAtWall = wallClock()
    private var ended = false
    private var lastSnap: LessonSnapshot? = null

    private var intervalSec = 30
    private var maxStudents = 200
    private var roomLocked = false
    private var joinBurst = false
    private val roomOpenedAt = now()

    private fun createRoom() = Room(
        newRoomCode(),
        cooldownMs = intervalSec * 1000L,
        firstDelayMs = minOf(intervalSec * 1000L, 20_000L),
    )
    private var room = createRoom()

    private val clientToPid = mutableMapOf<String, String>()
    private val pidToClient = mutableMapOf<String, String>()
    private val connToPid = mutableMapOf<String, String>()
    private val pidToConn = mutableMapOf<String, String>()
    private val members = mutableMapOf<String, Member>()
    private val blockedClients = mutableSetOf<String>()
    private val excluded = mutableSetOf<String>()
    private val recentJoins = mutableListOf<Long>()
    private val statuses = linkedMapOf<String, String>()

    private val _state = MutableStateFlow(TeacherState())
    override val state: StateFlow<TeacherState> = _state
    override val isDemo: Boolean get() = demo

    init { publish() }

    fun attach(transport: HostTransport) {
        locked(lock) {
            this.transport = transport
            publish()
        }
    }

    fun reportStatus(source: String, text: String) {
        locked(lock) {
            statuses[source] = text
            publish()
        }
    }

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

    private fun recordJoin() {
        val t = now()
        recentJoins.add(t)
        recentJoins.removeAll { it < t - floodWindowMs }
        if (recentJoins.size >= floodJoins) joinBurst = true
    }

    private fun handleJoin(connectionId: String, msg: ClientMessage.Join): ServerMessage {
        if (normalizeCode(msg.roomCode) != room.code) return ServerMessage.Rejected(REJECT_WRONG_CODE)
        if (ended) return ServerMessage.Rejected("This lesson has ended.")
        val clientId = msg.clientId
        if (clientId.isNotEmpty() && clientId in blockedClients) {
            return ServerMessage.Rejected("You were removed from this room.")
        }
        val existing = connToPid[connectionId]
        val known = if (clientId.isNotEmpty()) clientToPid[clientId] else null
        if (existing == null && known == null) {
            if (roomLocked) return ServerMessage.Rejected("This room is locked by the teacher.")
            if (room.activeParticipantIds.size >= maxStudents) return ServerMessage.Rejected("This room is full.")
        }
        val id = existing ?: known ?: randomId()
        connToPid[connectionId] = id
        pidToConn[id] = connectionId
        if (clientId.isNotEmpty()) {
            clientToPid[clientId] = id
            pidToClient[id] = clientId
        }
        val member = members.getOrPut(id) {
            recordJoin()
            Member(id, randomNickname(members.values.map { it.nickname }.toSet()), now())
        }
        room.join(id, now())
        publish()
        return ServerMessage.Joined(id, room.currentTopic?.name, member.nickname)
    }

    private fun handleSetStatus(connectionId: String, msg: ClientMessage.SetStatus): ServerMessage {
        val id = connToPid[connectionId] ?: return ServerMessage.Rejected("join first")
        return when (val r = room.setStatus(id, msg.status, now())) {
            is SetStatusResult.Accepted -> {
                publish()
                ServerMessage.StatusAccepted(r.nextAllowedAtMs - now())
            }
            is SetStatusResult.TooSoon -> {
                members[id]?.let { it.rejected += 1 }
                ServerMessage.Rejected("too soon", r.retryAfterMs)
            }
            SetStatusResult.NoActiveTopic -> ServerMessage.Rejected("no active topic")
            SetStatusResult.UnknownParticipant -> ServerMessage.Rejected("unknown participant")
        }
    }

    private fun handleDisconnect(connectionId: String) {
        val id = connToPid.remove(connectionId) ?: return
        if (pidToConn[id] == connectionId) {
            pidToConn.remove(id)
            room.leave(id, now())
            publish()
        }
    }

    // ---- called by the teacher's screen ----

    override fun setLessonName(name: String) {
        locked(lock) {
            lessonName = name.trim()
            publish()
        }
    }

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

    override fun setMaxStudents(count: Int) {
        locked(lock) {
            maxStudents = count
            publish()
        }
    }

    override fun setLocked(value: Boolean) {
        locked(lock) {
            roomLocked = value
            if (value) joinBurst = false
            publish()
        }
    }

    override fun dismissAlert() {
        locked(lock) {
            joinBurst = false
            publish()
        }
    }

    override fun remove(participantId: String) {
        locked(lock) { removeLocked(participantId, block = false) }
    }

    override fun block(participantId: String) {
        locked(lock) { removeLocked(participantId, block = true) }
    }

    override fun unblock(participantId: String) {
        locked(lock) {
            pidToClient[participantId]?.let { blockedClients -= it }
            excluded -= participantId
            publish()
        }
    }

    override fun unblockAll() {
        locked(lock) {
            blockedClients.clear()
            excluded.clear()
            publish()
        }
    }

    override fun removeRecentJoins(minutes: Int) {
        locked(lock) {
            val cutoff = now() - minutes * 60_000L
            members.values.filter { it.joinedAtMs >= cutoff }.map { it.id }
                .forEach { removeLocked(it, block = true) }
            joinBurst = false
            publish()
        }
    }

    private fun removeLocked(pid: String, block: Boolean) {
        val conn = pidToConn.remove(pid)
        if (conn != null) {
            connToPid.remove(conn)
            transport?.send(conn, ServerMessage.Removed())
            transport?.close(conn)
        }
        room.leave(pid, now())
        if (block) {
            pidToClient[pid]?.let { blockedClients += it }
            excluded += pid
        }
        publish()
    }

    override fun endLesson(): LessonSnapshot {
        val snapshot = locked(lock) {
            if (!ended) room.endTopic(now())
            ended = true
            val snap = LessonSnapshot(
                name = lessonName.ifBlank { "Lesson" },
                startedAtMs = startedAtWall,
                demo = demo,
                topics = room.topics,
                events = room.events.filter { it.participantId !in excluded },
                participants = room.participantIds - excluded,
                presence = room.presenceIntervals.filterKeys { it !in excluded },
            )
            lastSnap = snap
            publish()
            snap
        }
        transport?.broadcast(ServerMessage.RoomClosed())
        return snapshot
    }

    override fun lastSnapshot(): LessonSnapshot? = locked(lock) { lastSnap }

    override fun connectionHelp(): List<String> =
        transport?.let { t -> t.addresses().map { "$it:${t.port}" } }.orEmpty()

    override fun joinLink(): String {
        val t = transport
        return JoinLink(locked(lock) { room.code }, t?.addresses().orEmpty().take(3), t?.port ?: 0).toUri()
    }

    private fun publish() {
        val active = room.activeParticipantIds
        val list = active.mapNotNull { members[it] }
            .sortedBy { it.joinedAtMs }
            .map { ParticipantInfo(it.id, it.nickname, ((it.joinedAtMs - roomOpenedAt) / 1000).toInt(), it.rejected) }
        _state.value = TeacherState(
            lessonName = lessonName,
            code = room.code,
            topicName = room.currentTopic?.name,
            topicsStarted = room.topics.size,
            ended = ended,
            counts = room.currentCounts(),
            participants = active.size,
            intervalSec = intervalSec,
            port = transport?.port ?: 0,
            maxStudents = maxStudents,
            roomLocked = roomLocked,
            joinBurst = joinBurst,
            participantList = list,
            blockedList = excluded.mapNotNull { id -> members[id]?.let { BlockedInfo(id, it.nickname) } },
            connectionStatus = statuses.values.toList(),
        )
    }
}
