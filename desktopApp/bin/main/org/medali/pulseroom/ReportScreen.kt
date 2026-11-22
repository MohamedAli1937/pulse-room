package org.medali.pulseroom

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import engine.Status
import engine.buildTimeline
import engine.lessonStats

private val statusColors = mapOf(
    Status.GOT_IT to Color(0xFF4CAF50),
    Status.UNSURE to Color(0xFFFFC107),
    Status.LOST to Color(0xFFE53935),
    Status.NEUTRAL to Color(0xFFBDBDBD),
)

private fun mmss(ms: Long): String {
    val s = ms / 1000
    return "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
}

@Composable
fun ReportScreen(report: LessonSnapshot, onNewLesson: () -> Unit) {
    val now = System.currentTimeMillis()
    val totalMs = report.topics.sumOf { (it.endedAt ?: now) - it.startedAt }
    val bucketMs = maxOf(1_000L, totalMs / 60)
    val perTopic = report.topics.map { t ->
        t to buildTimeline(t, report.participants, report.events, now, bucketMs, report.joinedAt, report.leftAt)
    }
    val stats = lessonStats(
        report.topics, report.participants, report.events, now, report.joinedAt, report.leftAt, bucketMs,
    )
    val simulated = report.participants.count { it.startsWith("bot-") }
    val order = listOf(Status.GOT_IT, Status.UNSURE, Status.LOST, Status.NEUTRAL)

    Column(
        Modifier.padding(24.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Lesson report", style = MaterialTheme.typography.headlineMedium)
        Text(
            "${stats.students} students, ${report.topics.size} topics" +
                if (simulated > 0) " (includes $simulated simulated students, demo)" else ""
        )

        val hard = stats.hardest
        if (hard != null) {
            Text(
                "Hardest topic: ${hard.topic.name}",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                "${hard.confusionPct}% of responses were Lost or Unsure. " +
                    "At most ${hard.peakLost} students were Lost at once, around ${mmss(hard.peakLostAtMs)} into the topic."
            )
        } else {
            Text("No topic showed confusion.", style = MaterialTheme.typography.titleMedium)
        }
        stats.easiest?.let { Text("Best understood: ${it.topic.name} (${it.confusionPct}% Lost or Unsure)") }
        Text(
            "${stats.neverResponded} students never responded. " +
                "${stats.lostInMultipleTopics} students were Lost in 2 or more topics."
        )

        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            listOf(Status.GOT_IT to "Got it", Status.UNSURE to "Unsure", Status.LOST to "Lost", Status.NEUTRAL to "No response")
                .forEach { (s, label) -> Text("■ $label", color = statusColors.getValue(s)) }
        }

        val all = perTopic.flatMap { it.second }
        Canvas(Modifier.fillMaxWidth().height(220.dp)) {
            if (all.isEmpty()) return@Canvas
            val w = size.width / all.size
            all.forEachIndexed { i, bucket ->
                val total = bucket.counts.values.sum().coerceAtLeast(1)
                var y = size.height
                order.forEach { s ->
                    val h = size.height * (bucket.counts[s] ?: 0) / total
                    y -= h
                    drawRect(statusColors.getValue(s), Offset(i * w, y), Size(w + 1f, h))
                }
            }
            var index = 0
            perTopic.forEach { (_, buckets) ->
                index += buckets.size
                drawLine(Color.Black, Offset(index * w, 0f), Offset(index * w, size.height), 2f)
            }
        }
        Row(Modifier.fillMaxWidth()) {
            perTopic.forEach { (topic, buckets) ->
                Text(
                    topic.name,
                    Modifier.weight(buckets.size.coerceAtLeast(1).toFloat()),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Text("Per topic", style = MaterialTheme.typography.titleMedium)
        stats.topics.forEach { s ->
            Text("${s.topic.name} (${mmss(s.durationMs)})", style = MaterialTheme.typography.titleSmall)
            Text(
                "Present: ${s.present}, responded: ${s.responded}" +
                    if (s.lowResponse) " (low response, read with caution)" else ""
            )
            Text(
                "Lost or Unsure: ${s.confusionPct}% of responses. " +
                    "Peak Lost: ${s.peakLost}" + (if (s.peakLost > 0) " at ${mmss(s.peakLostAtMs)}" else "") +
                    ". Recovered: ${s.recovered} of ${s.everLost} who were Lost."
            )
            LinearProgressIndicator(progress = { s.confusionPct / 100f }, modifier = Modifier.fillMaxWidth())
        }
        Button(onClick = onNewLesson) { Text("Start new lesson") }
    }
}
