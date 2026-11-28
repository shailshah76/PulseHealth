package com.shail.pulse.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shail.pulse.data.History
import com.shail.pulse.data.Insights
import com.shail.pulse.data.Metric
import com.shail.pulse.ui.components.BandChart
import com.shail.pulse.ui.components.BpChart
import com.shail.pulse.ui.components.GlassCard
import com.shail.pulse.ui.components.RangeStrip
import com.shail.pulse.ui.components.SkinStrip
import com.shail.pulse.ui.format
import com.shail.pulse.ui.shortDate
import com.shail.pulse.ui.theme.Numeric
import com.shail.pulse.ui.theme.Pulse
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

/** Last night's vitals against your range and the typical adult range, plus blood pressure and body. */
@Composable
fun VitalsScreen(h: History, onBack: () -> Unit, onOpenMetric: (Metric) -> Unit) {
    val date = h.last
    Box(Modifier.fillMaxSize().background(Pulse.Bg)) {
        AmbientGlow(Pulse.Oxygen[0])
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item { Spacer(Modifier.statusBarsPadding()) }
            item { ScreenTitle("Vitals & body", onBack) }
            item { LastNightCard(h, date, onOpenMetric) }
            if (h.has(Metric.SKIN_TEMP)) item { SkinTempCard(h, date) { onOpenMetric(Metric.SKIN_TEMP) } }
            if (h.has(Metric.BP_SYSTOLIC) && h.has(Metric.BP_DIASTOLIC)) item { BloodPressureSection(h, date) { onOpenMetric(Metric.BP_SYSTOLIC) } }
            if (h.has(Metric.WEIGHT)) item { WeightCard(h, date) { onOpenMetric(Metric.WEIGHT) } }
            if (!h.has(Metric.SKIN_TEMP) && !h.has(Metric.BP_SYSTOLIC) && !h.has(Metric.WEIGHT) && Insights.vitals(h, date).readings.isEmpty()) item {
                GlassCard {
                    Text(
                        "No vitals or body readings yet. They appear here once a tracker, scale or blood pressure cuff writes to Health Connect.",
                        style = MaterialTheme.typography.bodyMedium, color = Pulse.TextMid,
                    )
                }
            }
            item { Spacer(Modifier.navigationBarsPadding()) }
        }
        StatusBarScrim()
    }
}

@Composable
fun ScreenTitle(title: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
        CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, onClick = onBack)
        Spacer(Modifier.width(14.dp))
        Text(title, style = MaterialTheme.typography.headlineMedium, color = Pulse.TextHi)
    }
}

private data class VitalSpec(val m: Metric, val name: String, val min: Double, val max: Double, val typical: ClosedFloatingPointRange<Double>, val ticks: List<Double>)

private val VITAL_SPECS = listOf(
    VitalSpec(Metric.SPO2, "Blood oxygen", 88.0, 100.0, 95.0..100.0, listOf(90.0, 95.0, 100.0)),
    VitalSpec(Metric.RESP_RATE, "Breathing rate", 8.0, 24.0, 12.0..20.0, listOf(12.0, 16.0, 20.0)),
    VitalSpec(Metric.RESTING_HR, "Resting heart rate", 40.0, 95.0, 50.0..80.0, listOf(50.0, 60.0, 70.0, 80.0, 90.0)),
    VitalSpec(Metric.HRV, "Heart rate variability", 10.0, 110.0, 20.0..70.0, listOf(20.0, 40.0, 60.0, 80.0, 100.0)),
)

@Composable
private fun LastNightCard(h: History, date: LocalDate, onOpen: (Metric) -> Unit) {
    val check = Insights.vitals(h, date)
    val specs = VITAL_SPECS.filter { s -> check.readings.any { it.metric == s.m } }
    if (specs.isEmpty()) return
    GlassCard(accent = if (check.flagged) Pulse.Weight else Pulse.Oxygen) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CardLabel("Last night", Modifier.weight(1f))
            Pill(
                if (check.outOfRange.isEmpty()) "Nothing unusual" else "${check.outOfRange.size} unusual",
                if (check.outOfRange.isEmpty()) Pulse.score(90)[0] else Pulse.score(60)[0],
            )
        }
        Spacer(Modifier.height(4.dp))
        Text("Colour shows your 30-day range, grey the typical adult range.", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp), color = Pulse.TextLo)
        specs.forEach { s ->
            val r = check.readings.first { it.metric == s.m }
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = Pulse.Stroke)
            Column(Modifier.padding(top = 10.dp).fillMaxWidth().clickable { onOpen(s.m) }) {
                Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.fillMaxWidth()) {
                    Text(s.name.uppercase(), style = MaterialTheme.typography.labelSmall, color = Pulse.TextMid, modifier = Modifier.weight(1f))
                    Text(s.m.format(r.value), fontFamily = Numeric, fontSize = 20.sp, color = Pulse.TextHi)
                    Text(" ${s.m.unit}", style = MaterialTheme.typography.labelMedium, color = Pulse.TextLo)
                }
                Spacer(Modifier.height(4.dp))
                RangeStrip(r.value, s.min, s.max, Pulse.metric(s.m)[0], mine = r.band, typical = s.typical, ticks = s.ticks)
                Text(vitalNote(h, s.m, date), style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp), color = Pulse.TextLo)
            }
        }
    }
}

private fun vitalNote(h: History, m: Metric, date: LocalDate): String {
    val month = (0L..29L).mapNotNull { h.value(m, date.minusDays(it)) }
    return when (m) {
        Metric.SPO2 -> "${month.count { it < 94 }} nights under 94% in the last 30"
        Metric.RESP_RATE -> "Very stable for most people; a jump of 1.5+ is worth noticing"
        Metric.RESTING_HR -> {
            val b = Insights.band(h, m, date)
            val steady = b?.let { band -> (0L..29L).takeWhile { h.value(m, date.minusDays(it))?.let { v -> v <= band.hi } ?: true }.size }
            when (steady) {
                null -> "Lowest during sleep"
                0 -> "Above your usual range today"
                else -> "Within your range for $steady day${if (steady == 1) "" else "s"}"
            }
        }
        Metric.HRV -> "Higher than your usual generally means better recovery"
        else -> ""
    }
}

@Composable
private fun SkinTempCard(h: History, date: LocalDate, onClick: () -> Unit) {
    val values = (29 downTo 0).map { h.value(Metric.SKIN_TEMP, date.minusDays(it.toLong())) }
    val latest = Insights.latest(h, Metric.SKIN_TEMP, date)
    val warm = values.withIndex().filter { (it.value ?: 0.0) >= 0.5 }
    GlassCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.Bottom) {
            CardLabel("Skin temperature", Modifier.weight(1f))
            Text(latest?.let { Metric.SKIN_TEMP.format(it.value) } ?: "--", fontFamily = Numeric, fontSize = 20.sp, color = Pulse.TextHi)
            Text(" °C vs baseline", style = MaterialTheme.typography.labelMedium, color = Pulse.TextLo)
        }
        Spacer(Modifier.height(10.dp))
        SkinStrip(values)
        Spacer(Modifier.height(6.dp))
        val note = if (warm.isEmpty()) "No warm nights (+0.5 °C or more) in the last 30 days."
        else {
            val lastWarm = date.minusDays((29 - warm.last().index).toLong())
            val rhrRose = Insights.band(h, Metric.RESTING_HR, lastWarm)?.let { b -> (h.value(Metric.RESTING_HR, lastWarm) ?: 0.0) > b.hi } == true
            "${warm.size} warm night${if (warm.size == 1) "" else "s"} in 30 days, the latest ${lastWarm.shortDate()}. " +
                if (rhrRose) "Resting heart rate rose with it, so it may be worth watching." else "Resting heart rate didn't rise with it, so it was likely the room."
        }
        Text(note, style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.2.sp), color = Pulse.TextMid)
    }
}

@Composable
private fun BloodPressureSection(h: History, date: LocalDate, onClick: () -> Unit) {
    val days = (89 downTo 0).map { date.minusDays(it.toLong()) }
    val readings = days.mapNotNull { d ->
        val s = h.value(Metric.BP_SYSTOLIC, d)
        val di = h.value(Metric.BP_DIASTOLIC, d)
        if (s != null && di != null) s to di else null
    }
    val sys = Insights.latest(h, Metric.BP_SYSTOLIC, date)
    val dia = sys?.let { h.value(Metric.BP_DIASTOLIC, it.date) }
    GlassCard(accent = Pulse.Heart, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CardLabel("Blood pressure", Modifier.weight(1f))
            if (sys != null && dia != null) bpCategory(sys.value, dia).let { (label, c) -> Pill(label, c) }
        }
        if (sys != null && dia != null) {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text("${sys.value.roundToInt()}/${dia.roundToInt()}", fontFamily = Numeric, fontSize = 36.sp, color = Pulse.TextHi)
                Text("  mmHg · ${sys.date.shortDate()}", style = MaterialTheme.typography.labelMedium, color = Pulse.TextLo, modifier = Modifier.padding(bottom = 5.dp))
            }
        }
        if (readings.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            BpChart(readings)
            val month = readings.takeLast(30)
            val normal = month.count { (s, d) -> s < 120 && d < 80 }
            Spacer(Modifier.height(8.dp))
            Text(
                "${readings.size} reading day${if (readings.size == 1) "" else "s"} in 90 days, $normal of the last ${month.size} normal. " +
                    "Measuring seated at the same time each morning makes the trend more reliable.",
                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.2.sp), color = Pulse.TextMid,
            )
        }
    }
}

@Composable
private fun WeightCard(h: History, date: LocalDate, onClick: () -> Unit) {
    val latest = Insights.latest(h, Metric.WEIGHT, date) ?: return
    val dates = (89 downTo 0).map { date.minusDays(it.toLong()) }
    val split = Insights.weightSplit(h, date)
    GlassCard(accent = Pulse.Weight, onClick = onClick) {
        Row(verticalAlignment = Alignment.Bottom) {
            CardLabel("Weight", Modifier.weight(1f))
            Text(Metric.WEIGHT.format(latest.value), fontFamily = Numeric, fontSize = 20.sp, color = Pulse.TextHi)
            Text(" kg", style = MaterialTheme.typography.labelMedium, color = Pulse.TextLo)
        }
        Spacer(Modifier.height(8.dp))
        BandChart(dates.map { h.value(Metric.WEIGHT, it) }, dates.map { Insights.band(h, Metric.WEIGHT, it) }, Pulse.Weight[0], height = 120.dp)
        if (split != null) {
            Spacer(Modifier.height(10.dp))
            val sign = if (split.total >= 0) "+" else "−"
            CardLabel("Where the $sign${"%.1f".format(abs(split.total))} kg went · 30 days", color = Pulse.TextLo)
            if (split.fat != null && split.lean != null && (abs(split.fat) + abs(split.lean)) > 0.05) {
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth().height(12.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    Box(Modifier.weight(abs(split.fat).toFloat().coerceAtLeast(0.01f)).height(12.dp).clip(RoundedCornerShape(4.dp)).background(Pulse.Weight[0]))
                    Box(Modifier.weight(abs(split.lean).toFloat().coerceAtLeast(0.01f)).height(12.dp).clip(RoundedCornerShape(4.dp)).background(Pulse.Weight[1].copy(alpha = 0.6f)))
                }
                Spacer(Modifier.height(4.dp))
                Row {
                    Text(
                        "Fat ${signed(split.fat)} kg" + (split.bodyFat?.let { " · body fat ${"%.1f".format(it)}%" } ?: ""),
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp), color = Pulse.TextMid, modifier = Modifier.weight(1f),
                    )
                    Text("Lean ${signed(split.lean)} kg", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp), color = Pulse.TextMid)
                }
            } else {
                Spacer(Modifier.height(4.dp))
                Text("Log body fat from a smart scale to see how much was fat and how much lean.", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp), color = Pulse.TextLo)
            }
        }
    }
}

private fun signed(v: Double) = (if (v >= 0) "+" else "−") + "%.1f".format(abs(v))
