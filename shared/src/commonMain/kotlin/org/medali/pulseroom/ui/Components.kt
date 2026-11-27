package org.medali.pulseroom.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import engine.STATUS_LABELS
import engine.STATUS_ORDER
import engine.Status
import org.jetbrains.compose.resources.painterResource
import pulse_room.shared.generated.resources.Res
import pulse_room.shared.generated.resources.logo_mark
import pulse_room.shared.generated.resources.logo_mark_white

@Composable
fun Centered(maxWidth: Dp, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = maxWidth).fillMaxWidth()) { content() }
    }
}

@Composable
fun PulseSurface(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.medium,
    color: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.8f),
    content: @Composable () -> Unit,
) {
    Surface(modifier, shape = shape, color = color, border = BorderStroke(1.dp, borderColor)) { content() }
}

@Composable
fun PulseCard(title: String? = null, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    PulseSurface(modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (title != null) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            content()
        }
    }
}

@Composable
fun CollapsibleCard(title: String, initiallyOpen: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    var open by remember { mutableStateOf(initiallyOpen) }
    PulseSurface(Modifier.fillMaxWidth()) {
        Column {
            Row(
                Modifier.fillMaxWidth().clickable { open = !open }.padding(horizontal = 20.dp, vertical = 15.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    title, Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    if (open) "−" else "+",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (open) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
                Column(
                    Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) { content() }
            }
        }
    }
}

@Composable
fun PulseLogo(logoSize: Dp = 28.dp) {
    val dark = when (LocalUiSettings.current.mode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    Image(
        painter = painterResource(if (dark) Res.drawable.logo_mark_white else Res.drawable.logo_mark),
        contentDescription = "Pulse Room",
        modifier = Modifier.size(logoSize),
    )
}

@Composable
fun GearIcon(tint: Color, iconSize: Dp = 22.dp) {
    Canvas(Modifier.size(iconSize)) {
        val c = center
        val r = this.size.minDimension / 2
        repeat(8) { i ->
            rotate(degrees = i * 45f, pivot = c) {
                drawRoundRect(
                    tint,
                    topLeft = Offset(c.x - r * 0.12f, c.y - r),
                    size = Size(r * 0.24f, r * 0.34f),
                    cornerRadius = CornerRadius(r * 0.05f),
                )
            }
        }
        drawCircle(tint, radius = r * 0.66f, style = Stroke(width = r * 0.22f))
    }
}

@Composable
fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = MaterialTheme.shapes.small
    val primary = MaterialTheme.colorScheme.primary
    Surface(
        shape = shape,
        color = if (selected) primary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        border = BorderStroke(
            1.dp,
            if (selected) primary.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline,
        ),
    ) {
        Box(
            Modifier.clip(shape).clickable(onClick = onClick).padding(horizontal = 11.dp, vertical = 6.dp),
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) primary else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> ChoiceChips(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { o -> Chip(label(o), o == selected) { onSelect(o) } }
    }
}

@Composable
fun Pill(text: String, color: Color) {
    Box(
        Modifier.clip(MaterialTheme.shapes.small).background(color.copy(alpha = 0.12f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Text(text, color = color, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun InfoBanner(text: String, error: Boolean = true) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = if (error) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
        border = BorderStroke(
            1.dp,
            if (error) MaterialTheme.colorScheme.error.copy(alpha = 0.25f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
        ),
    ) {
        Text(
            text, Modifier.padding(14.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = if (error) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }
}

@Composable
fun MoodBar(counts: Map<Status, Int>, modifier: Modifier = Modifier, height: Dp = 16.dp) {
    val palette = LocalStatusPalette.current
    val total = counts.values.sum()
    Row(
        modifier.fillMaxWidth().height(height).clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        if (total > 0) {
            STATUS_ORDER.forEach { s ->
                val n = counts[s] ?: 0
                if (n > 0) Box(Modifier.weight(n.toFloat()).fillMaxHeight().background(palette.of(s)))
            }
        }
    }
}

/**
 * Draws one stacked status column. [top] and [bottom] bound the column vertically so charts can
 * leave room for grid lines or backgrounds; [emptyColor] fills columns with no responses.
 */
fun DrawScope.drawStatusStack(
    counts: Map<Status, Int>,
    left: Float,
    width: Float,
    palette: StatusPalette,
    top: Float = 0f,
    bottom: Float = size.height,
    emptyColor: Color? = null,
) {
    val total = counts.values.sum()
    if (total <= 0) {
        emptyColor?.let { drawRect(it, Offset(left, top), Size(width, bottom - top)) }
        return
    }
    val span = bottom - top
    var y = bottom
    STATUS_ORDER.forEach { s ->
        val h = span * (counts[s] ?: 0) / total
        y -= h
        if (h > 0f) drawRect(palette.of(s), Offset(left, y), Size(width, h))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StatusLegend(counts: Map<Status, Int>? = null) {
    val palette = LocalStatusPalette.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        STATUS_ORDER.forEach { s ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(palette.of(s)))
                Text(
                    STATUS_LABELS.getValue(s) + (counts?.let { " ${it[s] ?: 0}" } ?: ""),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun KpiTile(value: String, label: String, modifier: Modifier = Modifier, highlight: Boolean = false) {
    Surface(
        modifier,
        shape = MaterialTheme.shapes.medium,
        color = if (highlight) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (highlight) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.8f),
        ),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun DonutPercent(percent: Int, color: Color, modifier: Modifier = Modifier, diameter: Dp = 84.dp) {
    val track = MaterialTheme.colorScheme.surfaceVariant
    Box(modifier.size(diameter), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = this.size.minDimension * 0.14f
            val inset = stroke / 2
            val arc = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), arc, style = Stroke(stroke))
            drawArc(
                color, -90f, 360f * percent.coerceIn(0, 100) / 100f, false,
                Offset(inset, inset), arc, style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }
        Text("$percent%", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}
