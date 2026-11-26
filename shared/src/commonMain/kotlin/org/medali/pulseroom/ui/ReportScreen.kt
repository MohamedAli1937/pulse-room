package org.medali.pulseroom.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import engine.Bucket
import engine.Level
import engine.LessonSnapshot
import engine.Status
import engine.buildTimeline
import engine.formatDuration
import engine.lessonStats
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportScreen(report: LessonSnapshot, onNewLesson: () -> Unit, onClose: () -> Unit) {
    val now = report.topics.lastOrNull()?.endedAt ?: 0L
    val totalMs = report.topics.sumOf { (it.endedAt ?: now) - it.startedAt }
    val bucketMs = maxOf(1_000L, totalMs / 60)
    val timelines = remember(report) {
        report.topics.map { buildTimeline(it, report.participants, report.events, now, bucketMs, report.presence) }
    }
    val stats = remember(report) {
        lessonStats(report.topics, report.participants, report.events, report.presence, now, bucketMs)
    }
    val palette = LocalStatusPalette.current
    val accent = MaterialTheme.colorScheme.primary
    val all = timelines.flatten()
    val sizes = timelines.map { it.size }
    val a = stats.attendance
    val simulated = report.participants.count { it.startsWith("bot-") }

    val cells = all.sumOf { it.counts.values.sum() }
    val neutral = all.sumOf { it.counts[Status.NEUTRAL] ?: 0 }
    val confusedCells = all.sumOf { (it.counts[Status.LOST] ?: 0) + (it.counts[Status.UNSURE] ?: 0) }
    val overallConfusion = if (cells - neutral <= 0) 0 else confusedCells * 100 / (cells - neutral)
    val everLost = stats.topics.sumOf { it.everLost }
    val recovered = stats.topics.sumOf { it.recovered }
    val recoveryPct = if (everLost == 0) null else recovered * 100 / everLost

    val hardest = stats.hardest
    val hardestIndex = stats.topics.indexOfFirst { it.topicId == hardest?.topicId }.takeIf { it >= 0 }
    val highlight = hardestIndex?.let { h ->
        val start = sizes.take(h).sum()
        start until (start + sizes[h])
    }
    val peakIndex = hardestIndex?.let { h ->
        val start = sizes.take(h).sum()
        val local = timelines[h].indices.maxByOrNull { timelines[h][it].counts[Status.LOST] ?: 0 } ?: 0
        start + local
    }

    Centered(1000.dp) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val wide = maxWidth > 700.dp
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Lesson report", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    if (simulated > 0) Pill("Demo: $simulated simulated", palette.unsure)
                }

                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    maxItemsInEachRow = if (wide) 4 else 2,
                ) {
                    KpiTile("${stats.students}", "Students", Modifier.weight(1f))
                    KpiTile(formatDuration(stats.durationSec), "Duration", Modifier.weight(1f))
                    KpiTile("$overallConfusion%", "Lost or unsure", Modifier.weight(1f), highlight = true)
                    KpiTile(recoveryPct?.let { "$it%" } ?: "–", "Recovered", Modifier.weight(1f))
                }

                PulseCard {
                    if (hardest != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            DonutPercent(hardest.confusionPct, palette.lost)
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Hardest topic", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(hardest.topicName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                Text("Peak: ${hardest.peakLost} lost at ${formatDuration(hardest.peakLostAtSec)}")
                            }
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(14.dp).clip(CircleShape).background(palette.gotIt))
                            Text("No topic showed confusion", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }

                PulseCard("Class over time") {
                    StatusLegend()
                    Text("Students present", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    AttendanceChart(all, sizes, a.peakPresent, accent)
                    Text("Understanding", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    MoodChart(all, sizes, palette, highlight, peakIndex)
                    TopicLabels(report.topics.map { it.name }, sizes)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("0:00", style = MaterialTheme.typography.labelSmall)
                        Text(formatDuration(stats.durationSec), style = MaterialTheme.typography.labelSmall)
                    }
                }

                PulseCard("Topics") {
                    stats.topics.forEachIndexed { i, s ->
                        val counts = Status.entries.associateWith { st -> timelines[i].sumOf { it.counts[st] ?: 0 } }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    s.topicName, Modifier.weight(1f),
                                    style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                                if (hardest?.topicId == s.topicId) Pill("Hardest", palette.lost)
                                Text("${s.confusionPct}%", fontWeight = FontWeight.Bold)
                            }
                            MoodBar(counts, height = 14.dp)
                            Text(
                                "peak ${s.peakLost} lost · ${s.recovered}/${s.everLost} recovered · " +
                                    "${s.responded}/${s.present} answered" + if (s.lowResponse) " · low response" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                PulseCard("Attendance") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill("${a.stayedWholeLesson} stayed all lesson", palette.gotIt)
                        if (a.arrivedLate > 0) Pill("${a.arrivedLate} late", palette.unsure)
                        if (a.leftEarly > 0) Pill("${a.leftEarly} left early", palette.lost)
                        if (a.rejoined > 0) Pill("${a.rejoined} came back", accent)
                    }
                    Text(
                        "Peak ${a.peakPresent} present · average ${a.avgPresent}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (stats.insights.isNotEmpty()) {
                    var showAll by remember { mutableStateOf(false) }
                    PulseCard("Notes") {
                        (if (showAll) stats.insights else stats.insights.take(3)).forEach { ins ->
                            val c = when (ins.level) {
                                Level.ATTENTION -> palette.lost
                                Level.INFO -> palette.unsure
                                Level.GOOD -> palette.gotIt
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(Modifier.padding(top = 6.dp).size(10.dp).clip(CircleShape).background(c))
                                Text(ins.text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        if (stats.insights.size > 3) {
                            TextButton(onClick = { showAll = !showAll }) {
                                Text(if (showAll) "Show less" else "Show all ${stats.insights.size}")
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onNewLesson) { Text("Start new lesson") }
                    OutlinedButton(onClick = onClose) { Text("Back to home") }
                }
            }
        }
    }
}

private fun DrawScope.drawBoundaries(sizes: List<Int>, w: Float, color: Color) {
    var index = 0
    sizes.dropLast(1).forEach { n ->
        index += n
        drawLine(
            color, Offset(index * w, 0f), Offset(index * w, size.height), 2f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)),
        )
    }
}

@Composable
private fun AttendanceChart(all: List<Bucket>, sizes: List<Int>, peak: Int, color: Color) {
    val track = MaterialTheme.colorScheme.surfaceVariant
    val divider = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
    Canvas(
        Modifier.fillMaxWidth().height(72.dp).clip(RoundedCornerShape(10.dp)).background(track.copy(alpha = 0.5f)),
    ) {
        if (all.isEmpty()) return@Canvas
        val w = size.width / all.size
        val top = peak.coerceAtLeast(1).toFloat()
        val area = Path()
        val line = Path()
        area.moveTo(0f, size.height)
        all.forEachIndexed { i, b ->
            val y = size.height - size.height * 0.9f * (b.counts.values.sum() / top)
            if (i == 0) line.moveTo(0f, y) else line.lineTo(i * w, y)
            area.lineTo(i * w, y)
            line.lineTo((i + 1) * w, y)
            area.lineTo((i + 1) * w, y)
        }
        area.lineTo(size.width, size.height)
        area.close()
        drawPath(area, color.copy(alpha = 0.25f))
        drawPath(line, color, style = Stroke(width = 3f))
        drawBoundaries(sizes, w, divider)
    }
}

@Composable
private fun MoodChart(
    all: List<Bucket>,
    sizes: List<Int>,
    palette: StatusPalette,
    highlight: IntRange?,
    peakIndex: Int?,
) {
    val divider = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
    val flag = MaterialTheme.colorScheme.onSurface
    Canvas(Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(10.dp))) {
        if (all.isEmpty()) return@Canvas
        val w = size.width / all.size
        all.forEachIndexed { i, b ->
            val total = b.counts.values.sum().coerceAtLeast(1)
            var y = size.height
            listOf(Status.GOT_IT, Status.UNSURE, Status.LOST, Status.NEUTRAL).forEach { s ->
                val h = size.height * (b.counts[s] ?: 0) / total
                y -= h
                drawRect(palette.of(s), Offset(i * w, y), Size(w + 1f, h))
            }
        }
        drawBoundaries(sizes, w, divider)
        highlight?.let { r ->
            drawRect(
                flag, Offset(r.first * w, 0f), Size((r.last - r.first + 1) * w, size.height),
                style = Stroke(width = 4f),
            )
        }
        peakIndex?.let { i ->
            val x = (i + 0.5f) * w
            val p = Path().apply {
                moveTo(x - 10f, 0f); lineTo(x + 10f, 0f); lineTo(x, 18f); close()
            }
            drawPath(p, flag)
        }
    }
}

@Composable
private fun TopicLabels(names: List<String>, sizes: List<Int>) {
    Row(Modifier.fillMaxWidth()) {
        names.zip(sizes).forEach { (name, n) ->
            Text(
                name, Modifier.weight(n.coerceAtLeast(1).toFloat()),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center,
            )
        }
    }
}
