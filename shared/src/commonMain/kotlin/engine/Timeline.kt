package engine

import kotlinx.serialization.Serializable

@Serializable
enum class Status { NEUTRAL, GOT_IT, UNSURE, LOST }

data class Topic(val id: String, val name: String, val startedAt: Long, val endedAt: Long?)

data class StatusEvent(
    val participantId: String,
    val topicId: String,
    val status: Status,
    val at: Long,
)

data class Bucket(val startMs: Long, val counts: Map<Status, Int>)

fun buildTimeline(
    topic: Topic,
    participants: Set<String>,
    events: List<StatusEvent>,
    nowMs: Long,
    bucketMs: Long = 15_000,
    joinedAt: Map<String, Long> = emptyMap(),
    leftAt: Map<String, Long> = emptyMap(),
): List<Bucket> {
    val end = topic.endedAt ?: nowMs
    val byParticipant = events
        .filter { it.topicId == topic.id }
        .groupBy { it.participantId }
        .mapValues { (_, list) -> list.sortedBy { it.at } }

    val buckets = mutableListOf<Bucket>()
    var start = topic.startedAt
    while (start < end) {
        val sampleAt = minOf(start + bucketMs, end)
        val counts = Status.entries.associateWith { 0 }.toMutableMap()
        for (p in participants) {
            if ((joinedAt[p] ?: Long.MIN_VALUE) > sampleAt) continue
            if ((leftAt[p] ?: Long.MAX_VALUE) < sampleAt) continue
            val status = byParticipant[p]?.lastOrNull { it.at <= sampleAt }?.status ?: Status.NEUTRAL
            counts[status] = counts.getValue(status) + 1
        }
        buckets += Bucket(start, counts)
        start += bucketMs
    }
    return buckets
}