package engine

sealed interface SetStatusResult {
    data class Accepted(val nextAllowedAtMs: Long) : SetStatusResult
    data class TooSoon(val retryAfterMs: Long) : SetStatusResult
    data object NoActiveTopic : SetStatusResult
    data object UnknownParticipant : SetStatusResult
}

class Room(
    val code: String,
    var cooldownMs: Long = 30_000,
    var firstDelayMs: Long = 20_000,
) {
    private val nextAllowedAt = mutableMapOf<String, Long>()
    private val topicList = mutableListOf<Topic>()
    private val eventList = mutableListOf<StatusEvent>()

    private val presence = mutableMapOf<String, MutableList<Interval>>()
    val presenceIntervals: Map<String, List<Interval>> get() = presence.mapValues { it.value.toList() }
    val activeParticipantIds: Set<String> get() = presence.filterValues { it.last().to == null }.keys

    fun join(participantId: String, nowMs: Long) {
        val list = presence[participantId]
        if (list == null) {
            presence[participantId] = mutableListOf(Interval(nowMs))
            nextAllowedAt[participantId] = nowMs + firstDelayMs
        } else if (list.last().to != null) {
            list += Interval(nowMs)
        }
    }

    fun leave(participantId: String, nowMs: Long) {
        val list = presence[participantId] ?: return
        val last = list.last()
        if (last.to == null) list[list.lastIndex] = last.copy(to = nowMs)
    }

    val topics: List<Topic> get() = topicList.toList()
    val events: List<StatusEvent> get() = eventList.toList()
    val participantIds: Set<String> get() = nextAllowedAt.keys.toSet()
    val currentTopic: Topic? get() = topicList.lastOrNull()?.takeIf { it.endedAt == null }

    fun startTopic(name: String, nowMs: Long): Topic {
        endTopic(nowMs)
        val topic = Topic(id = "t${topicList.size + 1}", name = name, startedAt = nowMs, endedAt = null)
        topicList += topic
        nextAllowedAt.keys.toList().forEach { nextAllowedAt[it] = nowMs + firstDelayMs }
        return topic
    }

    fun endTopic(nowMs: Long) {
        val current = currentTopic ?: return
        topicList[topicList.lastIndex] = current.copy(endedAt = nowMs)
    }

    fun setStatus(participantId: String, status: Status, nowMs: Long): SetStatusResult {
        val allowedAt = nextAllowedAt[participantId] ?: return SetStatusResult.UnknownParticipant
        val topic = currentTopic ?: return SetStatusResult.NoActiveTopic
        if (nowMs < allowedAt) return SetStatusResult.TooSoon(allowedAt - nowMs)
        eventList += StatusEvent(participantId, topic.id, status, nowMs)
        val next = nowMs + cooldownMs
        nextAllowedAt[participantId] = next
        return SetStatusResult.Accepted(next)
    }

    fun currentCounts(): Map<Status, Int> {
        val topic = currentTopic
        val counts = Status.entries.associateWith { 0 }.toMutableMap()
        for (p in activeParticipantIds) {
            val s = if (topic == null) Status.NEUTRAL else
                eventList.lastOrNull { it.participantId == p && it.topicId == topic.id }?.status ?: Status.NEUTRAL
            counts[s] = counts.getValue(s) + 1
        }
        return counts
    }
}
