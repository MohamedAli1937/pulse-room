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

private val statusColors = mapOf(
    Status.GOT_IT to Color(0xFF4CAF50),
    Status.UNSURE to Color(0xFFFFC107),
    Status.LOST to Color(0xFFE53935),
    Status.NEUTRAL to Color(0xFFBDBDBD),
)

@Composable
fun ReportScreen(report: LessonSnapshot, onBack: () -> Unit) {
    val now = System.currentTimeMillis()
    val totalMs = report.topics.sumOf { (it.endedAt ?: now) - it.startedAt }
    val bucketMs = maxOf(1_000L, totalMs / 60)
    val perTopic = report.topics.map { t ->
        t to buildTimeline(t, report.participants, report.events, now, bucketMs)
    }
    val students = report.participants.size.coerceAtLeast(1)
    val order = listOf(Status.GOT_IT, Status.UNSURE, Status.LOST, Status.NEUTRAL)

    Column(
        Modifier.padding(24.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Lesson report", style = MaterialTheme.typography.headlineMedium)
        Text("${report.participants.size} students, ${report.topics.size} topics")

        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            listOf(Status.GOT_IT to "Got it", Status.UNSURE to "Unsure", Status.LOST to "Lost", Status.NEUTRAL to "No response")
                .forEach { (s, label) -> Text("■ $label", color = statusColors.getValue(s)) }
        }

        val all = perTopic.flatMap { it.second }
        Canvas(Modifier.fillMaxWidth().height(220.dp)) {
            if (all.isEmpty()) return@Canvas
            val w = size.width / all.size
            all.forEachIndexed { i, bucket ->
                var y = size.height
                order.forEach { s ->
                    val h = size.height * (bucket.counts[s] ?: 0) / students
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
        perTopic.forEach { (topic, buckets) ->
            if (buckets.isEmpty()) return@forEach
            val cells = (buckets.size * students).toFloat()
            val confusion = buckets.sumOf { (it.counts[Status.LOST] ?: 0) + (it.counts[Status.UNSURE] ?: 0) } / cells * 100
            val silent = buckets.sumOf { it.counts[Status.NEUTRAL] ?: 0 } / cells * 100
            val peakLost = buckets.maxOf { it.counts[Status.LOST] ?: 0 }
            Text("${topic.name}: confusion ${confusion.toInt()}%, peak Lost $peakLost of ${report.participants.size}, no response ${silent.toInt()}%")
        }
        Button(onClick = onBack) { Text("Back") }
    }
}