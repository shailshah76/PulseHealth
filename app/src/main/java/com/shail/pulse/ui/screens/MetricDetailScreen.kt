package com.shail.pulse.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shail.pulse.data.Bucket
import com.shail.pulse.data.Goals
import com.shail.pulse.data.History
import com.shail.pulse.data.Insights
import com.shail.pulse.data.Metric
import com.shail.pulse.data.Periods
import com.shail.pulse.data.Profile
import com.shail.pulse.data.Range
import com.shail.pulse.data.Scores
import com.shail.pulse.data.SleepStage
import com.shail.pulse.data.Standing
import com.shail.pulse.ui.components.BandChart
import com.shail.pulse.ui.components.BigValue
import com.shail.pulse.ui.components.ContributorRow
import com.shail.pulse.ui.components.FactorBars
import com.shail.pulse.ui.components.GlassCard
import com.shail.pulse.ui.components.LabEditor
import com.shail.pulse.ui.components.LegendDot
import com.shail.pulse.ui.components.ProfileEditor
import com.shail.pulse.ui.components.RangeStrip
import com.shail.pulse.ui.components.SegmentBar
import com.shail.pulse.ui.components.SegmentedControl
import com.shail.pulse.ui.components.TrendChart
import com.shail.pulse.ui.components.stageColor
import com.shail.pulse.ui.components.statusColor
import com.shail.pulse.ui.displayUnit
import com.shail.pulse.ui.format
import com.shail.pulse.ui.grouped
import com.shail.pulse.ui.hoursMinutes
import com.shail.pulse.ui.theme.Pulse
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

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
    labsInMmol: Boolean = false,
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
            if (metric == Metric.HEALTH_AGE && h.healthAge.isEmpty()) item { DetailsCard(h, profile, onProfile, labsInMmol) }
            item { SegmentedControl(Range.available(h), range, { it.label }, onRange) }
            // Readings like HRV or weight lead with where the latest value sits in your normal range;
            // daily totals keep the period chart you can tap to inspect.
            if (!metric.additive && h.has(metric)) item { StatusHero(h, metric, range, colors) }
            Insights.takeaway(h, metric, h.last)?.let { text -> item { MeaningCard(text) } }
            if (metric.additive || !h.has(metric)) item {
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
                        labelEvery = Periods.labelEvery(range, buckets.size),
                        chartHeight = 210.dp,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text("Tap or drag on the chart to inspect", style = MaterialTheme.typography.labelSmall, color = Pulse.TextLo)
                }
            }
            typicalRange(metric, profile, h.last)?.let { t -> Insights.reading(h, metric, h.last)?.let { r -> item { TypicalCard(metric, r.value, r.band, t, colors[0]) } } }
            item { StatsGrid(h, metric, range, stats.average, stats.min, stats.max, stats.total, stats.daysWithData, range.span(h)) }
            if ((metric == Metric.SLEEP || metric == Metric.SLEEP_SCORE) && h.nights[h.last] != null) item { SleepCard(h.nights[h.last], "Last night") }
            if (metric == Metric.GLUCOSE || metric == Metric.GLUCOSE_TIR || metric == Metric.FASTING_GLUCOSE) {
                item { GlucoseBreakdown(h, range) }
            }
            if (metric == Metric.BP_SYSTOLIC || metric == Metric.BP_DIASTOLIC) item { BloodPressureCard(h, range) }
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
                if (h.healthAge.isNotEmpty()) item { DetailsCard(h, profile, onProfile, labsInMmol) }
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
        Range.YEAR, Range.ALL -> b.start.format(DateTimeFormatter.ofPattern("MMMM yyyy", l)) + " · daily avg"
    }
}

@Composable
private fun StatsGrid(
    h: History, m: Metric, r: Range, avg: Double?, min: com.shail.pulse.data.DayValue?, max: com.shail.pulse.data.DayValue?,
    total: Double, days: Int, span: Long,
) {
    val cv = Insights.cv((0 until span).mapNotNull { h.value(m, h.last.minusDays(it)) })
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
            Stat("Days tracked", "$days", "of $span", Modifier.weight(1f))
        }
        if (cv != null && !m.additive && m != Metric.SKIN_TEMP) {
            Spacer(Modifier.height(16.dp))
            Stat(
                "Day-to-day swing", "${cv.roundToInt()}%",
                if (cv < 15) "Steady · coefficient of variation" else "Variable · coefficient of variation", Modifier,
            )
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
    val nights = h.nights.values.filter { !it.wakeDate.isBefore(h.last.minusDays(r.span(h) - 1)) && it.hasStages }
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
    val scores = h.rest.filterKeys { !it.isBefore(h.last.minusDays(r.span(h) - 1)) }.values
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
    Metric.SPO2 -> "Blood oxygen (SpO2) is how saturated your blood is with oxygen, usually measured overnight. " +
        "95-100% is typical. A dip below your usual, especially with a higher respiratory rate, can be an early sign of illness."
    Metric.RESP_RATE -> "Respiratory rate is breaths per minute, measured while you sleep. Most adults sit between 12 and 20 " +
        "and it's very stable from night to night, so a jump of 1-2 above your usual is worth noticing."
    Metric.SKIN_TEMP -> "Skin temperature is shown as the change from your tracker's own baseline, in °C. Small swings are " +
        "normal; a rise of 0.5°C or more for a night or two can come with illness, alcohol, a hot room or the menstrual cycle."
    Metric.BP_SYSTOLIC, Metric.BP_DIASTOLIC -> "Blood pressure readings come from a cuff app writing to Health Connect. " +
        "Under 120/80 mmHg is normal, 120-129 systolic is elevated, and 130/80 or higher is high. Measure seated, after a few " +
        "minutes of rest, at the same time of day."
    Metric.BODY_FAT -> "Body fat percentage, usually from a smart scale. Scales read differently, so the trend matters more " +
        "than any single number."
    Metric.LEAN_MASS -> "Lean mass is everything that isn't fat: muscle, bone, organs and water. Holding or growing it while " +
        "losing weight is a good sign."
    Metric.TOTAL_KCAL -> "Total energy is everything you burned: resting energy plus active energy."
    Metric.BMR -> "Resting energy (basal metabolic rate) is what your body burns at rest to stay alive."
    Metric.GLUCOSE -> "Daily average glucose from a continuous glucose monitor or meter writing to Health Connect. " +
        "Steady readings with small swings after meals point to good metabolic health."
    Metric.FASTING_GLUCOSE -> "Fasting glucose is measured after 8+ hours without food. Under 100 mg/dL is normal and 100-125 is " +
        "the prediabetes range. Pulse uses it with fasting insulin or triglycerides from your labs to estimate insulin resistance."
    Metric.GLUCOSE_TIR -> "Time in range is the share of continuous glucose readings between 70 and 180 mg/dL. Over 70% is the " +
        "clinical target for people with diabetes; people without diabetes usually spend 95% or more in range."
    else -> null
}

@Composable
private fun GlucoseBreakdown(h: History, r: Range) {
    val from = h.last.minusDays(r.span(h) - 1)
    val days = h.glucose.filterKeys { !it.isBefore(from) }.values
    if (days.isEmpty()) return
    val cgm = days.filter { it.inRangePct != null }
    GlassCard(accent = Pulse.Weight) {
        Text("Glucose summary", style = MaterialTheme.typography.titleMedium, color = Pulse.TextHi)
        Spacer(Modifier.height(14.dp))
        Row {
            Stat("Average", days.map { it.avg }.average().roundToInt().toString(), "mg/dL", Modifier.weight(1f))
            Stat("Readings", days.sumOf { it.readings }.grouped(), "${days.size} days", Modifier.weight(1f))
        }
        if (cgm.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            Row {
                Stat("In range", "${cgm.map { it.inRangePct!! }.average().roundToInt()}%", "70-180 mg/dL", Modifier.weight(1f))
                val cv = cgm.mapNotNull { it.cvPct }.takeIf { it.isNotEmpty() }?.average()
                Stat("Variability", cv?.let { "${it.roundToInt()}%" } ?: "--", if (cv != null && cv < 36) "Stable (under 36%)" else "CV", Modifier.weight(1f))
            }
            Spacer(Modifier.height(16.dp))
            Row {
                Stat("Lowest", cgm.minOf { it.min }.roundToInt().toString(), "mg/dL", Modifier.weight(1f))
                Stat("Highest", cgm.maxOf { it.max }.roundToInt().toString(), "mg/dL", Modifier.weight(1f))
            }
        }
    }
}

/** Blood pressure reads as a pair, so either half's detail shows both together. */
@Composable
private fun BloodPressureCard(h: History, r: Range) {
    val from = h.last.minusDays(r.span(h) - 1)
    fun avg(m: Metric) = h.series[m].orEmpty().filterKeys { !it.isBefore(from) }.values.takeIf { it.isNotEmpty() }?.average()
    val sys = avg(Metric.BP_SYSTOLIC) ?: return
    val dia = avg(Metric.BP_DIASTOLIC) ?: return
    val (label, colors) = bpCategory(sys, dia)
    GlassCard(accent = Pulse.Heart) {
        Text("Average blood pressure", style = MaterialTheme.typography.titleMedium, color = Pulse.TextHi)
        Spacer(Modifier.height(10.dp))
        BigValue("${sys.roundToInt()}/${dia.roundToInt()}", "mmHg", size = 36)
        Spacer(Modifier.height(8.dp))
        Pill(label, colors)
    }
}

@Composable
private fun Explainer(text: String) {
    // Collapsed by default: the number and its meaning come first, the method is one tap away.
    var open by rememberSaveable { mutableStateOf(false) }
    GlassCard(onClick = { open = !open }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("How it works", style = MaterialTheme.typography.titleMedium, color = Pulse.TextHi, modifier = Modifier.weight(1f))
            Text(if (open) "−" else "+", style = MaterialTheme.typography.titleLarge, color = Pulse.TextLo)
        }
        AnimatedVisibility(open) {
            Text(text, style = MaterialTheme.typography.bodyMedium, color = Pulse.TextMid, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

/** Latest value, its standing against your normal, and a chart of daily values with your rolling range. */
@Composable
private fun StatusHero(h: History, m: Metric, r: Range, colors: List<androidx.compose.ui.graphics.Color>) {
    val reading = Insights.reading(h, m, h.last) ?: return
    val latest = Insights.latest(h, m, h.last) ?: return
    val days = r.span(h).coerceAtMost(365)
    val dates = (days - 1 downTo 0).map { h.last.minusDays(it) }
    val values = dates.map { h.value(m, it) }
    val bands = dates.map { Insights.band(h, m, it) }
    val avg = Periods.stats(h, m, r).average
    GlassCard(accent = colors) {
        Text(
            (if (latest.date == LocalDate.now()) "Today" else if (latest.date == LocalDate.now().minusDays(1)) "Yesterday" else latest.date.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault()))).uppercase(),
            style = MaterialTheme.typography.labelSmall, color = Pulse.TextLo,
        )
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            BigValue(m.format(reading.value), m.displayUnit, Modifier.weight(1f), size = 44)
            if (reading.status.standing != Standing.NONE) Pill(
                (if (reading.status.standing == Standing.ABOVE) "▲ " else if (reading.status.standing == Standing.BELOW) "▼ " else "") + reading.status.label,
                statusColor(reading.status),
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            listOfNotNull(
                reading.band?.let { "Your normal: ${m.format(it.lo)}–${m.format(it.hi)} ${m.displayUnit}".trim() },
                avg?.let { "${r.caption.lowercase()} average ${m.format(it)}" },
            ).joinToString(" · "),
            style = MaterialTheme.typography.labelMedium, color = Pulse.TextMid,
        )
        Spacer(Modifier.height(14.dp))
        BandChart(values, bands, colors[0])
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Legend(colors[0].copy(alpha = 0.3f), "Your normal", wide = true)
            Legend(colors[0], "7-day average", line = true)
            Legend(colors[0].copy(alpha = 0.5f), "Daily")
        }
    }
}

@Composable
private fun Legend(c: androidx.compose.ui.graphics.Color, label: String, wide: Boolean = false, line: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.width(if (wide || line) 14.dp else 7.dp).height(if (line) 2.dp else if (wide) 8.dp else 7.dp)
                .clip(RoundedCornerShape(3.dp)).background(c)
        )
        Spacer(Modifier.width(5.dp))
        Text(label, style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp), color = Pulse.TextMid)
    }
}

@Composable
private fun MeaningCard(text: String) {
    GlassCard(accent = Pulse.Rest) {
        Text("WHAT IT MEANS", style = MaterialTheme.typography.labelMedium, color = Pulse.TextHi)
        Spacer(Modifier.height(8.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, lineHeight = 22.sp), color = Pulse.TextHi)
    }
}

/** A typical range to compare with: grey for most adults (or your age and sex), colour for your own range. */
private data class Typical(val title: String, val min: Double, val max: Double, val range: ClosedFloatingPointRange<Double>, val ticks: List<Double>, val note: String)

private fun typicalRange(m: Metric, p: Profile, date: LocalDate): Typical? {
    val age = p.birthYear?.let { date.year - it }
    return when (m) {
        Metric.HRV -> {
            val norm = age?.let { (55 - 0.5 * it).coerceAtLeast(18.0) }
            if (norm != null) Typical("For your age", 10.0, 100.0, norm * 0.65..norm * 1.4, listOf(20.0, 40.0, 60.0, 80.0), "Grey is typical nightly RMSSD at $age; colour is your own range.")
            else Typical("Typical adults", 10.0, 100.0, 20.0..70.0, listOf(20.0, 40.0, 60.0, 80.0), "Grey is typical for adults; add your birth year for an age-matched range.")
        }
        Metric.RESTING_HR -> Typical("Typical adults", 40.0, 95.0, 50.0..80.0, listOf(50.0, 60.0, 70.0, 80.0, 90.0), "Grey is the usual adult range; trained people often sit lower.")
        Metric.VO2_MAX -> {
            val sexNorm = if (age != null && p.sex != null) (if (p.sex == com.shail.pulse.data.Sex.MALE) 60.3 - 0.49 * age else 47.6 - 0.40 * age) else null
            if (sexNorm != null) Typical("For your age and sex", 20.0, 70.0, sexNorm - 7..sexNorm + 7, listOf(30.0, 40.0, 50.0, 60.0), "Grey is the middle of the FRIEND registry for your age and sex.")
            else Typical("Typical adults", 20.0, 70.0, 32.0..50.0, listOf(30.0, 40.0, 50.0, 60.0), "Add your birth year and sex for an age-matched range.")
        }
        Metric.SPO2 -> Typical("Typical adults", 88.0, 100.0, 95.0..100.0, listOf(90.0, 95.0, 100.0), "95-100% is typical overnight.")
        Metric.RESP_RATE -> Typical("Typical adults", 8.0, 24.0, 12.0..20.0, listOf(12.0, 16.0, 20.0), "12-20 breaths a minute is typical at rest.")
        Metric.BP_SYSTOLIC -> Typical("Healthy range", 90.0, 160.0, 90.0..120.0, listOf(100.0, 120.0, 140.0), "Under 120 systolic is normal (AHA).")
        Metric.BP_DIASTOLIC -> Typical("Healthy range", 50.0, 100.0, 60.0..80.0, listOf(60.0, 80.0, 90.0), "Under 80 diastolic is normal (AHA).")
        Metric.FASTING_GLUCOSE -> Typical("Healthy range", 60.0, 140.0, 70.0..100.0, listOf(70.0, 100.0, 126.0), "Under 100 mg/dL fasting is normal (ADA).")
        Metric.GLUCOSE -> Typical("Healthy range", 60.0, 180.0, 70.0..140.0, listOf(70.0, 100.0, 140.0, 180.0), "Most readings 70-140 mg/dL is typical without diabetes.")
        else -> null
    }
}

@Composable
private fun TypicalCard(m: Metric, value: Double, band: com.shail.pulse.data.Band?, t: Typical, color: androidx.compose.ui.graphics.Color) {
    GlassCard {
        Text(t.title.uppercase(), style = MaterialTheme.typography.labelMedium, color = Pulse.TextHi)
        Spacer(Modifier.height(10.dp))
        RangeStrip(value, t.min, t.max, color, mine = band, typical = t.range, ticks = t.ticks)
        Spacer(Modifier.height(4.dp))
        Text(t.note, style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp), color = Pulse.TextLo)
    }
}

@Composable
private fun HistoryList(h: History, m: Metric, r: Range, onOpenDay: (LocalDate) -> Unit) {
    val data = h.series[m].orEmpty()
    val days = (0 until minOf(r.span(h), 60)).map { h.last.minusDays(it) }.filter { data[it] != null }
    if (days.isEmpty()) return
    val max = days.maxOf { data.getValue(it) }.coerceAtLeast(1e-6)
    val colors = Pulse.metric(m)
    val fmt = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())
    var all by rememberSaveable(m, r) { mutableStateOf(false) }
    val shown = if (all) days else days.take(14)
    GlassCard {
        Text("History", style = MaterialTheme.typography.titleMedium, color = Pulse.TextHi)
        Spacer(Modifier.height(6.dp))
        shown.forEachIndexed { i, d ->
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
                    val band = if (m.additive) null else Insights.band(h, m, d)
                    if (band != null) {
                        // Each day inside its own normal range at the time.
                        val lo = minOf(band.lo, v) - (band.hi - band.lo)
                        val hi = maxOf(band.hi, v) + (band.hi - band.lo)
                        RangeStrip(v, lo, hi, colors[0], mine = band, height = 14.dp)
                    } else SegmentBar(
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
        if (days.size > shown.size || all) {
            Spacer(Modifier.height(10.dp))
            Pill(if (all) "Show less" else "Show all ${days.size} days", Pulse.Rest[0], onClick = { all = !all })
        }
    }
}

@Composable
private fun DetailsCard(h: History, profile: Profile, onProfile: ((Profile) -> Profile) -> Unit, mmol: Boolean) {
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
        Spacer(Modifier.height(14.dp))
        Text("LAB RESULTS", style = MaterialTheme.typography.labelMedium, color = Pulse.TextHi)
        LabEditor(profile, onProfile, mmol)
    }
}
