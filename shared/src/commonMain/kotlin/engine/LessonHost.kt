package engine

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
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
    private val scope: CoroutineScope,
    private val now: () -> Long,
    private val floodJoins: Int = 40,
    private val floodWindowMs: Long = 10_000,
) : LessonController {
    private val lock = Any()
    private var transport: HostTransport? = null

    private var intervalSec = 30
    private var maxStudents = 200
    private var roomLocked = false
    private var joinBurst = false
    private var roomOpenedAt = now()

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
    private val botJobs = mutableListOf<Job>()
    private val statuses = linkedMapOf<String, String>()

    private val _state = MutableStateFlow(TeacherState())
    override val state: StateFlow<TeacherState> = _state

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

    private fun activeRealCount() = room.activeParticipantIds.count { !it.startsWith("bot-") }

    private fun recordJoin() {
        val t = now()
        recentJoins.add(t)
        recentJoins.removeAll { it < t - floodWindowMs }
        if (recentJoins.size >= floodJoins) joinBurst = true
    }

    private fun handleJoin(connectionId: String, msg: ClientMessage.Join): ServerMessage {
        if (normalizeCode(msg.roomCode) != room.code) return ServerMessage.Rejected(REJECT_WRONG_CODE)
        val clientId = msg.clientId
        if (clientId.isNotEmpty() && clientId in blockedClients) {
            return ServerMessage.Rejected("You were removed from this room.")
        }
        val existing = connToPid[connectionId]
        val known = if (clientId.isNotEmpty()) clientToPid[clientId] else null
        if (existing == null && known == null) {
            if (roomLocked) return ServerMessage.Rejected("This room is locked by the teacher.")
            if (activeRealCount() >= maxStudents) return ServerMessage.Rejected("This room is full.")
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
            val ids = members.values.filter { it.joinedAtMs >= cutoff }.map { it.id }
            ids.forEach { removeLocked(it, block = true) }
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
        cancelBots()
        val snapshot = locked(lock) {
            room.endTopic(now())
            publish()
            LessonSnapshot(
                topics = room.topics,
                events = room.events.filter { it.participantId !in excluded },
                participants = room.participantIds - excluded,
                presence = room.presenceIntervals.filterKeys { it !in excluded },
            )
        }
        transport?.broadcast(ServerMessage.RoomClosed())
        return snapshot
    }

    override fun newLesson() {
        cancelBots()
        locked(lock) {
            room = createRoom()
            clientToPid.clear()
            pidToClient.clear()
            connToPid.clear()
            pidToConn.clear()
            members.clear()
            blockedClients.clear()
            excluded.clear()
            recentJoins.clear()
            roomLocked = false
            joinBurst = false
            roomOpenedAt = now()
            publish()
        }
    }

    override fun connectionHelp(): List<String> =
        transport?.let { t -> t.addresses().map { "$it:${t.port}" } }.orEmpty()

    override fun joinLink(): String {
        val t = transport
        return JoinLink(locked(lock) { room.code }, t?.addresses().orEmpty().take(3), t?.port ?: 0).toUri()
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
        val list = active.mapNotNull { members[it] }
            .sortedBy { it.joinedAtMs }
            .map { ParticipantInfo(it.id, it.nickname, ((it.joinedAtMs - roomOpenedAt) / 1000).toInt(), it.rejected) }
        _state.value = TeacherState(
            code = room.code,
            topicName = room.currentTopic?.name,
            counts = room.currentCounts(),
            participants = active.size,
            simulated = active.count { it.startsWith("bot-") },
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
