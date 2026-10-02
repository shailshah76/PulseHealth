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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shail.pulse.data.Bucket
import com.shail.pulse.data.Goals
import com.shail.pulse.data.History
import com.shail.pulse.data.Metric
import com.shail.pulse.data.Profile
import com.shail.pulse.ui.components.FactorBars
import com.shail.pulse.ui.components.ProfileEditor
import com.shail.pulse.data.Periods
import com.shail.pulse.data.Range
import com.shail.pulse.data.Scores
import com.shail.pulse.data.SleepStage
import com.shail.pulse.ui.components.BigValue
import com.shail.pulse.ui.components.ContributorRow
import com.shail.pulse.ui.components.GlassCard
import com.shail.pulse.ui.components.LegendDot
import com.shail.pulse.ui.components.SegmentBar
import com.shail.pulse.ui.components.SegmentedControl
import com.shail.pulse.ui.components.TrendChart
import com.shail.pulse.ui.components.stageColor
import com.shail.pulse.ui.displayUnit
import com.shail.pulse.ui.format
import com.shail.pulse.ui.hoursMinutes
import com.shail.pulse.ui.theme.Pulse
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun MetricDetailScreen(
    h: History,
    metric: Metric,
    goals: Goals,
    range: Range,
    onRange: (Range) -> Unit,
    onBack: () -> Unit,
    onOpenDay: (LocalDate) -> Unit,
    onAskCoach: (String) -> Unit,
    profile: Profile,
    onProfile: ((Profile) -> Profile) -> Unit,
) {
    val colors = Pulse.metric(metric)
    val buckets = Periods.buckets(h, metric, range)
    val stats = Periods.stats(h, metric, range)
    var selected by remember(range, metric) { mutableStateOf<Int?>(null) }
    val goal = goalFor(metric, goals)

    Box(Modifier.fillMaxSize().background(Pulse.Bg)) {
        AmbientGlow(colors[0])
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item { Spacer(Modifier.statusBarsPadding()) }
            item {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                    CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, onClick = onBack)
                    Spacer(Modifier.width(14.dp))
                    Text(metric.title, style = MaterialTheme.typography.headlineMedium, color = Pulse.TextHi, modifier = Modifier.weight(1f))
                    Pill("✦ Ask Coach", Pulse.Rest[0], onClick = {
                        onAskCoach("What stands out in my ${metric.title.lowercase()} over the ${range.caption.lowercase()}, and what should I do about it?")
                    })
                }
            }
            if (metric == Metric.HEALTH_AGE && h.healthAge.isEmpty()) item { DetailsCard(h, profile, onProfile) }
            item { SegmentedControl(Range.entries, range, { it.label }, onRange) }
            item {
                GlassCard(accent = colors) {
                    val sel = selected?.let { buckets.getOrNull(it) }
                    Text(
                        (sel?.let { bucketTitle(it, range) } ?: "${if (metric.additive) "Daily average" else "Average"} · ${range.caption.lowercase()}")
                            .uppercase(),
                        style = MaterialTheme.typography.labelSmall, color = Pulse.TextLo,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        val v = if (sel != null) sel.value else stats.average
                        BigValue(v?.let { metric.format(it) } ?: "--", metric.displayUnit, Modifier.weight(1f), size = 40)
                        if (sel == null) DeltaFor(metric, stats.delta)
                    }
                    if (sel == null && stats.previousAverage != null) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "vs ${metric.format(stats.previousAverage)} ${metric.displayUnit} the period before",
                            style = MaterialTheme.typography.labelSmall, color = Pulse.TextLo,
                        )
                    }
                    Spacer(Modifier.height(20.dp))
                    TrendChart(
                        buckets, metric.style, colors,
                        goal = goal,
                        selected = selected,
                        onSelect = { selected = it },
                        labelEvery = Periods.labelEvery(range),
                        chartHeight = 210.dp,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text("Tap or drag on the chart to inspect", style = MaterialTheme.typography.labelSmall, color = Pulse.TextLo)
                }
            }
            item { StatsGrid(metric, stats.average, stats.min, stats.max, stats.total, stats.daysWithData, range) }
            if (metric == Metric.SLEEP || metric == Metric.SLEEP_SCORE) item { SleepBreakdown(h, range) }
            if (metric == Metric.REST_SCORE) item { RestBreakdown(h, range) }
            if (metric == Metric.HEALTH_AGE) {
                val day = selected?.let { buckets.getOrNull(it) }?.end ?: h.last
                val age = h.healthAge[day] ?: h.healthAge[h.last]
                if (age != null) item {
                    GlassCard(accent = Pulse.Rest) {
                        Text("WHAT'S MOVING IT", style = MaterialTheme.typography.labelMedium, color = Pulse.TextHi)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Actual age ${"%.1f".format(age.chronological)} · Health Age ${"%.1f".format(age.age)}",
                            style = MaterialTheme.typography.labelMedium, color = Pulse.TextLo,
                        )
                        Spacer(Modifier.height(14.dp))
                        FactorBars(age.factors)
                    }
                }
                if (h.healthAge.isNotEmpty()) item { DetailsCard(h, profile, onProfile) }
            }
            explainer(metric)?.let { text -> item { Explainer(text) } }
            item { HistoryList(h, metric, range, onOpenDay) }
            item { Spacer(Modifier.navigationBarsPadding()) }
        }
        StatusBarScrim()
    }
}

private fun bucketTitle(b: Bucket, r: Range): String {
    val l = Locale.getDefault()
    return when (r) {
        Range.WEEK, Range.MONTH -> b.start.format(DateTimeFormatter.ofPattern("EEEE, MMM d", l))
        Range.QUARTER -> "Week of " + b.start.format(DateTimeFormatter.ofPattern("MMM d", l)) + " · daily avg"
        Range.YEAR -> b.start.format(DateTimeFormatter.ofPattern("MMMM yyyy", l)) + " · daily avg"
    }
}

@Composable
private fun StatsGrid(
    m: Metric, avg: Double?, min: com.shail.pulse.data.DayValue?, max: com.shail.pulse.data.DayValue?,
    total: Double, days: Int, r: Range,
) {
    val fmt = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
    GlassCard {
        Row {
            Stat("Highest", max?.let { m.format(it.value) } ?: "--", max?.date?.format(fmt), Modifier.weight(1f))
            Stat("Lowest", min?.let { m.format(it.value) } ?: "--", min?.date?.format(fmt), Modifier.weight(1f))
        }
        Spacer(Modifier.height(16.dp))
        Row {
            if (m.additive) {
                Stat("Total", m.format(total), m.unit, Modifier.weight(1f))
            } else {
                Stat("Average", avg?.let { m.format(it) } ?: "--", m.displayUnit.ifEmpty { null }, Modifier.weight(1f))
            }
            Stat("Days tracked", "$days", "of ${r.days}", Modifier.weight(1f))
        }
    }
}

@Composable
private fun Stat(label: String, value: String, sub: String?, modifier: Modifier) {
    Column(modifier) {
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = Pulse.TextLo)
        Spacer(Modifier.height(4.dp))
        Text(value, style = MaterialTheme.typography.headlineMedium, color = Pulse.TextHi)
        if (sub != null) Text(sub, style = MaterialTheme.typography.labelSmall, color = Pulse.TextLo)
    }
}

@Composable
private fun SleepBreakdown(h: History, r: Range) {
    val nights = h.nights.values.filter { !it.wakeDate.isBefore(h.last.minusDays(r.days - 1)) && it.hasStages }
    if (nights.isEmpty()) return
    val zone = ZoneId.systemDefault()
    fun avgMin(sel: (com.shail.pulse.data.SleepNight) -> Long) = nights.map(sel).average().toLong()
    // Average clock times, handling bedtimes either side of midnight.
    fun avgClock(times: List<LocalTime>, shift: Boolean): String {
        val mins = times.map { t -> t.toSecondOfDay() / 60 + if (shift && t.hour < 12) 1440 else 0 }
        val m = (mins.average().toLong() % 1440 + 1440) % 1440
        return LocalTime.of((m / 60).toInt(), (m % 60).toInt()).format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()))
    }
    val bed = avgClock(nights.map { it.start.atZone(zone).toLocalTime() }, shift = true)
    val wake = avgClock(nights.map { it.end.atZone(zone).toLocalTime() }, shift = false)
    val stages = mapOf(
        SleepStage.AWAKE to avgMin { it.awakeMin }, SleepStage.REM to avgMin { it.remMin },
        SleepStage.LIGHT to avgMin { it.lightMin }, SleepStage.DEEP to avgMin { it.deepMin },
    )
    GlassCard(accent = Pulse.Sleep) {
        Text("Average night", style = MaterialTheme.typography.titleMedium, color = Pulse.TextHi)
        Spacer(Modifier.height(14.dp))
        Row {
            Stat("Bedtime", bed, null, Modifier.weight(1f))
            Stat("Wake up", wake, null, Modifier.weight(1f))
        }
        Spacer(Modifier.height(18.dp))
        SegmentBar(SleepStage.entries.map { stages.getValue(it).toFloat() to stageColor(it) })
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LegendDot(Pulse.StageDeep, "Deep", Duration.ofMinutes(stages.getValue(SleepStage.DEEP)).hoursMinutes())
                LegendDot(Pulse.StageLight, "Light", Duration.ofMinutes(stages.getValue(SleepStage.LIGHT)).hoursMinutes())
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LegendDot(Pulse.StageRem, "REM", Duration.ofMinutes(stages.getValue(SleepStage.REM)).hoursMinutes())
                LegendDot(Pulse.StageAwake, "Awake", Duration.ofMinutes(stages.getValue(SleepStage.AWAKE)).hoursMinutes())
            }
        }
    }
}

@Composable
private fun RestBreakdown(h: History, r: Range) {
    val scores = h.rest.filterKeys { !it.isBefore(h.last.minusDays(r.days - 1)) }.values
    if (scores.isEmpty()) return
    val byName = scores.flatMap { it.contributors }.groupBy { it.name }
    GlassCard(accent = Pulse.Rest) {
        Text("Average contributors", style = MaterialTheme.typography.titleMedium, color = Pulse.TextHi)
        Spacer(Modifier.height(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            byName.forEach { (name, list) ->
                ContributorRow(name, "Based on ${list.size} days", list.map { it.score }.average().toInt())
            }
        }
        Spacer(Modifier.height(16.dp))
        val dist = listOf("Primed", "Ready", "Fair", "Take it easy").map { name ->
            name to scores.count { Scores.label(it.score) == name }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            dist.forEach { (name, count) ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$count", style = MaterialTheme.typography.titleLarge, color = Pulse.TextHi)
                    Text(name, style = MaterialTheme.typography.labelSmall, color = Pulse.TextLo)
                }
            }
        }
    }
}

private fun explainer(m: Metric): String? = when (m) {
    Metric.REST_SCORE -> "Recovery estimates how recovered you are each morning. It blends last night's " +
        "sleep score (30%), HRV (20%) and resting heart rate (20%) compared with your own 30-day baseline, " +
        "your sleep balance over the past week (15%) and yesterday's activity compared with your 4-week norm (15%). " +
        "If a source is missing, the remaining parts are re-weighted."
    Metric.HEALTH_AGE -> "Health Age estimates how old your body looks compared with your actual age, inspired by " +
        "the feature Apple announced in September 2026. Apple hasn't published its formula, so Pulse uses its own " +
        "model built from large published studies: cardio fitness (VO2 max), resting heart rate, daily steps, sleep " +
        "duration and regularity, HRV, BMI and, if you add them, HbA1c and LDL. Each marker's link to long-term risk " +
        "is converted into years, overlap between markers is discounted, and everything uses a 30-day window. " +
        "Pace shows how fast your Health Age moved over the last 90 days per calendar year (1.0x is normal). " +
        "Without a measured VO2 max, Pulse estimates it from resting heart rate and counts it at half weight. " +
        "This is a wellness estimate, not a medical assessment."
    Metric.VO2_MAX -> "VO2 max is the most oxygen your body can use during hard exercise, in ml per kg per minute. " +
        "It's one of the strongest predictors of long-term health and the biggest input to Health Age."
    Metric.STRAIN -> "Strain measures how much load you put on your heart and body during the day, on a 0-21 " +
        "scale. It builds from active energy and exercise minutes and gets harder to raise the higher it goes, so " +
        "moving from 18 to 19 takes far more work than 8 to 9. Your optimal strain target each day is set by your Recovery."
    Metric.SLEEP_SCORE -> "Sleep score combines time asleep against your sleep goal (55%), the share of deep and " +
        "REM sleep (25%, with 40% or more earning full marks) and sleep efficiency, which is time asleep vs time in bed (20%)."
    Metric.HRV -> "Heart rate variability (RMSSD) is the variation between heartbeats, usually measured during sleep. " +
        "A higher value than your usual generally means better recovery."
    Metric.RESTING_HR -> "Resting heart rate is typically lowest during sleep. A value noticeably above your usual " +
        "can signal stress, illness, alcohol or incomplete recovery."
    else -> null
}

@Composable
private fun Explainer(text: String) {
    GlassCard {
        Text("How it works", style = MaterialTheme.typography.titleMedium, color = Pulse.TextHi)
        Spacer(Modifier.height(8.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Pulse.TextMid)
    }
}

@Composable
private fun HistoryList(h: History, m: Metric, r: Range, onOpenDay: (LocalDate) -> Unit) {
    val data = h.series[m].orEmpty()
    val days = (0 until minOf(r.days, 60)).map { h.last.minusDays(it) }.filter { data[it] != null }
    if (days.isEmpty()) return
    val max = days.maxOf { data.getValue(it) }.coerceAtLeast(1e-6)
    val colors = Pulse.metric(m)
    val fmt = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())
    GlassCard {
        Text("History", style = MaterialTheme.typography.titleMedium, color = Pulse.TextHi)
        Spacer(Modifier.height(6.dp))
        days.forEachIndexed { i, d ->
            val v = data.getValue(d)
            if (i > 0) HorizontalDivider(color = Pulse.Stroke)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { onOpenDay(d) }
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (d == LocalDate.now()) "Today" else d.format(fmt),
                    style = MaterialTheme.typography.labelLarge, color = Pulse.TextMid,
                    modifier = Modifier.width(110.dp),
                )
                Box(Modifier.weight(1f).padding(end = 14.dp)) {
                    SegmentBar(
                        listOf((v / max).toFloat() to colors[0], (1 - v / max).toFloat().coerceAtLeast(0f) to Pulse.ink(0.05f)),
                        height = 6.dp,
                    )
                }
                Text(
                    m.format(v) + if (m.displayUnit.isNotEmpty() && m != Metric.STEPS) " ${m.displayUnit}" else "",
                    style = MaterialTheme.typography.labelLarge, color = Pulse.TextHi,
                )
            }
        }
    }
}

@Composable
private fun DetailsCard(h: History, profile: Profile, onProfile: ((Profile) -> Profile) -> Unit) {
    GlassCard {
        Text("YOUR DETAILS", style = MaterialTheme.typography.labelMedium, color = Pulse.TextHi)
        Spacer(Modifier.height(4.dp))
        Text(
            if (profile.complete) "Used for age norms and BMI. Stored only on this phone."
            else "Health Age needs your birth year and sex to compare you with people your age. Stored only on this phone.",
            style = MaterialTheme.typography.labelMedium, color = Pulse.TextLo,
        )
        Spacer(Modifier.height(6.dp))
        ProfileEditor(profile, h.heightCm, onProfile)
    }
}
