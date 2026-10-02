package com.shail.pulse.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.ArrowDropUp
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shail.pulse.ui.theme.Numeric
import com.shail.pulse.ui.theme.Pulse
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.Instant

/**
 * WHOOP-style dial: full ring with a glowing progress arc and the number in the middle.
 * [fraction] is 0..1 or null when there is no data.
 */
@Composable
fun Dial(
    fraction: Float?,
    value: String,
    suffix: String,
    label: String,
    colors: List<Color>,
    modifier: Modifier = Modifier,
    size: Dp = 104.dp,
    stroke: Dp = 9.dp,
    onClick: (() -> Unit)? = null,
) {
    val appeared = rememberAppeared()
    val p by animateFloatAsState(
        if (appeared) (fraction ?: 0f).coerceIn(0f, 1f) else 0f,
        tween(1400, delayMillis = 120, easing = FastOutSlowInEasing), label = "dial",
    )
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(size), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val sw = stroke.toPx()
                val d = this.size.minDimension - sw
                val tl = Offset((this.size.width - d) / 2, (this.size.height - d) / 2)
                drawArc(Pulse.ink(0.08f), 0f, 360f, false, tl, Size(d, d), style = Stroke(sw))
                if (p > 0.001f) rotate(-90f) {
                    // Soft halo under the arc, then the arc itself.
                    drawArc(
                        colors[0].copy(alpha = 0.18f), 0f, 360f * p, false, tl, Size(d, d),
                        style = Stroke(sw * 2.4f, cap = StrokeCap.Round),
                    )
                    drawArc(
                        Brush.sweepGradient(0f to colors.last(), p.coerceAtLeast(0.01f) to colors[0], 1f to colors[0]),
                        0f, 360f * p, false, tl, Size(d, d), style = Stroke(sw, cap = StrokeCap.Round),
                    )
                }
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    value,
                    color = if (fraction == null) Pulse.TextLo else Pulse.TextHi,
                    fontFamily = Numeric,
                    fontSize = (size.value * 0.30f).sp,
                    lineHeight = (size.value * 0.30f).sp,
                )
                if (suffix.isNotEmpty() && fraction != null) Text(
                    suffix,
                    color = Pulse.TextMid,
                    fontFamily = Numeric,
                    fontSize = (size.value * 0.13f).sp,
                    modifier = Modifier.padding(bottom = (size.value * 0.035f).dp, start = 1.dp),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = Pulse.TextMid)
            if (onClick != null) Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Pulse.TextLo, modifier = Modifier.size(14.dp),
            )
        }
    }
}

/** 0-21 strain bar with today's target band and a marker for where the day stands. */
@Composable
fun StrainGauge(strain: Double, target: ClosedFloatingPointRange<Double>, colors: List<Color>, modifier: Modifier = Modifier) {
    val p = animatedStrain(strain)
    Column(modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(22.dp)) {
            val h = 10.dp.toPx()
            val y = (size.height - h) / 2
            val r = CornerRadius(h / 2)
            drawRoundRect(Pulse.ink(0.07f), Offset(0f, y), Size(size.width, h), r)
            val t0 = (target.start / 21).toFloat() * size.width
            val t1 = (target.endInclusive / 21).toFloat() * size.width
            drawRoundRect(colors[0].copy(alpha = 0.22f), Offset(t0, y), Size(t1 - t0, h), r)
            val x = (p / 21f) * size.width
            drawRoundRect(Brush.horizontalGradient(colors.reversed(), endX = size.width), Offset(0f, y), Size(x, h), r)
            drawCircle(Pulse.Surface, radius = 7.dp.toPx(), center = Offset(x.coerceIn(7.dp.toPx(), size.width - 7.dp.toPx()), size.height / 2))
            drawCircle(colors[0], radius = 4.dp.toPx(), center = Offset(x.coerceIn(7.dp.toPx(), size.width - 7.dp.toPx()), size.height / 2))
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            listOf("0", "7", "14", "21").forEachIndexed { i, t ->
                Text(
                    t, style = MaterialTheme.typography.labelSmall, color = Pulse.TextLo,
                    textAlign = when (i) { 0 -> TextAlign.Start; 3 -> TextAlign.End; else -> TextAlign.Center },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun animatedStrain(target: Double): Float {
    val appeared = rememberAppeared()
    val v by animateFloatAsState(
        if (appeared) target.toFloat().coerceIn(0f, 21f) else 0f,
        tween(1200, delayMillis = 200, easing = FastOutSlowInEasing), label = "strain",
    )
    return v
}

/**
 * One line of the "Key statistics" list: icon, name, today's value and how it compares with the
 * 30-day baseline, like WHOOP's health monitor rows.
 */
@Composable
fun StatRow(
    icon: ImageVector,
    name: String,
    value: String,
    unit: String,
    baseline: String?,
    up: Boolean?,
    good: Boolean?,
    colors: List<Color>,
    onClick: (() -> Unit)? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(icon, colors, size = 36.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(name.uppercase(), style = MaterialTheme.typography.labelSmall, color = Pulse.TextMid)
            if (baseline != null) {
                Spacer(Modifier.height(2.dp))
                Text(baseline, style = MaterialTheme.typography.labelMedium, color = Pulse.TextLo)
            }
        }
        if (up != null) {
            val tint = when (good) {
                true -> Pulse.score(90)[0]
                false -> Pulse.score(40)[0]
                null -> Pulse.TextMid
            }
            Icon(if (up) Icons.Rounded.ArrowDropUp else Icons.Rounded.ArrowDropDown, null, tint = tint, modifier = Modifier.size(24.dp))
        }
        Text(value, color = Pulse.TextHi, fontFamily = Numeric, fontSize = 24.sp)
        if (unit.isNotEmpty()) Text(
            unit, style = MaterialTheme.typography.labelMedium, color = Pulse.TextLo,
            modifier = Modifier.padding(start = 4.dp, top = 6.dp),
        )
    }
}

/** Uppercase section label used between card groups. */
@Composable
fun SectionHeader(text: String, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text.uppercase(), style = MaterialTheme.typography.labelMedium, color = Pulse.TextHi, modifier = Modifier.weight(1f))
        if (action != null) Text(
            action.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = Pulse.Rest[0],
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { onAction?.invoke() }.padding(6.dp),
        )
    }
}

/** Live "Synced 2m ago" chip. The sync icon spins while a sync is in flight; tapping syncs now. */
@Composable
fun SyncChip(syncedAt: Instant?, syncing: Boolean, onClick: () -> Unit) {
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000)
            now = Instant.now()
        }
    }
    val spin = rememberInfiniteTransition(label = "sync")
    val angle by spin.animateFloat(0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart), label = "spin")
    val fresh = syncedAt != null && Duration.between(syncedAt, now) < Duration.ofMinutes(10)
    val dot = if (fresh) Pulse.score(90)[0] else Pulse.Weight[0]
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(Pulse.Surface)
            .border(1.dp, Pulse.Stroke, RoundedCornerShape(50))
            .clickable(enabled = !syncing, onClick = onClick)
            .padding(start = 10.dp, end = 12.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Rounded.Sync, "Sync now", tint = if (syncing) Pulse.Rest[0] else Pulse.TextMid,
            modifier = Modifier.size(15.dp).rotate(if (syncing) -angle else 0f),
        )
        Spacer(Modifier.width(6.dp))
        if (!syncing) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(dot))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            if (syncing) "SYNCING" else ago(syncedAt, now),
            style = MaterialTheme.typography.labelSmall,
            color = Pulse.TextHi,
        )
    }
}

fun ago(t: Instant?, now: Instant = Instant.now()): String {
    if (t == null) return "NOT SYNCED"
    val s = Duration.between(t, now).seconds.coerceAtLeast(0)
    return when {
        s < 60 -> "JUST NOW"
        s < 3600 -> "${s / 60}M AGO"
        s < 86_400 -> "${s / 3600}H AGO"
        else -> "${s / 86_400}D AGO"
    }
}

/** A thin horizontal progress bar for model downloads etc. */
@Composable
fun ThinProgress(progress: Float?, colors: List<Color>, modifier: Modifier = Modifier) {
    val sweep = rememberInfiniteTransition(label = "progress")
    val x by sweep.animateFloat(-0.3f, 1f, infiniteRepeatable(tween(1100, easing = LinearEasing)), label = "x")
    BoxWithConstraints(modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(50)).background(Pulse.ink(0.08f))) {
        val w = maxWidth
        if (progress != null) {
            Box(Modifier.width(w * progress.coerceIn(0f, 1f)).fillMaxHeight().background(Brush.horizontalGradient(colors)))
        } else {
            Box(Modifier.offset(x = w * x).width(w * 0.3f).fillMaxHeight().background(Brush.horizontalGradient(colors)))
        }
    }
}

