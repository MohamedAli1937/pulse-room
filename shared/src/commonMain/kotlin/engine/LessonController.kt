package engine

import kotlinx.coroutines.flow.StateFlow

data class ParticipantInfo(
    val id: String,
    val nickname: String,
    val joinedSec: Int,
    val rejectedRequests: Int,
)

data class BlockedInfo(val id: String, val nickname: String)

data class TeacherState(
    val code: String = "",
    val topicName: String? = null,
    val counts: Map<Status, Int> = Status.entries.associateWith { 0 },
    val participants: Int = 0,
    val simulated: Int = 0,
    val intervalSec: Int = 30,
    val port: Int = 0,
    val maxStudents: Int = 200,
    val roomLocked: Boolean = false,
    val joinBurst: Boolean = false,
    val participantList: List<ParticipantInfo> = emptyList(),
    val blockedList: List<BlockedInfo> = emptyList(),
    val connectionStatus: List<String> = emptyList(),
)

data class LessonSnapshot(
    val topics: List<Topic>,
    val events: List<StatusEvent>,
    val participants: Set<String>,
    val presence: Map<String, List<Interval>>,
)

interface LessonController {
    val state: StateFlow<TeacherState>
    fun startTopic(name: String)
    fun setInterval(seconds: Int)
    fun setMaxStudents(count: Int)
    fun setLocked(value: Boolean)
    fun remove(participantId: String)
    fun block(participantId: String)
    fun unblock(participantId: String)
    fun unblockAll()
    fun removeRecentJoins(minutes: Int)
    fun dismissAlert()
    fun addBots(count: Int)
    fun endLesson(): LessonSnapshot
    fun newLesson()
    fun connectionHelp(): List<String>
    fun joinLink(): String
}
