package com.shail.pulse.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shail.pulse.data.Goals
import com.shail.pulse.data.History
import com.shail.pulse.data.Insights
import com.shail.pulse.data.Metric
import com.shail.pulse.data.MetricGroup
import com.shail.pulse.data.Mover
import com.shail.pulse.data.Periods
import com.shail.pulse.data.Range
import com.shail.pulse.ui.components.BandSpark
import com.shail.pulse.ui.components.BigValue
import com.shail.pulse.ui.components.DeltaChip
import com.shail.pulse.ui.components.EnterAnimated
import com.shail.pulse.ui.components.GlassCard
import com.shail.pulse.ui.components.IconBadge
import com.shail.pulse.ui.components.SegmentedControl
import com.shail.pulse.ui.components.TrendChart
import com.shail.pulse.ui.displayUnit
import com.shail.pulse.ui.format
import com.shail.pulse.ui.formatDelta
import com.shail.pulse.ui.theme.Numeric
import com.shail.pulse.ui.theme.Pulse
import kotlin.math.roundToInt

/**
 * Every metric in Trends order, shown under its [MetricGroup] heading. Diastolic pressure rides along
 * on the systolic card, so blood pressure reads as one pair.
 */
val TrendMetrics = (Metric.entries - Metric.BP_DIASTOLIC).sortedBy { it.group.ordinal }

fun goalFor(m: Metric, g: Goals): Double? = when (m) {
    Metric.STEPS -> g.steps.toDouble()
    Metric.ACTIVE_KCAL -> g.activeKcal.toDouble()
    Metric.EXERCISE -> g.exerciseMin.toDouble()
    Metric.SLEEP -> g.sleepHours
    else -> null
}

@Composable
fun TrendsScreen(
    h: History,
    goals: Goals,
    range: Range,
    bottomInset: Dp,
    onRange: (Range) -> Unit,
    onOpenMetric: (Metric) -> Unit,
) {
    val all = TrendMetrics.filter { h.has(it) }
    var group by rememberSaveable { mutableStateOf<MetricGroup?>(null) }
    val metrics = all.filter { group == null || it.group == group }
    val groups = all.map { it.group }.distinct()
    Box(Modifier.fillMaxSize().background(Pulse.Bg)) {
        AmbientGlow(Pulse.Exercise[1])
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomInset + 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { Spacer(Modifier.statusBarsPadding()) }
            item {
                Column(Modifier.padding(top = 8.dp)) {
                    Text(range.caption.uppercase(), style = MaterialTheme.typography.labelMedium, color = Pulse.TextLo)
                    Spacer(Modifier.height(4.dp))
                    Text("Trends", style = MaterialTheme.typography.headlineLarge, color = Pulse.TextHi)
                }
            }
            item { SegmentedControl(Range.available(h), range, { it.label }, onRange) }
            if (groups.size > 1) item {
                // Filter chips: jump straight to one area instead of scrolling the whole list.
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item { FilterChip("All", group == null) { group = null } }
                    items(groups) { g -> FilterChip(g.label, group == g) { group = g } }
                }
            }
            if (metrics.isEmpty()) item {
                GlassCard { Text("No data yet. Once Health Connect has records, your trends will appear here.", color = Pulse.TextMid) }
            }
            if (group == null) {
                val movers = Insights.movers(h, all, range)
                if (movers.isNotEmpty()) item { MoversCard(movers, onOpenMetric) }
            }
            metrics.groupBy { it.group }.forEach { (g, list) ->
                item(key = "group-${g.name}") { SectionTitle(g.label) }
                items(list, key = { it.name }) { m ->
                    key(range) {
                        EnterAnimated(metrics.indexOf(m).coerceAtMost(4)) {
                            TrendRow(h, m, range) { onOpenMetric(m) }
                        }
                    }
                }
            }
            item {
                Text(
                    "Shaded band = your normal range (30-day mean ± 1 SD)",
                    style = MaterialTheme.typography.labelSmall, color = Pulse.TextLo,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                )
            }
        }
        StatusBarScrim()
    }
}

@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label,
        style = MaterialTheme.typography.labelLarge,
        color = if (selected) Pulse.Bg else Pulse.TextMid,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) Pulse.TextHi else Pulse.Surface)
            .border(1.dp, if (selected) Pulse.TextHi else Pulse.Stroke, RoundedCornerShape(50))
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

/** The metrics that changed most against the period before, relative to how much each usually varies. */
@Composable
private fun MoversCard(movers: List<Mover>, onOpen: (Metric) -> Unit) {
    GlassCard(accent = Pulse.Exercise) {
        CardLabel("Biggest movers")
        Text(
            "Largest change vs the period before, relative to how much each metric usually varies",
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp), color = Pulse.TextLo,
        )
        movers.forEachIndexed { i, mv ->
            if (i > 0) HorizontalDivider(color = Pulse.Stroke)
            Row(
                Modifier.fillMaxWidth().clickable { onOpen(mv.metric) }.padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(Pulse.metric(mv.metric)[0]))
                Spacer(Modifier.width(10.dp))
                Text(mv.metric.title, style = MaterialTheme.typography.labelLarge, color = Pulse.TextHi, modifier = Modifier.weight(1f), maxLines = 1)
                DeltaFor(mv.metric, mv.delta)
            }
        }
    }
}

/** One compact row: name, a sparkline with your normal band, the period average and its change. */
@Composable
private fun TrendRow(h: History, m: Metric, range: Range, onClick: () -> Unit) {
    val colors = Pulse.metric(m)
    val stats = Periods.stats(h, m, range)
    val days = range.span(h).coerceAtMost(365)
    // A daily total for today is still growing, so it would read as a sharp drop at the end of the line.
    val end = if (m.additive && h.last == java.time.LocalDate.now()) h.last.minusDays(1) else h.last
    val values = (days - 1 downTo 0).map { h.value(m, end.minusDays(it)) }
    val band = Insights.band(h, m, h.last)
    val bp = m == Metric.BP_SYSTOLIC
    val value = when {
        stats.average == null -> "--"
        bp -> Periods.stats(h, Metric.BP_DIASTOLIC, range).average?.let { "${stats.average.roundToInt()}/${it.roundToInt()}" } ?: m.format(stats.average)
        else -> m.format(stats.average)
    }
    GlassCard(onClick = onClick, padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.width(104.dp)) {
                Text(if (bp) "Blood pressure" else m.title, style = MaterialTheme.typography.labelLarge, color = Pulse.TextHi, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (m.additive) "Daily avg" else "Average", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp), color = Pulse.TextLo)
            }
            Box(Modifier.weight(1f).padding(horizontal = 8.dp)) { BandSpark(values, band, colors[0], height = 30.dp) }
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.widthIn(min = 72.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(value, fontFamily = Numeric, fontSize = 19.sp, color = Pulse.TextHi, maxLines = 1)
                    if (m.displayUnit.isNotEmpty() && m.displayUnit != "steps") Text(" ${m.displayUnit}", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp), color = Pulse.TextLo, modifier = Modifier.padding(bottom = 2.dp), maxLines = 1)
                }
                DeltaFor(m, stats.delta)
            }
        }
    }
}

@Composable
fun DeltaFor(m: Metric, delta: Double?) {
    if (delta == null) return
    val tiny = when (m.decimals) { 0 -> kotlin.math.abs(delta) < 0.5; else -> kotlin.math.abs(delta) < 0.05 }
    if (tiny) {
        Text("No change", style = MaterialTheme.typography.labelMedium, color = Pulse.TextLo)
        return
    }
    val up = delta > 0
    DeltaChip(m.formatDelta(delta), up, m.higherIsBetter?.let { it == up })
}
