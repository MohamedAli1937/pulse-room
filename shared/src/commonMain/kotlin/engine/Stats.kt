package engine

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.roundToInt

fun formatDuration(totalSec: Int): String {
    val s = totalSec.coerceAtLeast(0)
    return "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
}

@Serializable
enum class Level { ATTENTION, INFO, GOOD }

@Serializable
data class Insight(val level: Level, val text: String)

@Serializable
data class TopicStats(
    val topicId: String,
    val topicName: String,
    val startSec: Int,
    val durationSec: Int,
    val present: Int,
    val avgPresent: Double,
    val responded: Int,
    val confusionPct: Int,
    val peakLost: Int,
    val peakLostAtSec: Int,
    val everLost: Int,
    val recovered: Int,
    val medianRecoverySec: Int?,
) {
    val lowResponse: Boolean get() = present > 0 && responded * 2 < present
}

@Serializable
data class AttendanceStats(
    val peakPresent: Int,
    val peakAtSec: Int,
    val avgPresent: Double,
    val arrivedLate: Int,
    val leftEarly: Int,
    val rejoined: Int,
    val stayedWholeLesson: Int,
)

@Serializable
data class LessonStats(
    val students: Int,
    val durationSec: Int,
    val topics: List<TopicStats>,
    val attendance: AttendanceStats,
    val hardest: TopicStats?,
    val easiest: TopicStats?,
    val neverResponded: Int,
    val lostInMultipleTopics: Int,
    val insights: List<Insight>,
)

private val prettyJson = Json { prettyPrint = true }

fun LessonStats.toJson(): String = prettyJson.encodeToString(LessonStats.serializer(), this)

private fun overlaps(intervals: List<Interval>, from: Long, to: Long): Boolean =
    intervals.any { it.from <= to && (it.to ?: Long.MAX_VALUE) >= from }

private fun students(n: Int) = if (n == 1) "1 student" else "$n students"

fun topicStats(
    topic: Topic,
    participants: Set<String>,
    events: List<StatusEvent>,
    presence: Map<String, List<Interval>>,
    buckets: List<Bucket>,
    nowMs: Long,
    lessonStartMs: Long,
    bucketMs: Long,
): TopicStats {
    val end = topic.endedAt ?: nowMs
    val durationMs = end - topic.startedAt
    val present = participants.count { p ->
        val intervals = presence[p]
        intervals == null || overlaps(intervals, topic.startedAt, end)
    }
    val cells = buckets.sumOf { it.counts.values.sum() }
    val neutralCells = buckets.sumOf { it.counts[Status.NEUTRAL] ?: 0 }
    val answered = cells - neutralCells
    val confused = buckets.sumOf { (it.counts[Status.LOST] ?: 0) + (it.counts[Status.UNSURE] ?: 0) }
    val peak = buckets.maxByOrNull { it.counts[Status.LOST] ?: 0 }
    val peakLost = peak?.counts?.get(Status.LOST) ?: 0
    val peakAtMs = if (peak == null) 0L else minOf(durationMs, peak.startMs + bucketMs - topic.startedAt)

    val byStudent = events
        .filter { it.topicId == topic.id && it.status != Status.NEUTRAL }
        .groupBy { it.participantId }
        .mapValues { (_, list) -> list.sortedBy { it.at } }
    val lostStudents = byStudent.filter { (_, list) -> list.any { it.status == Status.LOST } }
    val recoveryMs = lostStudents.mapNotNull { (_, list) ->
        val firstLost = list.first { it.status == Status.LOST }
        list.firstOrNull { it.at > firstLost.at && it.status == Status.GOT_IT }?.let { it.at - firstLost.at }
    }
    val median = recoveryMs.sorted().let { sorted -> if (sorted.isEmpty()) null else sorted[sorted.size / 2] }
    val avg = if (buckets.isEmpty()) 0.0 else cells.toDouble() / buckets.size

    return TopicStats(
        topicId = topic.id,
        topicName = topic.name,
        startSec = ((topic.startedAt - lessonStartMs) / 1000).toInt(),
        durationSec = (durationMs / 1000).toInt(),
        present = present,
        avgPresent = (avg * 10).roundToInt() / 10.0,
        responded = byStudent.size,
        confusionPct = if (answered == 0) 0 else confused * 100 / answered,
        peakLost = peakLost,
        peakLostAtSec = (peakAtMs / 1000).toInt(),
        everLost = lostStudents.size,
        recovered = recoveryMs.size,
        medianRecoverySec = median?.let { (it / 1000).toInt() },
    )
}

fun attendanceStats(
    participants: Set<String>,
    presence: Map<String, List<Interval>>,
    timelines: List<List<Bucket>>,
    lessonStartMs: Long,
    lessonEndMs: Long,
    bucketMs: Long,
): AttendanceStats {
    val duration = (lessonEndMs - lessonStartMs).coerceAtLeast(1)
    val margin = maxOf(60_000L, duration / 10)
    val all = timelines.flatten()
    val peakBucket = all.maxByOrNull { it.counts.values.sum() }
    val avg = if (all.isEmpty()) 0.0 else all.sumOf { it.counts.values.sum() }.toDouble() / all.size

    var late = 0
    var early = 0
    var rejoined = 0
    var whole = 0
    for (p in participants) {
        val intervals = presence[p].orEmpty()
        if (intervals.isEmpty()) continue
        val isLate = intervals.minOf { it.from } > lessonStartMs + margin
        val lastTo = intervals.last().to
        val isEarly = lastTo != null && lastTo < lessonEndMs - margin
        val returned = intervals.size > 1
        if (isLate) late++
        if (isEarly) early++
        if (returned) rejoined++
        if (!isLate && !isEarly && !returned) whole++
    }
    return AttendanceStats(
        peakPresent = peakBucket?.counts?.values?.sum() ?: 0,
        peakAtSec = if (peakBucket == null) 0 else ((peakBucket.startMs + bucketMs - lessonStartMs) / 1000).toInt(),
        avgPresent = (avg * 10).roundToInt() / 10.0,
        arrivedLate = late,
        leftEarly = early,
        rejoined = rejoined,
        stayedWholeLesson = whole,
    )
}

private fun buildInsights(
    topics: List<TopicStats>,
    attendance: AttendanceStats,
    hardest: TopicStats?,
    neverResponded: Int,
    lostInMultipleTopics: Int,
): List<Insight> {
    val out = mutableListOf<Insight>()

    if (hardest == null) {
        out += Insight(Level.GOOD, "No topic showed confusion.")
    } else {
        val level = if (hardest.confusionPct >= 50) Level.ATTENTION else Level.INFO
        val where = when {
            hardest.durationSec <= 0 -> ""
            hardest.peakLostAtSec * 3 < hardest.durationSec -> ", early in the topic"
            hardest.peakLostAtSec * 3 > hardest.durationSec * 2 -> ", late in the topic"
            else -> ", in the middle of the topic"
        }
        out += Insight(
            level,
            "\"${hardest.topicName}\" was the hardest topic: responding students were Lost or Unsure " +
                "${hardest.confusionPct}% of the time. The most students Lost at once (${hardest.peakLost}) " +
                "was at ${formatDuration(hardest.peakLostAtSec)}$where.",
        )
    }

    topics.filter { it.everLost >= 3 }.forEach { t ->
        if (t.recovered * 2 < t.everLost) {
            out += Insight(Level.ATTENTION, "In \"${t.topicName}\", only ${t.recovered} of ${t.everLost} students who got Lost later said Got it.")
        } else {
            val typical = t.medianRecoverySec?.let { ", typically after ${formatDuration(it)}" } ?: ""
            out += Insight(Level.GOOD, "In \"${t.topicName}\", ${t.recovered} of ${t.everLost} students who got Lost later said Got it$typical.")
        }
    }

    topics.filter { it.lowResponse }.forEach {
        out += Insight(Level.INFO, "Only ${it.responded} of ${it.present} students responded in \"${it.topicName}\", so read its results with caution.")
    }

    if (attendance.arrivedLate > 0) {
        out += Insight(Level.INFO, "${students(attendance.arrivedLate)} arrived late and may have missed earlier topics.")
    }
    if (attendance.leftEarly > 0) {
        out += Insight(Level.INFO, "${students(attendance.leftEarly)} left before the end of the lesson.")
    }
    topics.filter { attendance.peakPresent > 0 && it.avgPresent < attendance.peakPresent * 0.8 }.forEach {
        out += Insight(Level.INFO, "Attendance during \"${it.topicName}\" averaged ${it.avgPresent.roundToInt()} students, below the lesson peak of ${attendance.peakPresent}.")
    }
    if (lostInMultipleTopics > 0) {
        out += Insight(Level.INFO, "${students(lostInMultipleTopics)} got Lost in two or more topics and may need follow-up.")
    }
    if (neverResponded > 0) {
        out += Insight(Level.INFO, "${students(neverResponded)} never responded.")
    }
    return out.sortedBy { it.level.ordinal }
}

fun lessonStats(
    topics: List<Topic>,
    participants: Set<String>,
    events: List<StatusEvent>,
    presence: Map<String, List<Interval>>,
    nowMs: Long,
    bucketMs: Long = 15_000,
): LessonStats {
    val lessonStart = topics.firstOrNull()?.startedAt ?: nowMs
    val lessonEnd = topics.lastOrNull()?.let { it.endedAt ?: nowMs } ?: nowMs
    val timelines = topics.map { buildTimeline(it, participants, events, nowMs, bucketMs, presence) }
    val perTopic = topics.zip(timelines).map { (t, b) ->
        topicStats(t, participants, events, presence, b, nowMs, lessonStart, bucketMs)
    }
    val attendance = attendanceStats(participants, presence, timelines, lessonStart, lessonEnd, bucketMs)

    val countable = perTopic.filter { it.present > 0 && it.durationSec > 0 }
    val order = compareBy<TopicStats>({ it.confusionPct }, { it.peakLost })
    val hardest = countable.maxWithOrNull(order)?.takeIf { it.confusionPct > 0 }
    val easiest = (if (countable.size > 1) countable.minWithOrNull(order) else null)
        ?.takeIf { hardest == null || it.topicId != hardest.topicId }

    val responders = events.filter { it.status != Status.NEUTRAL }.map { it.participantId }.toSet()
    val neverResponded = participants.count { it !in responders }
    val lostTopics = events.filter { it.status == Status.LOST }
        .groupBy { it.participantId }
        .mapValues { (_, list) -> list.map { it.topicId }.toSet().size }
    val lostMulti = lostTopics.count { it.value >= 2 }

    return LessonStats(
        students = participants.size,
        durationSec = ((lessonEnd - lessonStart) / 1000).toInt(),
        topics = perTopic,
        attendance = attendance,
        hardest = hardest,
        easiest = easiest,
        neverResponded = neverResponded,
        lostInMultipleTopics = lostMulti,
        insights = buildInsights(perTopic, attendance, hardest, neverResponded, lostMulti),
    )
}
