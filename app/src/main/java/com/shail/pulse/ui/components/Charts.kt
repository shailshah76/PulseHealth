package com.shail.pulse.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shail.pulse.data.DayValue
import com.shail.pulse.data.SleepStage
import com.shail.pulse.data.SleepStageSpan
import com.shail.pulse.ui.theme.Pulse
import java.time.Duration
import java.time.LocalDate
import java.time.format.TextStyle as JTextStyle
import java.util.Locale

/** Returns false on first composition and true right after, to drive "grow in" animations. */
@Composable
fun rememberAppeared(): Boolean {
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }
    return appeared
}

@Composable
private fun animatedFraction(target: Float, delay: Int = 0, duration: Int = 1400): Float {
    val appeared = rememberAppeared()
    val v by animateFloatAsState(
        targetValue = if (appeared) target else 0f,
        animationSpec = tween(duration, delayMillis = delay, easing = FastOutSlowInEasing),
        label = "grow",
    )
    return v
}

@Composable
fun ActivityRings(
    progress: List<Float>,
    gradients: List<List<Color>>,
    modifier: Modifier = Modifier,
    stroke: Dp = 16.dp,
    gap: Dp = 5.dp,
) {
    val animated = progress.mapIndexed { i, p -> animatedFraction(p.coerceIn(0f, 1f), delay = i * 150) }
    Canvas(modifier) {
        val sw = stroke.toPx()
        val g = gap.toPx()
        animated.forEachIndexed { i, p ->
            val inset = sw / 2 + i * (sw + g)
            val d = size.minDimension - inset * 2
            if (d <= 0) return@forEachIndexed
            val arcSize = Size(d, d)
            val topLeft = Offset((size.width - d) / 2, (size.height - d) / 2)
            val cols = gradients[i]
            drawArc(cols.first().copy(alpha = 0.13f), 0f, 360f, false, topLeft, arcSize, style = Stroke(sw))
            if (p > 0.001f) rotate(-90f) {
                val brush = Brush.sweepGradient(
                    0f to cols[0], p.coerceAtLeast(0.05f) to cols[1], 1f to cols[1],
                )
                drawArc(brush, 0f, 360f * p, false, topLeft, arcSize, style = Stroke(sw, cap = StrokeCap.Round))
                drawCircle(cols[0], sw / 2, Offset(center.x + d / 2, center.y))
            }
        }
    }
}

@Composable
fun WeeklyBars(
    values: List<DayValue>,
    colors: List<Color>,
    modifier: Modifier = Modifier,
    goal: Double? = null,
    chartHeight: Dp = 130.dp,
) {
    val grow = animatedFraction(1f, delay = 150, duration = 1100)
    val max = (values.maxOfOrNull { it.value } ?: 0.0).coerceAtLeast(goal ?: 1.0) * 1.12
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(chartHeight)) {
            val n = values.size.coerceAtLeast(1)
            val slot = size.width / n
            val barW = slot * 0.42f
            values.forEachIndexed { i, dv ->
                val x = slot * i + (slot - barW) / 2
                drawRoundRect(
                    color = Pulse.ink(0.04f),
                    topLeft = Offset(x, 0f), size = Size(barW, size.height),
                    cornerRadius = CornerRadius(barW / 2),
                )
                val h = (size.height * (dv.value / max).toFloat() * grow).coerceAtLeast(if (dv.value > 0) barW else 0f)
                if (h > 0) {
                    val isLast = i == values.lastIndex
                    val alpha = if (isLast) 1f else 0.5f
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            listOf(colors[0].copy(alpha = alpha), colors[1].copy(alpha = alpha * 0.85f)),
                            startY = size.height - h, endY = size.height,
                        ),
                        topLeft = Offset(x, size.height - h), size = Size(barW, h),
                        cornerRadius = CornerRadius(barW / 2),
                    )
                }
            }
            if (goal != null) {
                val y = size.height - size.height * (goal / max).toFloat()
                drawLine(
                    color = Pulse.ink(0.28f),
                    start = Offset(0f, y), end = Offset(size.width, y),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 10f)),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth()) {
            values.forEachIndexed { i, dv ->
                Text(
                    text = dayLabel(dv.date),
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (i == values.lastIndex) Pulse.TextHi else Pulse.TextLo,
                )
            }
        }
    }
}

private fun dayLabel(d: LocalDate): String =
    if (d == LocalDate.now()) "Today" else d.dayOfWeek.getDisplayName(JTextStyle.SHORT, Locale.getDefault())

/**
 * Smooth area chart. Points are (x, y); x is mapped from [xMin, xMax].
 */
@Composable
fun SmoothAreaChart(
    points: List<Pair<Float, Float>>,
    colors: List<Color>,
    modifier: Modifier = Modifier,
    xMin: Float = points.minOfOrNull { it.first } ?: 0f,
    xMax: Float = points.maxOfOrNull { it.first } ?: 1f,
    gridLines: Int = 3,
) {
    val reveal = animatedFraction(1f, delay = 200, duration = 1500)
    Canvas(modifier) {
        if (points.size < 2) return@Canvas
        val yMinRaw = points.minOf { it.second }
        val yMaxRaw = points.maxOf { it.second }
        val pad = ((yMaxRaw - yMinRaw) * 0.18f).coerceAtLeast(1f)
        val yMin = yMinRaw - pad
        val yMax = yMaxRaw + pad
        val top = 6.dp.toPx()
        val h = size.height - top
        fun px(p: Pair<Float, Float>) = Offset(
            (p.first - xMin) / (xMax - xMin).coerceAtLeast(0.0001f) * size.width,
            top + h - (p.second - yMin) / (yMax - yMin) * h,
        )

        for (i in 0..gridLines) {
            val y = top + h * i / gridLines
            drawLine(
                Pulse.ink(0.05f), Offset(0f, y), Offset(size.width, y),
                strokeWidth = 1.dp.toPx(),
            )
        }

        val pts = points.map(::px)
        val line = Path().apply {
            moveTo(pts[0].x, pts[0].y)
            for (i in 1 until pts.size) {
                val a = pts[i - 1]
                val b = pts[i]
                val mx = (a.x + b.x) / 2
                cubicTo(mx, a.y, mx, b.y, b.x, b.y)
            }
        }
        val fill = Path().apply {
            addPath(line)
            lineTo(pts.last().x, size.height)
            lineTo(pts.first().x, size.height)
            close()
        }
        clipRect(right = size.width * reveal) {
            drawPath(
                fill,
                Brush.verticalGradient(
                    listOf(colors[0].copy(alpha = 0.38f), colors[1].copy(alpha = 0.0f)),
                    startY = top, endY = size.height,
                ),
            )
            drawPath(line, colors[0].copy(alpha = 0.25f), style = Stroke(9.dp.toPx(), cap = StrokeCap.Round))
            drawPath(
                line,
                Brush.horizontalGradient(colors),
                style = Stroke(2.6.dp.toPx(), cap = StrokeCap.Round),
            )
        }
        if (reveal > 0.98f) {
            val last = pts.last()
            drawCircle(colors[1].copy(alpha = 0.25f), 9.dp.toPx(), last)
            drawCircle(Pulse.TextHi, 4.dp.toPx(), last)
            drawCircle(colors[1], 2.5.dp.toPx(), last)
        }
    }
}

fun stageColor(s: SleepStage) = when (s) {
    SleepStage.AWAKE -> Pulse.StageAwake
    SleepStage.REM -> Pulse.StageRem
    SleepStage.LIGHT -> Pulse.StageLight
    SleepStage.DEEP -> Pulse.StageDeep
}

@Composable
fun Hypnogram(
    stages: List<SleepStageSpan>,
    start: java.time.Instant,
    end: java.time.Instant,
    modifier: Modifier = Modifier,
) {
    val reveal = animatedFraction(1f, delay = 200, duration = 1400)
    Canvas(modifier) {
        if (stages.isEmpty()) return@Canvas
        val total = Duration.between(start, end).toMillis().toFloat().coerceAtLeast(1f)
        val rows = SleepStage.entries.size
        val rowH = size.height / rows
        val barH = rowH * 0.62f
        fun x(i: java.time.Instant) = Duration.between(start, i).toMillis() / total * size.width
        fun yCenter(s: SleepStage) = rowH * s.ordinal + rowH / 2

        for (r in 0 until rows) {
            val y = rowH * r + rowH / 2
            drawLine(
                Pulse.ink(0.04f), Offset(0f, y), Offset(size.width, y),
                strokeWidth = 1.dp.toPx(),
            )
        }
        clipRect(right = size.width * reveal) {
            stages.zipWithNext().forEach { (a, b) ->
                val xx = x(b.start)
                drawLine(
                    Brush.verticalGradient(listOf(stageColor(a.stage), stageColor(b.stage)),
                        startY = yCenter(a.stage), endY = yCenter(b.stage)),
                    Offset(xx, yCenter(a.stage)), Offset(xx, yCenter(b.stage)),
                    strokeWidth = 1.5.dp.toPx(), alpha = 0.55f,
                )
            }
            stages.forEach { s ->
                val x0 = x(s.start)
                val w = (x(s.end) - x0).coerceAtLeast(2.dp.toPx())
                drawRoundRect(
                    color = stageColor(s.stage),
                    topLeft = Offset(x0, yCenter(s.stage) - barH / 2),
                    size = Size(w, barH),
                    cornerRadius = CornerRadius(6.dp.toPx()),
                )
            }
        }
    }
}

/** Thin horizontal stacked bar showing the share of each segment. */
@Composable
fun SegmentBar(segments: List<Pair<Float, Color>>, modifier: Modifier = Modifier, height: Dp = 8.dp) {
    val total = segments.sumOf { it.first.toDouble() }.toFloat().coerceAtLeast(0.0001f)
    val grow = animatedFraction(1f, delay = 300, duration = 1100)
    Row(modifier.fillMaxWidth().height(height), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        segments.filter { it.first > 0f }.forEach { (v, c) ->
            Canvas(Modifier.weight(v / total).height(height)) {
                drawRoundRect(
                    c, size = Size(size.width * grow, size.height),
                    cornerRadius = CornerRadius(size.height / 2),
                )
            }
        }
    }
}
