package engine

data class TopicStats(
    val topic: Topic,
    val durationMs: Long,
    val present: Int,
    val responded: Int,
    val confusionPct: Int,
    val peakLost: Int,
    val peakLostAtMs: Long,
    val everLost: Int,
    val recovered: Int,
) {
    val lowResponse: Boolean get() = present > 0 && responded * 2 < present
}

data class LessonStats(
    val topics: List<TopicStats>,
    val students: Int,
    val neverResponded: Int,
    val lostInMultipleTopics: Int,
    val hardest: TopicStats?,
    val easiest: TopicStats?,
)

fun topicStats(
    topic: Topic,
    participants: Set<String>,
    events: List<StatusEvent>,
    nowMs: Long,
    joinedAt: Map<String, Long>,
    leftAt: Map<String, Long>,
    bucketMs: Long = 15_000,
): TopicStats {
    val end = topic.endedAt ?: nowMs
    val present = participants.count { p ->
        (joinedAt[p] ?: Long.MIN_VALUE) <= end && (leftAt[p] ?: Long.MAX_VALUE) >= topic.startedAt
    }
    val buckets = buildTimeline(topic, participants, events, nowMs, bucketMs, joinedAt, leftAt)
    val cells = buckets.sumOf { it.counts.values.sum() }
    val neutralCells = buckets.sumOf { it.counts[Status.NEUTRAL] ?: 0 }
    val answered = cells - neutralCells
    val confused = buckets.sumOf { (it.counts[Status.LOST] ?: 0) + (it.counts[Status.UNSURE] ?: 0) }
    val peak = buckets.maxByOrNull { it.counts[Status.LOST] ?: 0 }
    val duration = end - topic.startedAt

    val byStudent = events
        .filter { it.topicId == topic.id && it.status != Status.NEUTRAL }
        .groupBy { it.participantId }
        .mapValues { (_, list) -> list.sortedBy { it.at } }
    val lostStudents = byStudent.filter { (_, list) -> list.any { it.status == Status.LOST } }
    val recovered = lostStudents.count { (_, list) ->
        val firstLost = list.indexOfFirst { it.status == Status.LOST }
        list.drop(firstLost + 1).any { it.status == Status.GOT_IT }
    }

    return TopicStats(
        topic = topic,
        durationMs = duration,
        present = present,
        responded = byStudent.size,
        confusionPct = if (answered == 0) 0 else confused * 100 / answered,
        peakLost = peak?.counts?.get(Status.LOST) ?: 0,
        peakLostAtMs = if (peak == null) 0L else minOf(duration, peak.startMs + bucketMs - topic.startedAt),
        everLost = lostStudents.size,
        recovered = recovered,
    )
}

fun lessonStats(
    topics: List<Topic>,
    participants: Set<String>,
    events: List<StatusEvent>,
    nowMs: Long,
    joinedAt: Map<String, Long>,
    leftAt: Map<String, Long>,
    bucketMs: Long = 15_000,
): LessonStats {
    val perTopic = topics.map { topicStats(it, participants, events, nowMs, joinedAt, leftAt, bucketMs) }
    val countable = perTopic.filter { it.present > 0 && it.durationMs > 0 }
    val order = compareBy<TopicStats>({ it.confusionPct }, { it.peakLost })
    val hardest = countable.maxWithOrNull(order)?.takeIf { it.confusionPct > 0 }
    val easiest = if (countable.size > 1) countable.minWithOrNull(order) else null

    val responders = events.filter { it.status != Status.NEUTRAL }.map { it.participantId }.toSet()
    val lostTopics = events.filter { it.status == Status.LOST }
        .groupBy { it.participantId }
        .mapValues { (_, list) -> list.map { it.topicId }.toSet().size }

    return LessonStats(
        topics = perTopic,
        students = participants.size,
        neverResponded = participants.count { it !in responders },
        lostInMultipleTopics = lostTopics.count { it.value >= 2 },
        hardest = hardest,
        easiest = easiest,
    )
}
