package com.shail.pulse.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shail.pulse.data.Band
import com.shail.pulse.data.Contributor
import com.shail.pulse.data.SleepNight
import com.shail.pulse.data.Status
import com.shail.pulse.data.Workout
import com.shail.pulse.ui.theme.Pulse
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Green for good, amber for worth watching, neutral otherwise. */
fun statusColor(s: Status): Color = when (s.good) {
    true -> Pulse.score(90)[0]
    false -> Pulse.score(60)[0]
    null -> Pulse.TextMid
}

/** "● Above your normal · +6%" in the status colour. */
@Composable
fun StatusLine(s: Status, modifier: Modifier = Modifier, showPct: Boolean = true) {
    val c = statusColor(s)
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(c))
        Spacer(Modifier.width(5.dp))
        val pct = s.pct?.takeIf { showPct && kotlin.math.abs(it) >= 3 }?.let { " · ${if (it > 0) "+" else ""}$it%" }.orEmpty()
        Text(s.label + pct, style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.2.sp), color = c, maxLines = 1)
    }
}

/**
 * Sparkline with your normal range shaded behind it. Gaps in [values] (nulls) break nothing; the line
 * joins the days that have data.
 */
@Composable
fun BandSpark(values: List<Double?>, band: Band?, color: Color, modifier: Modifier = Modifier, height: Dp = 34.dp) {
    Canvas(modifier.fillMaxWidth().height(height)) {
        val present = values.filterNotNull()
        if (present.isEmpty()) return@Canvas
        var lo = present.min()
        var hi = present.max()
        if (band != null) { lo = minOf(lo, band.lo); hi = maxOf(hi, band.hi) }
        val pad = ((hi - lo) * 0.15).coerceAtLeast(1e-6)
        lo -= pad; hi += pad
        val n = values.size.coerceAtLeast(2)
        fun x(i: Int) = size.width * i / (n - 1)
        fun y(v: Double) = size.height * (1 - ((v - lo) / (hi - lo)).toFloat())
        if (band != null) {
            drawRoundRect(
                color.copy(alpha = 0.14f), Offset(0f, y(band.hi)), Size(size.width, y(band.lo) - y(band.hi)),
                CornerRadius(4.dp.toPx()),
            )
        }
        val pts = values.mapIndexedNotNull { i, v -> v?.let { Offset(x(i), y(it)) } }
        if (pts.size > 1) {
            val path = Path().apply { pts.forEachIndexed { k, p -> if (k == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) } }
            drawPath(path, color, style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round))
        }
        val last = pts.last()
        drawCircle(Pulse.Bg, 3.6.dp.toPx(), last)
        drawCircle(color, 2.6.dp.toPx(), last)
    }
}

/**
 * Horizontal strip from [min] to [max]: the typical adult range in grey, your own range in [color],
 * and a marker for [value].
 */
@Composable
fun RangeStrip(
    value: Double,
    min: Double,
    max: Double,
    color: Color,
    modifier: Modifier = Modifier,
    mine: Band? = null,
    typical: ClosedFloatingPointRange<Double>? = null,
    ticks: List<Double> = emptyList(),
    height: Dp = 18.dp,
) {
    val measurer = rememberTextMeasurer()
    val tickStyle = TextStyle(fontSize = 9.sp, color = Pulse.TextLo)
    val tickSpace = if (ticks.isEmpty()) 0.dp else 14.dp
    Canvas(modifier.fillMaxWidth().height(height + tickSpace)) {
        val h = height.toPx()
        val mid = h / 2
        fun x(v: Double) = (size.width * ((v - min) / (max - min))).toFloat().coerceIn(0f, size.width)
        val track = 6.dp.toPx()
        drawRoundRect(Pulse.ink(0.06f), Offset(0f, mid - track / 2), Size(size.width, track), CornerRadius(track / 2))
        typical?.let {
            drawRoundRect(Pulse.ink(0.16f), Offset(x(it.start), mid - track / 2), Size(x(it.endInclusive) - x(it.start), track), CornerRadius(track / 2))
        }
        mine?.let {
            drawRoundRect(color.copy(alpha = 0.45f), Offset(x(it.lo), mid - track / 2), Size((x(it.hi) - x(it.lo)).coerceAtLeast(3f), track), CornerRadius(track / 2))
        }
        val vx = x(value)
        drawCircle(Pulse.Bg, 6.dp.toPx(), Offset(vx, mid))
        drawCircle(color, 4.5.dp.toPx(), Offset(vx, mid))
        ticks.forEach { t ->
            val layout = measurer.measure(tickLabel(t), tickStyle)
            drawText(layout, topLeft = Offset((x(t) - layout.size.width / 2f).coerceIn(0f, size.width - layout.size.width), h + 1.dp.toPx()))
        }
    }
}

private fun tickLabel(v: Double) = if (v % 1.0 == 0.0) v.toInt().toString() else String.format("%.1f", v)

data class Zone(val from: Double, val to: Double, val color: Color)

/** Segmented gauge built from a marker's cut-offs, with a pin at [value]. */
@Composable
fun ZoneGauge(value: Double, zones: List<Zone>, modifier: Modifier = Modifier, showCuts: Boolean = true) {
    if (zones.isEmpty()) return
    val measurer = rememberTextMeasurer()
    val style = TextStyle(fontSize = 9.sp, color = Pulse.TextLo)
    Canvas(modifier.fillMaxWidth().height(if (showCuts) 30.dp else 16.dp)) {
        val min = zones.first().from
        val max = zones.last().to
        fun x(v: Double) = (size.width * ((v - min) / (max - min))).toFloat().coerceIn(0f, size.width)
        val bar = 6.dp.toPx()
        val top = 6.dp.toPx()
        val active = zones.indexOfFirst { value < it.to }.let { if (it < 0) zones.lastIndex else it }
        zones.forEachIndexed { i, z ->
            val gap = if (i == 0) 0f else 1.5.dp.toPx()
            drawRoundRect(
                z.color.copy(alpha = if (i == active) 0.95f else 0.3f),
                Offset(x(z.from) + gap, top), Size(x(z.to) - x(z.from) - gap, bar), CornerRadius(bar / 2),
            )
        }
        val vx = x(value)
        drawCircle(Pulse.Bg, 7.dp.toPx(), Offset(vx, top + bar / 2))
        drawCircle(Pulse.TextHi, 5.dp.toPx(), Offset(vx, top + bar / 2))
        drawCircle(zones[active].color, 3.dp.toPx(), Offset(vx, top + bar / 2))
        if (showCuts) zones.drop(1).forEach { z ->
            val layout = measurer.measure(tickLabel(z.from), style)
            drawText(layout, topLeft = Offset((x(z.from) - layout.size.width / 2f).coerceIn(0f, size.width - layout.size.width), top + bar + 4.dp.toPx()))
        }
    }
}

/** 0-21 bar with today's target zone shaded and the strain so far filled in. */
@Composable
fun StrainBar(strain: Double, target: ClosedFloatingPointRange<Double>, modifier: Modifier = Modifier) {
    val colors = Pulse.Exercise
    Canvas(modifier.fillMaxWidth().height(14.dp).semantics { contentDescription = "Strain ${"%.1f".format(strain)} of 21, target ${target.start.toInt()} to ${target.endInclusive.toInt()}" }) {
        val h = 8.dp.toPx()
        val top = (size.height - h) / 2
        fun x(v: Double) = (size.width * (v / 21.0)).toFloat().coerceIn(0f, size.width)
        drawRoundRect(Pulse.ink(0.07f), Offset(0f, top), Size(size.width, h), CornerRadius(h / 2))
        drawRoundRect(colors[0].copy(alpha = 0.22f), Offset(x(target.start), top - 2.dp.toPx()), Size(x(target.endInclusive) - x(target.start), h + 4.dp.toPx()), CornerRadius(h / 2))
        if (strain > 0) drawRoundRect(Brush.horizontalGradient(colors.reversed()), Offset(0f, top), Size(x(strain).coerceAtLeast(h), h), CornerRadius(h / 2))
    }
}

/**
 * Recovery split into what built it: each contributor's width is its weight and its colour its score.
 */
@Composable
fun RecoveryStack(contributors: List<Contributor>, weights: Map<String, Double>) {
    val total = contributors.sumOf { weights[it.name] ?: 0.0 }.takeIf { it > 0 } ?: return
    Column {
        Row(Modifier.fillMaxWidth().height(10.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            contributors.forEach { c ->
                Box(
                    Modifier
                        .weight(((weights[c.name] ?: 0.0) / total).toFloat().coerceAtLeast(0.01f))
                        .height(10.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Pulse.score(c.score)[0].copy(alpha = 0.85f))
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        // Two columns of "● HRV 92" so five contributors fit on a phone.
        contributors.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                pair.forEach { c ->
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(6.dp).clip(CircleShape).background(Pulse.score(c.score)[0]))
                        Spacer(Modifier.width(6.dp))
                        Text(c.name, style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp), color = Pulse.TextMid, maxLines = 1, modifier = Modifier.weight(1f))
                        Text("${c.score}", style = MaterialTheme.typography.labelLarge, color = Pulse.TextHi, modifier = Modifier.padding(end = 12.dp))
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/**
 * One time axis for the day: heart rate as a line, the night's sleep stages as a band underneath, and
 * workouts as blocks. Starts at bedtime when the night began the evening before.
 */
@Composable
fun DayTimeline(
    date: LocalDate,
    hourlyHr: List<Pair<Float, Float>>,
    night: SleepNight?,
    workouts: List<Workout>,
    modifier: Modifier = Modifier,
) {
    val zone = ZoneId.systemDefault()
    val dayStart = date.atStartOfDay(zone).toInstant()
    val start = night?.start?.takeIf { it.isBefore(dayStart) } ?: dayStart
    val end = date.plusDays(1).atStartOfDay(zone).toInstant()
    val measurer = rememberTextMeasurer()
    val labelStyle = TextStyle(fontSize = 9.sp, color = Pulse.TextLo)
    val heart = Pulse.Heart
    val stageColors = mapOf(
        com.shail.pulse.data.SleepStage.AWAKE to Pulse.StageAwake, com.shail.pulse.data.SleepStage.REM to Pulse.StageRem,
        com.shail.pulse.data.SleepStage.LIGHT to Pulse.StageLight, com.shail.pulse.data.SleepStage.DEEP to Pulse.StageDeep,
    )
    val workoutColor = Pulse.Exercise[0]
    Canvas(modifier.fillMaxWidth().height(120.dp)) {
        val span = Duration.between(start, end).seconds.toFloat()
        fun x(t: Instant) = (size.width * (Duration.between(start, t).seconds / span)).coerceIn(0f, size.width)
        val hrTop = 4.dp.toPx()
        val hrBottom = size.height - 40.dp.toPx()
        val laneTop = hrBottom + 8.dp.toPx()
        val lane = 10.dp.toPx()
        // Heart rate line
        if (hourlyHr.size >= 2) {
            val lo = hourlyHr.minOf { it.second } - 5
            val hi = hourlyHr.maxOf { it.second } + 5
            val pts = hourlyHr.map { (hour, bpm) ->
                val t = dayStart.plusSeconds((hour * 3600).toLong())
                Offset(x(t), hrTop + (hrBottom - hrTop) * (1 - (bpm - lo) / (hi - lo)))
            }
            val line = Path().apply { pts.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) } }
            val fill = Path().apply { addPath(line); lineTo(pts.last().x, hrBottom); lineTo(pts.first().x, hrBottom); close() }
            drawPath(fill, Brush.verticalGradient(listOf(heart[0].copy(alpha = 0.25f), Color.Transparent), startY = hrTop, endY = hrBottom))
            drawPath(line, heart[0], style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round))
        } else {
            drawLine(Pulse.ink(0.08f), Offset(0f, hrBottom), Offset(size.width, hrBottom), 1.dp.toPx())
        }
        // Sleep stages
        drawRoundRect(Pulse.ink(0.05f), Offset(0f, laneTop), Size(size.width, lane), CornerRadius(3.dp.toPx()))
        night?.stages?.forEach { s ->
            val c = stageColors[s.stage] ?: return@forEach
            drawRect(c, Offset(x(s.start), laneTop), Size((x(s.end) - x(s.start)).coerceAtLeast(1f), lane))
        }
        // Workouts
        workouts.forEach { w ->
            if (w.end.isBefore(start) || w.start.isAfter(end)) return@forEach
            drawRoundRect(workoutColor, Offset(x(w.start), laneTop), Size((x(w.end) - x(w.start)).coerceAtLeast(3.dp.toPx()), lane), CornerRadius(3.dp.toPx()))
            drawLine(workoutColor.copy(alpha = 0.4f), Offset(x(w.start), hrTop), Offset(x(w.start), laneTop), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 6f)))
        }
        // Hour labels every 6 hours
        var t = start.atZone(zone).withMinute(0).withSecond(0).withNano(0)
        while (t.toInstant().isBefore(end)) {
            if (t.hour % 6 == 0) {
                val label = when (t.hour) { 0 -> "12A"; 12 -> "12P"; else -> if (t.hour < 12) "${t.hour}A" else "${t.hour - 12}P" }
                val layout = measurer.measure(label, labelStyle)
                val lx = (x(t.toInstant()) - layout.size.width / 2f).coerceIn(0f, size.width - layout.size.width)
                drawText(layout, topLeft = Offset(lx, laneTop + lane + 6.dp.toPx()))
            }
            t = t.plusHours(1)
        }
    }
}

/** Nightly skin temperature as bars above and below your baseline, with ±0.5 °C guide lines. */
@Composable
fun SkinStrip(values: List<Double?>, modifier: Modifier = Modifier) {
    val warm = Pulse.Move[0]
    val cool = Pulse.Oxygen[0]
    Canvas(modifier.fillMaxWidth().height(70.dp)) {
        val lim = maxOf(1.0, values.filterNotNull().maxOfOrNull { kotlin.math.abs(it) } ?: 0.0)
        val mid = size.height / 2
        fun y(v: Double) = mid - (size.height / 2 * 0.9f) * (v / lim).toFloat()
        listOf(0.5, -0.5).forEach { g ->
            drawLine(Pulse.ink(0.18f), Offset(0f, y(g)), Offset(size.width, y(g)), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 8f)))
        }
        drawLine(Pulse.ink(0.25f), Offset(0f, mid), Offset(size.width, mid), 1.dp.toPx())
        val n = values.size.coerceAtLeast(1)
        val slot = size.width / n
        val w = (slot * 0.6f).coerceAtLeast(2f)
        values.forEachIndexed { i, v ->
            if (v == null) return@forEachIndexed
            val top = minOf(y(v), mid)
            val c = if (v >= 0) warm else cool
            val alpha = if (kotlin.math.abs(v) >= 0.5) 1f else 0.55f
            drawRoundRect(c.copy(alpha = alpha), Offset(slot * i + (slot - w) / 2, top), Size(w, kotlin.math.abs(y(v) - mid).coerceAtLeast(1.5f)), CornerRadius(w / 3))
        }
    }
}

/**
 * Blood pressure readings as bars from diastolic to systolic, over the AHA category bands
 * (normal under 120/80, elevated 120-129, stage 1 130-139, stage 2 140+).
 */
@Composable
fun BpChart(readings: List<Pair<Double, Double>>, modifier: Modifier = Modifier) {
    if (readings.isEmpty()) return
    val zones = listOf(60.0 to Pulse.score(90)[0], 120.0 to Pulse.score(60)[0], 130.0 to Pulse.score(45)[0], 140.0 to Pulse.score(30)[0])
    val bar = Pulse.Heart[0]
    Canvas(modifier.fillMaxWidth().height(110.dp)) {
        val lo = 50.0
        val hi = maxOf(160.0, readings.maxOf { it.first } + 5)
        fun y(v: Double) = size.height * (1 - ((v - lo) / (hi - lo))).toFloat()
        zones.forEachIndexed { i, (from, c) ->
            val to = zones.getOrNull(i + 1)?.first ?: hi
            drawRect(c.copy(alpha = 0.13f), Offset(0f, y(to)), Size(size.width, y(from) - y(to)))
        }
        // Dashed guides at the normal limits: 120 systolic, 80 diastolic.
        listOf(120.0, 80.0).forEach { g ->
            drawLine(Pulse.ink(0.28f), Offset(0f, y(g)), Offset(size.width, y(g)), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 8f)))
        }
        val n = readings.size
        val slot = size.width / n
        val w = (slot * 0.5f).coerceIn(3.dp.toPx(), 10.dp.toPx())
        readings.forEachIndexed { i, (sys, dia) ->
            val cx = slot * i + slot / 2
            drawRoundRect(bar.copy(alpha = 0.85f), Offset(cx - w / 2, y(sys)), Size(w, (y(dia) - y(sys)).coerceAtLeast(w)), CornerRadius(w / 2))
        }
    }
}

/** Below / in / above range as one bar. */
@Composable
fun TirBar(low: Double, inRange: Double, high: Double, modifier: Modifier = Modifier) {
    val parts = listOf(low to Pulse.score(30)[0], inRange to Pulse.score(90)[0], high to Pulse.score(60)[0]).filter { it.first > 0.05 }
    Row(modifier.fillMaxWidth().height(12.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        parts.forEach { (v, c) -> Box(Modifier.weight(v.toFloat()).height(12.dp).clip(RoundedCornerShape(4.dp)).background(c)) }
    }
}

/** A pulsing placeholder the same size as the card it stands in for, so nothing jumps when data lands. */
@Composable
fun Skeleton(modifier: Modifier = Modifier, height: Dp = 14.dp) {
    val t = rememberInfiniteTransition(label = "skel")
    val a by t.animateFloat(0.04f, 0.11f, infiniteRepeatable(tween(850), RepeatMode.Reverse), label = "a")
    Box(modifier.height(height).clip(RoundedCornerShape(6.dp)).background(Pulse.ink(a)))
}

/** Daily values with your rolling normal range and a 7-day average line, for detail screens. */
@Composable
fun BandChart(
    values: List<Double?>,
    bands: List<Band?>,
    color: Color,
    modifier: Modifier = Modifier,
    height: Dp = 180.dp,
) {
    Canvas(modifier.fillMaxWidth().height(height)) { drawBandChart(values, bands, color) }
}

private fun DrawScope.drawBandChart(values: List<Double?>, bands: List<Band?>, color: Color) {
    val present = values.filterNotNull()
    if (present.isEmpty()) return
    var lo = present.min()
    var hi = present.max()
    bands.filterNotNull().forEach { lo = minOf(lo, it.lo); hi = maxOf(hi, it.hi) }
    val pad = ((hi - lo) * 0.12).coerceAtLeast(1e-6)
    lo -= pad; hi += pad
    val n = values.size.coerceAtLeast(2)
    fun x(i: Int) = size.width * i / (n - 1)
    fun y(v: Double) = size.height * (1 - ((v - lo) / (hi - lo)).toFloat())
    for (i in 0..3) drawLine(Pulse.ink(0.05f), Offset(0f, size.height * i / 3), Offset(size.width, size.height * i / 3), 1.dp.toPx())
    // Rolling band
    val upper = bands.mapIndexedNotNull { i, b -> b?.let { Offset(x(i), y(it.hi)) } }
    val lower = bands.mapIndexedNotNull { i, b -> b?.let { Offset(x(i), y(it.lo)) } }
    if (upper.size > 1) {
        val area = Path().apply {
            upper.forEachIndexed { k, p -> if (k == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
            lower.reversed().forEach { lineTo(it.x, it.y) }
            close()
        }
        drawPath(area, color.copy(alpha = 0.14f))
    }
    // Daily dots
    val r = if (n > 120) 1.4.dp.toPx() else 2.4.dp.toPx()
    values.forEachIndexed { i, v -> if (v != null) drawCircle(color.copy(alpha = 0.45f), r, Offset(x(i), y(v))) }
    // 7-day average
    val avg = values.indices.map { i -> values.subList(maxOf(0, i - 6), i + 1).filterNotNull().takeIf { it.size >= 2 }?.average() }
    val pts = avg.mapIndexedNotNull { i, v -> v?.let { Offset(x(i), y(it)) } }
    if (pts.size > 1) {
        val path = Path().apply { pts.forEachIndexed { k, p -> if (k == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) } }
        drawPath(path, color, style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round))
    }
    values.indexOfLast { it != null }.takeIf { it >= 0 }?.let { i ->
        val p = Offset(x(i), y(values[i]!!))
        drawCircle(color.copy(alpha = 0.25f), 8.dp.toPx(), p)
        drawCircle(Pulse.TextHi, 4.dp.toPx(), p)
        drawCircle(color, 2.5.dp.toPx(), p)
    }
}
