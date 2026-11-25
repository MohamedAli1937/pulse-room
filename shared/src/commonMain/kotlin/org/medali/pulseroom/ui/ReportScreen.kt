package org.medali.pulseroom.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import engine.LessonSnapshot
import engine.Level
import engine.Status
import engine.buildTimeline
import engine.formatDuration
import engine.lessonStats
import kotlin.math.roundToInt

private val statusColors = mapOf(
    Status.GOT_IT to Color(0xFF4CAF50),
    Status.UNSURE to Color(0xFFFFC107),
    Status.LOST to Color(0xFFE53935),
    Status.NEUTRAL to Color(0xFFBDBDBD),
)
private val attendanceColor = Color(0xFF1E88E5)

private fun levelColor(level: Level) = when (level) {
    Level.ATTENTION -> Color(0xFFE53935)
    Level.INFO -> Color(0xFFFFA000)
    Level.GOOD -> Color(0xFF43A047)
}

private fun DrawScope.drawBoundaries(sizes: List<Int>, w: Float) {
    var index = 0
    sizes.forEach { n ->
        index += n
        drawLine(Color.Black, Offset(index * w, 0f), Offset(index * w, size.height), 2f)
    }
}

@Composable
private fun TopicLabels(labels: List<Pair<String, Int>>) {
    Row(Modifier.fillMaxWidth()) {
        labels.forEach { (name, buckets) ->
            Text(
                name,
                Modifier.weight(buckets.coerceAtLeast(1).toFloat()),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportScreen(report: LessonSnapshot, onNewLesson: () -> Unit, onClose: () -> Unit) {
    val now = report.topics.lastOrNull()?.endedAt ?: 0L
    val totalMs = report.topics.sumOf { (it.endedAt ?: now) - it.startedAt }
    val bucketMs = maxOf(1_000L, totalMs / 60)
    val timelines = report.topics.map {
        buildTimeline(it, report.participants, report.events, now, bucketMs, report.presence)
    }
    val stats = lessonStats(report.topics, report.participants, report.events, report.presence, now, bucketMs)
    val sizes = timelines.map { it.size }
    val labels = report.topics.map { it.name }.zip(sizes)
    val all = timelines.flatten()
    val a = stats.attendance
    val simulated = report.participants.count { it.startsWith("bot-") }
    val order = listOf(Status.GOT_IT, Status.UNSURE, Status.LOST, Status.NEUTRAL)

    Column(
        Modifier.padding(24.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Lesson report", style = MaterialTheme.typography.headlineMedium)
        Text(
            "${stats.students} students, ${formatDuration(stats.durationSec)}, ${report.topics.size} topics" +
                if (simulated > 0) " (includes $simulated simulated students, demo)" else ""
        )

        Text("What to look at", style = MaterialTheme.typography.titleMedium)
        stats.insights.take(8).forEach { ins ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("●", color = levelColor(ins.level))
                Text(ins.text, Modifier.weight(1f))
            }
        }

        Text("Attendance", style = MaterialTheme.typography.titleMedium)
        Text("Peak ${a.peakPresent} students at ${formatDuration(a.peakAtSec)}, average ${a.avgPresent}.")
        Text(
            "${a.stayedWholeLesson} stayed the whole lesson, ${a.arrivedLate} arrived late, " +
                "${a.leftEarly} left early, ${a.rejoined} left and came back."
        )
        Canvas(Modifier.fillMaxWidth().height(90.dp)) {
            if (all.isEmpty()) return@Canvas
            val w = size.width / all.size
            val peak = a.peakPresent.coerceAtLeast(1)
            all.forEachIndexed { i, b ->
                val h = size.height * b.counts.values.sum() / peak
                drawRect(attendanceColor, Offset(i * w, size.height - h), Size(w + 1f, h))
            }
            drawBoundaries(sizes, w)
        }
        TopicLabels(labels)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("0:00")
            Text(formatDuration(stats.durationSec))
        }

        Text("Understanding", style = MaterialTheme.typography.titleMedium)
        Text("Based on what students chose to report. Silent students appear as No response.")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            listOf(Status.GOT_IT to "Got it", Status.UNSURE to "Unsure", Status.LOST to "Lost", Status.NEUTRAL to "No response")
                .forEach { (s, label) -> Text("■ $label", color = statusColors.getValue(s)) }
        }
        Canvas(Modifier.fillMaxWidth().height(200.dp)) {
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
            drawBoundaries(sizes, w)
        }
        TopicLabels(labels)

        Text("Per topic", style = MaterialTheme.typography.titleMedium)
        stats.topics.forEach { s ->
            Text("${s.topicName} (${formatDuration(s.durationSec)})", style = MaterialTheme.typography.titleSmall)
            Text(
                "Present: about ${s.avgPresent.roundToInt()} on average (${s.present} at some point). " +
                    "Responded: ${s.responded} of ${s.present}" +
                    if (s.lowResponse) ". Low response, read with caution." else "."
            )
            Text(
                "Lost or Unsure ${s.confusionPct}% of the time. Peak Lost: ${s.peakLost}" +
                    (if (s.peakLost > 0) " at ${formatDuration(s.peakLostAtSec)}" else "") +
                    ". Recovered: ${s.recovered} of ${s.everLost}" +
                    (s.medianRecoverySec?.let { ", typically after ${formatDuration(it)}" } ?: "") + "."
            )
            if (s.durationSec < 60) Text("Short topic: based on very few responses.")
            LinearProgressIndicator(progress = { s.confusionPct / 100f }, modifier = Modifier.fillMaxWidth())
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onNewLesson) { Text("Start new lesson") }
            OutlinedButton(onClick = onClose) { Text("Back to home") }
        }
    }
}
