package engine

import kotlinx.coroutines.flow.StateFlow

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

interface LessonController {
    val state: StateFlow<TeacherState>
    fun startTopic(name: String)
    fun setInterval(seconds: Int)
    fun addBots(count: Int)
    fun endLesson(): LessonSnapshot
    fun newLesson()
    fun connectionHelp(): List<String>
    fun joinLink(): String
}
