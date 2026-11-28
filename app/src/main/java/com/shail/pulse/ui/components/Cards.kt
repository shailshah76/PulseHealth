package com.shail.pulse.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shail.pulse.ui.theme.Numeric
import com.shail.pulse.ui.theme.Pulse

private val CardShape = RoundedCornerShape(20.dp)

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    accent: List<Color>? = null,
    padding: Dp = 20.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(CardShape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .background(Pulse.Surface)
            .drawBehind {
                // A faint wash of the card's colour from the top-right corner keeps cards identifiable on the flat canvas.
                if (accent != null) drawCircle(
                    Brush.radialGradient(
                        listOf(accent[0].copy(alpha = 0.07f), Color.Transparent),
                        center = Offset(size.width, 0f),
                        radius = size.width * 0.6f,
                    ),
                    radius = size.width * 0.6f,
                    center = Offset(size.width, 0f),
                )
            }
            .border(1.dp, Pulse.Stroke, CardShape)
            .padding(padding),
        content = content,
    )
}

@Composable
fun IconBadge(icon: ImageVector, colors: List<Color>, size: Dp = 34.dp) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.linearGradient(colors.map { it.copy(alpha = 0.22f) })),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = colors[0], modifier = Modifier.size(size * 0.55f))
    }
}

@Composable
fun CardHeader(icon: ImageVector, title: String, colors: List<Color>, trailing: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconBadge(icon, colors)
        Spacer(Modifier.width(12.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = Pulse.TextHi, modifier = Modifier.weight(1f))
        if (trailing != null) {
            Text(trailing, style = MaterialTheme.typography.labelMedium, color = Pulse.TextLo)
        }
    }
}

@Composable
fun BigValue(value: String, unit: String, modifier: Modifier = Modifier, size: Int = 34) {
    Row(modifier, verticalAlignment = Alignment.Bottom) {
        Text(
            value,
            color = Pulse.TextHi,
            fontSize = (size * 1.1f).sp,
            fontFamily = Numeric,
            fontWeight = FontWeight.Bold,
            lineHeight = (size * 1.1f).sp,
        )
        if (unit.isNotEmpty()) {
            Spacer(Modifier.width(5.dp))
            Text(
                unit,
                color = Pulse.TextMid,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(bottom = (size / 9).dp),
            )
        }
    }
}

@Composable
fun MiniStat(label: String, value: String, color: Color = Pulse.TextHi) {
    Column {
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = Pulse.TextLo)
        Spacer(Modifier.padding(top = 3.dp))
        Text(value, style = MaterialTheme.typography.titleMedium, color = color)
    }
}

@Composable
fun MetricTile(
    icon: ImageVector,
    label: String,
    value: String,
    unit: String,
    colors: List<Color>,
    modifier: Modifier = Modifier,
    footnote: String? = null,
    onClick: (() -> Unit)? = null,
) {
    GlassCard(modifier, accent = colors, padding = 18.dp, onClick = onClick) {
        IconBadge(icon, colors)
        Spacer(Modifier.padding(top = 14.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = Pulse.TextMid)
        Spacer(Modifier.padding(top = 4.dp))
        BigValue(value, unit, size = 26)
        if (footnote != null) {
            Spacer(Modifier.padding(top = 4.dp))
            Text(footnote, style = MaterialTheme.typography.labelSmall, color = Pulse.TextLo)
        }
    }
}

@Composable
fun LegendDot(color: Color, label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelMedium, color = Pulse.TextMid, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.labelLarge, color = Pulse.TextHi)
    }
}

/** Fades and lifts content in, staggered by [index]. */
@Composable
fun EnterAnimated(index: Int, content: @Composable () -> Unit) {
    val appeared = rememberAppeared()
    val t by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(600, delayMillis = 70 * index.coerceAtMost(4), easing = FastOutSlowInEasing),
        label = "enter",
    )
    // A Column, not a Box: sections like "Key statistics" put a heading above their card, and a Box
    // would stack the two on top of each other, hiding the heading.
    Column(
        Modifier.graphicsLayer {
            alpha = t
            translationY = (1f - t) * 40.dp.toPx()
        }
    ) { content() }
}

@Composable
fun <T> SegmentedControl(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50))
            .background(Pulse.Surface)
            .border(1.dp, Pulse.Stroke, RoundedCornerShape(50))
            .padding(4.dp),
    ) {
        options.forEach { o ->
            val active = o == selected
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .background(if (active) Pulse.SurfaceHi else Color.Transparent)
                    .then(if (active) Modifier.border(1.dp, Pulse.ink(0.08f), RoundedCornerShape(50)) else Modifier)
                    .selectable(selected = active, role = Role.Tab) { onSelect(o) }
                    .padding(horizontal = 2.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                // Four or more options get the smaller label so they fit on one line on narrow phones.
                Text(
                    label(o),
                    style = if (options.size >= 4) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                    color = if (active) Pulse.TextHi else Pulse.TextLo,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** "▲ 4.2%" style chip. [good] decides green vs red; null renders neutral. */
@Composable
fun DeltaChip(text: String, up: Boolean, good: Boolean?) {
    val color = when (good) {
        true -> Pulse.score(90)[0]
        false -> Pulse.score(40)[0]
        null -> Pulse.TextMid
    }
    Text(
        (if (up) "▲ " else "▼ ") + text,
        style = MaterialTheme.typography.labelMedium,
        color = color,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

@Composable
fun ContributorRow(name: String, detail: String, score: Int) {
    val colors = Pulse.score(score)
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(name, style = MaterialTheme.typography.labelLarge, color = Pulse.TextHi, modifier = Modifier.weight(1f))
            Text(score.toString(), style = MaterialTheme.typography.labelLarge, color = colors[0])
        }
        Spacer(Modifier.padding(top = 2.dp))
        Text(detail, style = MaterialTheme.typography.labelSmall, color = Pulse.TextLo)
        Spacer(Modifier.padding(top = 6.dp))
        SegmentBar(listOf(score.toFloat() to colors[0], (100 - score).toFloat() to Pulse.ink(0.06f)), height = 5.dp)
    }
}
