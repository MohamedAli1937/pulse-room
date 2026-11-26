package engine

import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable

data class ParticipantInfo(val id: String, val nickname: String, val joinedSec: Int, val rejectedRequests: Int)
data class BlockedInfo(val id: String, val nickname: String)

data class TeacherState(
    val lessonName: String = "",
    val code: String = "",
    val topicName: String? = null,
    val topicsStarted: Int = 0,
    val ended: Boolean = false,
    val counts: Map<Status, Int> = Status.entries.associateWith { 0 },
    val participants: Int = 0,
    val intervalSec: Int = 30,
    val port: Int = 0,
    val maxStudents: Int = 200,
    val roomLocked: Boolean = false,
    val joinBurst: Boolean = false,
    val participantList: List<ParticipantInfo> = emptyList(),
    val blockedList: List<BlockedInfo> = emptyList(),
    val connectionStatus: List<String> = emptyList(),
)

@Serializable
data class LessonSnapshot(
    val name: String,
    val startedAtMs: Long,
    val demo: Boolean,
    val topics: List<Topic>,
    val events: List<StatusEvent>,
    val participants: Set<String>,
    val presence: Map<String, List<Interval>>,
)

interface LessonController {
    val state: StateFlow<TeacherState>
    val isDemo: Boolean get() = false
    fun setLessonName(name: String)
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
    fun endLesson(): LessonSnapshot
    fun lastSnapshot(): LessonSnapshot?
    fun connectionHelp(): List<String>
    fun joinLink(): String
    fun startAutoplay() {}
}
