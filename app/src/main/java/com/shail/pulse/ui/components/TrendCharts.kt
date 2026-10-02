package com.shail.pulse.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shail.pulse.data.Bucket
import com.shail.pulse.data.ChartStyle
import com.shail.pulse.ui.theme.Pulse

/**
 * Bar or line chart over [buckets]. When [onSelect] is set, tapping or dragging horizontally
 * selects a bucket so the caller can show its exact value.
 */
@Composable
fun TrendChart(
    buckets: List<Bucket>,
    style: ChartStyle,
    colors: List<Color>,
    modifier: Modifier = Modifier,
    goal: Double? = null,
    selected: Int? = null,
    onSelect: ((Int?) -> Unit)? = null,
    labelEvery: Int = 1,
    chartHeight: Dp = 160.dp,
    showLabels: Boolean = true,
) {
    val appeared = rememberAppeared()
    val grow by animateFloatAsState(
        if (appeared) 1f else 0f, tween(1000, delayMillis = 100, easing = FastOutSlowInEasing), label = "trend",
    )
    val measurer = rememberTextMeasurer()
    val currentSelected by rememberUpdatedState(selected)
    val select by rememberUpdatedState(onSelect)
    val labelSpace = if (showLabels) 24.dp else 0.dp
    val n = buckets.size.coerceAtLeast(1)

    var gestures: Modifier = Modifier
    if (onSelect != null) {
        gestures = Modifier
            .pointerInput(n) {
                detectTapGestures { off ->
                    val i = (off.x / (size.width.toFloat() / n)).toInt().coerceIn(0, n - 1)
                    select?.invoke(if (i == currentSelected) null else i)
                }
            }
            .pointerInput(n) {
                detectHorizontalDragGestures(
                    onDragStart = { off -> select?.invoke((off.x / (size.width.toFloat() / n)).toInt().coerceIn(0, n - 1)) },
                ) { change, _ ->
                    select?.invoke((change.position.x / (size.width.toFloat() / n)).toInt().coerceIn(0, n - 1))
                }
            }
    }

    Canvas(modifier.fillMaxWidth().height(chartHeight + labelSpace).then(gestures)) {
        val h = chartHeight.toPx()
        val slot = size.width / n
        val values = buckets.map { it.value }
        val present = values.filterNotNull()

        // Grid
        for (i in 0..3) {
            val y = h * i / 3
            drawLine(Pulse.ink(0.05f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
        }

        if (present.isNotEmpty()) when (style) {
            ChartStyle.BARS -> {
                val max = (present.max().coerceAtLeast(goal ?: 0.0) * 1.12).coerceAtLeast(1e-6)
                val barW = slot * (if (n > 14) 0.62f else 0.46f)
                val radius = (barW / 2).coerceAtMost(8.dp.toPx())
                values.forEachIndexed { i, v ->
                    val x = slot * i + (slot - barW) / 2
                    if (n <= 14) drawRoundRect(
                        Pulse.ink(0.035f), Offset(x, 0f), Size(barW, h), CornerRadius(radius),
                    )
                    if (v == null || v <= 0.0) {
                        drawCircle(Pulse.ink(0.12f), 1.5.dp.toPx(), Offset(x + barW / 2, h - 2.dp.toPx()))
                        return@forEachIndexed
                    }
                    val bh = (h * (v / max).toFloat() * grow).coerceAtLeast(radius)
                    val alpha = when {
                        selected != null -> if (i == selected) 1f else 0.3f
                        i == values.lastIndex -> 1f
                        else -> 0.62f
                    }
                    drawRoundRect(
                        Brush.verticalGradient(
                            listOf(colors[0].copy(alpha = alpha), colors[1].copy(alpha = alpha * 0.8f)),
                            startY = h - bh, endY = h,
                        ),
                        Offset(x, h - bh), Size(barW, bh), CornerRadius(radius),
                    )
                }
                if (goal != null) {
                    val y = h - h * (goal / max).toFloat()
                    drawLine(
                        Pulse.ink(0.3f), Offset(0f, y), Offset(size.width, y), 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 10f)),
                    )
                }
            }
            ChartStyle.LINE -> {
                val lo = present.min()
                val hi = present.max()
                val pad = ((hi - lo) * 0.25).coerceAtLeast(hi * 0.02).coerceAtLeast(1.0)
                val yMin = lo - pad
                val yMax = hi + pad
                val top = 8.dp.toPx()
                fun y(v: Double) = top + (h - top) * (1 - ((v - yMin) / (yMax - yMin)).toFloat())
                val pts = values.mapIndexedNotNull { i, v -> v?.let { i to Offset(slot * i + slot / 2, y(it)) } }
                val line = Path()
                pts.forEachIndexed { k, (_, p) ->
                    if (k == 0) line.moveTo(p.x, p.y) else {
                        val a = pts[k - 1].second
                        val mx = (a.x + p.x) / 2
                        line.cubicTo(mx, a.y, mx, p.y, p.x, p.y)
                    }
                }
                val fill = Path().apply {
                    addPath(line)
                    lineTo(pts.last().second.x, h)
                    lineTo(pts.first().second.x, h)
                    close()
                }
                clipRect(right = size.width * grow) {
                    drawPath(
                        fill,
                        Brush.verticalGradient(listOf(colors[0].copy(alpha = 0.32f), Color.Transparent), startY = top, endY = h),
                    )
                    if (pts.size > 1) {
                        drawPath(line, colors[0].copy(alpha = 0.22f), style = Stroke(8.dp.toPx(), cap = StrokeCap.Round))
                        drawPath(line, Brush.horizontalGradient(colors), style = Stroke(2.6.dp.toPx(), cap = StrokeCap.Round))
                    }
                    if (n <= 31) pts.forEach { (_, p) -> drawCircle(Pulse.Bg, 3.2.dp.toPx(), p); drawCircle(colors[0], 2.dp.toPx(), p) }
                }
                if (goal != null && goal in yMin..yMax) {
                    drawLine(
                        Pulse.ink(0.3f), Offset(0f, y(goal)), Offset(size.width, y(goal)), 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 10f)),
                    )
                }
                val focus = pts.firstOrNull { it.first == selected }?.second ?: if (selected == null) pts.last().second else null
                if (focus != null && grow > 0.98f) {
                    if (selected != null) drawLine(
                        Pulse.ink(0.25f), Offset(focus.x, 0f), Offset(focus.x, h), 1.dp.toPx(),
                    )
                    drawCircle(colors[1].copy(alpha = 0.25f), 9.dp.toPx(), focus)
                    drawCircle(Pulse.TextHi, 4.dp.toPx(), focus)
                    drawCircle(colors[1], 2.5.dp.toPx(), focus)
                }
            }
        }

        if (selected != null && style == ChartStyle.BARS) {
            val cx = slot * selected + slot / 2
            drawLine(Pulse.ink(0.18f), Offset(cx, 0f), Offset(cx, h), 1.dp.toPx())
        }

        if (showLabels) {
            val labelStyle = TextStyle(fontSize = 10.sp, color = Pulse.TextLo)
            buckets.forEachIndexed { i, b ->
                if ((buckets.lastIndex - i) % labelEvery != 0) return@forEachIndexed
                val isSel = i == selected
                val layout = measurer.measure(
                    b.label,
                    labelStyle.copy(color = if (isSel || (selected == null && i == buckets.lastIndex)) Pulse.TextHi else Pulse.TextLo),
                )
                val cx = slot * i + slot / 2
                val x = (cx - layout.size.width / 2f).coerceIn(0f, size.width - layout.size.width)
                drawText(layout, topLeft = Offset(x, h + 8.dp.toPx()))
            }
        }
    }
}

/** 260° gauge with the score in the middle. */
@Composable
fun ScoreGauge(score: Int?, label: String, modifier: Modifier = Modifier, size: Dp = 150.dp, stroke: Dp = 14.dp) {
    val appeared = rememberAppeared()
    val p by animateFloatAsState(
        if (appeared) (score ?: 0) / 100f else 0f, tween(1400, delayMillis = 150, easing = FastOutSlowInEasing), label = "gauge",
    )
    val colors = if (score != null) Pulse.score(score) else listOf(Pulse.TextLo, Pulse.TextLo)
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = stroke.toPx()
            val d = this.size.minDimension - sw
            val tl = Offset((this.size.width - d) / 2, (this.size.height - d) / 2)
            val sweep = 260f
            val startAngle = 140f
            drawArc(Pulse.ink(0.07f), startAngle, sweep, false, tl, Size(d, d), style = Stroke(sw, cap = StrokeCap.Round))
            if (p > 0.001f) rotate(startAngle) {
                drawArc(
                    Brush.sweepGradient(0f to colors[1], (sweep / 360f) to colors[0], 1f to colors[0]),
                    0f, sweep * p, false, tl, Size(d, d), style = Stroke(sw, cap = StrokeCap.Round),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                score?.toString() ?: "--",
                color = Pulse.TextHi,
                fontSize = (size.value * 0.30f).sp,
                style = MaterialTheme.typography.displayLarge,
            )
            Text(label, style = MaterialTheme.typography.labelMedium, color = colors[0])
        }
    }
}
