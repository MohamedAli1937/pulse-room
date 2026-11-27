package org.medali.pulseroom.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import engine.Bucket
import engine.Level
import engine.LessonSnapshot
import engine.Status
import engine.exportBaseName
import engine.formatDate
import engine.formatDuration
import engine.formatTime
import engine.reportData
import engine.reportToHtml
import engine.reportToMarkdown

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportScreen(
    report: LessonSnapshot,
    onNewLesson: (() -> Unit)?,
    onClose: () -> Unit,
    closeLabel: String = "Back to home",
) {
    val data = remember(report) { reportData(report) }
    val stats = data.stats
    val timelines = data.timelines
    val overallConfusion = data.overallConfusion
    val recoveryPct = data.recoveryPct
    val palette = LocalStatusPalette.current
    val accent = MaterialTheme.colorScheme.primary
    val all = timelines.flatten()
    val sizes = timelines.map { it.size }
    val a = stats.attendance
    val exporter = LocalReportExporter.current
    var exportMessage by remember { mutableStateOf<String?>(null) }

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

    Centered(960.dp) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val wide = maxWidth > 700.dp
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(report.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            if (report.demo) Pill("Demo data", palette.unsure)
                        }
                        Text(
                            "${formatDate(report.startedAtMs)} · ${formatTime(report.startedAtMs)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        onNewLesson?.let {
                            Button(onClick = it, shape = MaterialTheme.shapes.small) { Text("Start new lesson") }
                        }
                        OutlinedButton(onClick = onClose, shape = MaterialTheme.shapes.small) { Text(closeLabel) }
                    }
                }

                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    maxItemsInEachRow = if (wide) 3 else 2,
                ) {
                    KpiTile("${stats.students}", "Students", Modifier.weight(1f))
                    KpiTile(formatDuration(stats.durationSec), "Duration", Modifier.weight(1f))
                    KpiTile("$overallConfusion%", "Lost or unsure", Modifier.weight(1f), highlight = true)
                    KpiTile(recoveryPct?.let { "$it%" } ?: "–", "Recovered", Modifier.weight(1f))
                    KpiTile("${stats.neverResponded}", "Never responded", Modifier.weight(1f))
                    KpiTile("${stats.lostInMultipleTopics}", "Lost in 2+ topics", Modifier.weight(1f))
                }

                if (stats.topics.isEmpty()) {
                    PulseCard {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(14.dp).clip(CircleShape).background(palette.gotIt))
                            Text("No topic showed confusion", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                } else {
                    val easiest = stats.easiest
                    FlowRow(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        maxItemsInEachRow = if (wide) 2 else 1,
                    ) {
                        stats.topics.forEach { t ->
                            val isHardest = hardest?.topicId == t.topicId
                            val isEasiest = easiest?.topicId == t.topicId && !isHardest
                            val ringColor = when {
                                isHardest -> palette.lost
                                t.confusionPct >= 25 -> palette.unsure
                                else -> palette.gotIt
                            }
                            val label = when {
                                isHardest -> "Hardest topic"
                                isEasiest -> "Easiest topic"
                                else -> "Topic"
                            }
                            PulseCard(modifier = Modifier.weight(1f)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                    DonutPercent(t.confusionPct, ringColor)
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (isHardest) palette.lost else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(t.topicName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            buildAnnotatedString {
                                                append("Peak: ")
                                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("${t.peakLost} lost") }
                                                append(" at ")
                                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(formatDuration(t.peakLostAtSec)) }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                PulseCard("Class over time") {
                    StatusLegend()
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Students present", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "peak ${a.peakPresent} · avg ${a.avgPresent}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    AttendanceChart(all, sizes, a.peakPresent, accent)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Understanding", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (hardest != null) {
                            Text(
                                "peak ${hardest.peakLost} lost at ${formatDuration(hardest.peakLostAtSec)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.lost,
                            )
                        }
                    }
                    MoodChart(all, sizes, palette, highlight, peakIndex)
                    TopicLabels(report.topics.map { it.name }, sizes, Modifier.padding(start = 42.dp))
                    Row(
                        Modifier.fillMaxWidth().padding(start = 42.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("0:00", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(formatDuration(stats.durationSec), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                PulseCard("Topics") {
                    stats.topics.forEachIndexed { i, s ->
                        if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                        val counts = Status.entries.associateWith { st -> timelines[i].sumOf { it.counts[st] ?: 0 } }
                        val total = counts.values.sum().coerceAtLeast(1)
                        val gotPct = (counts[Status.GOT_IT] ?: 0) * 100 / total
                        val unsurePct = (counts[Status.UNSURE] ?: 0) * 100 / total
                        val lostPct = (counts[Status.LOST] ?: 0) * 100 / total
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    s.topicName, Modifier.weight(1f),
                                    style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                                if (hardest?.topicId == s.topicId) Pill("Hardest", palette.lost)
                                Text("${s.confusionPct}% confused", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                            MoodBar(counts, height = 12.dp)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    buildAnnotatedString {
                                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = palette.gotIt)) { append("$gotPct%") }
                                        append(" got it · ")
                                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = palette.unsure)) { append("$unsurePct%") }
                                        append(" unsure · ")
                                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = palette.lost)) { append("$lostPct%") }
                                        append(" lost")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    buildAnnotatedString {
                                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("${s.responded}/${s.present}") }
                                        append(" answered")
                                        if (s.lowResponse) {
                                            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = palette.unsure)) { append(" · low") }
                                        }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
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
                        buildAnnotatedString {
                            append("Peak ")
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("${a.peakPresent} present") }
                            append(" · average ")
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("${a.avgPresent}") }
                        },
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

                QuickAnswersCard(stats)

                if (exporter != null) {
                    PulseCard("Export") {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    exportMessage = exporter.exportMarkdown(exportBaseName(report) + ".md", reportToMarkdown(report))
                                },
                                shape = MaterialTheme.shapes.small,
                            ) { Text("Markdown") }
                            Button(
                                onClick = {
                                    exportMessage = exporter.exportHtml(exportBaseName(report) + ".html", reportToHtml(report))
                                },
                                shape = MaterialTheme.shapes.small,
                            ) { Text("PDF / Print") }
                        }
                        exportMessage?.let {
                            Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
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
private fun YAxisLabels(labels: List<String>, height: androidx.compose.ui.unit.Dp) {
    Column(
        Modifier.width(36.dp).height(height),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.End,
    ) {
        labels.forEach {
            Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AttendanceChart(all: List<Bucket>, sizes: List<Int>, peak: Int, color: Color) {
    val track = MaterialTheme.colorScheme.surfaceVariant
    val divider = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
    val grid = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    val shape = MaterialTheme.shapes.small
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        YAxisLabels(listOf("${peak.coerceAtLeast(1)}", "0"), 72.dp)
        Canvas(
            Modifier.weight(1f).height(72.dp).clip(shape)
                .background(track.copy(alpha = 0.45f))
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), shape),
        ) {
            drawLine(grid, Offset(0f, size.height * 0.5f), Offset(size.width, size.height * 0.5f), 1f)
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
    val grid = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f)
    val flag = MaterialTheme.colorScheme.onSurface
    val shape = MaterialTheme.shapes.small
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        YAxisLabels(listOf("100%", "50%", "0%"), 150.dp)
        Canvas(
            Modifier.weight(1f).height(150.dp).clip(shape)
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), shape),
        ) {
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
            drawLine(
                grid, Offset(0f, size.height * 0.5f), Offset(size.width, size.height * 0.5f), 1.5f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)),
            )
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
}

@Composable
private fun TopicLabels(names: List<String>, sizes: List<Int>, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth()) {
        names.zip(sizes).forEach { (name, n) ->
            Text(
                name, Modifier.weight(n.coerceAtLeast(1).toFloat()),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center,
            )
        }
    }
}
