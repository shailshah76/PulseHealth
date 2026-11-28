package com.shail.pulse.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shail.pulse.data.Goals
import com.shail.pulse.data.History
import com.shail.pulse.data.Metric
import com.shail.pulse.data.MetricGroup
import com.shail.pulse.data.Periods
import com.shail.pulse.data.Range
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
    val metrics = TrendMetrics.filter { h.has(it) }
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().background(Pulse.Bg)) {
        AmbientGlow(Pulse.Exercise[1])
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomInset + 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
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
            if (metrics.isEmpty()) item {
                GlassCard { Text("No data yet. Once Health Connect has records, your trends will appear here.", color = Pulse.TextMid) }
            }
            // A heading per group keeps the longer list easy to scan.
            metrics.groupBy { it.group }.forEach { (group, list) ->
                item(key = "group-${group.name}") { SectionTitle(group.label) }
                items(list, key = { it.name }) { m ->
                    key(range) {
                        EnterAnimated(metrics.indexOf(m).coerceAtMost(4)) {
                            TrendCard(h, m, range, goalFor(m, goals)) { onOpenMetric(m) }
                        }
                    }
                }
            }
        }
        StatusBarScrim()
    }
}

@Composable
private fun TrendCard(h: History, m: Metric, range: Range, goal: Double?, onClick: () -> Unit) {
    val colors = Pulse.metric(m)
    val stats = Periods.stats(h, m, range)
    val buckets = Periods.buckets(h, m, range)
    val bp = m == Metric.BP_SYSTOLIC
    val diastolic = if (bp) Periods.stats(h, Metric.BP_DIASTOLIC, range).average else null
    GlassCard(accent = colors, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(metricIcon(m), colors)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(if (bp) "Blood pressure" else m.title, style = MaterialTheme.typography.titleMedium, color = Pulse.TextHi)
                Text(
                    when {
                        bp -> "Average · chart shows systolic"
                        m.additive -> "Daily average"
                        else -> "Average"
                    },
                    style = MaterialTheme.typography.labelSmall, color = Pulse.TextLo,
                )
            }
            DeltaFor(m, stats.delta)
        }
        Spacer(Modifier.height(14.dp))
        val value = when {
            stats.average == null -> "--"
            bp && diastolic != null -> "${stats.average.roundToInt()}/${diastolic.roundToInt()}"
            else -> m.format(stats.average)
        }
        BigValue(value, m.displayUnit, size = 30)
        Spacer(Modifier.height(16.dp))
        TrendChart(
            buckets, m.style, colors,
            goal = goal,
            labelEvery = Periods.labelEvery(range, buckets.size),
            chartHeight = 110.dp,
        )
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
