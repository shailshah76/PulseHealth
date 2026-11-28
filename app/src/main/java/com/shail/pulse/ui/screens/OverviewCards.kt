package com.shail.pulse.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shail.pulse.coach.Brief
import com.shail.pulse.coach.ModelStatus
import com.shail.pulse.data.DayDetail
import com.shail.pulse.data.Goals
import com.shail.pulse.data.HealthAgeModel
import com.shail.pulse.data.HealthRepository
import com.shail.pulse.data.History
import com.shail.pulse.data.Insights
import com.shail.pulse.data.MarkerKind
import com.shail.pulse.data.Metabolic
import com.shail.pulse.data.Metric
import com.shail.pulse.data.Periods
import com.shail.pulse.data.Profile
import com.shail.pulse.data.Scores
import com.shail.pulse.data.SleepStage
import com.shail.pulse.ui.clock
import com.shail.pulse.ui.components.BandSpark
import com.shail.pulse.ui.components.BigValue
import com.shail.pulse.ui.components.DayTimeline
import com.shail.pulse.ui.components.GlassCard
import com.shail.pulse.ui.components.RecoveryStack
import com.shail.pulse.ui.components.Skeleton
import com.shail.pulse.ui.components.StatusLine
import com.shail.pulse.ui.components.StrainBar
import com.shail.pulse.ui.components.Zone
import com.shail.pulse.ui.components.ZoneGauge
import com.shail.pulse.ui.components.levelColor
import com.shail.pulse.ui.components.statusColor
import com.shail.pulse.ui.format
import com.shail.pulse.ui.grouped
import com.shail.pulse.ui.hoursMinutes
import com.shail.pulse.ui.shortDate
import com.shail.pulse.ui.theme.Numeric
import com.shail.pulse.ui.theme.Pulse
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.roundToInt

/** A section heading with a quiet note on the right. [SectionHeader]'s action slot looks like a link. */
@Composable
fun SectionLabel(text: String, note: String? = null) {
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text.uppercase(), style = MaterialTheme.typography.labelMedium, color = Pulse.TextHi, modifier = Modifier.weight(1f))
        if (note != null) Text(note.uppercase(), style = MaterialTheme.typography.labelSmall, color = Pulse.TextLo)
    }
}

/** Small caps label used inside cards. */
@Composable
fun CardLabel(text: String, modifier: Modifier = Modifier, color: Color = Pulse.TextHi) {
    Text(text.uppercase(), style = MaterialTheme.typography.labelMedium, color = color, modifier = modifier, maxLines = 1)
}

/**
 * The one instruction for the day. Merges the Coach brief and the Strain Coach: what to do, the strain
 * range that suits today's Recovery, how far there is to go, and what built the Recovery score.
 */
@Composable
fun TodaysCall(
    h: History,
    date: LocalDate,
    brief: Brief,
    status: ModelStatus,
    onOpenCoach: (String?) -> Unit,
    onOpenMetric: (Metric) -> Unit,
) {
    val rest = h.rest[date]
    val recovery = rest?.score
    val strain = h.value(Metric.STRAIN, date) ?: 0.0
    val target = Scores.strainTarget(recovery)
    val isToday = date == LocalDate.now()
    val range = "${target.start.toInt()}–${target.endInclusive.toInt()}"
    val headline = when {
        !isToday -> "Finished at ${"%.1f".format(strain)} strain"
        recovery == null -> "Aim for $range strain today."
        recovery >= 85 -> "Push today. Aim for $range strain."
        recovery >= 70 -> "Train as planned. Aim for $range strain."
        recovery >= 55 -> "Keep it moderate. Aim for $range strain."
        else -> "Take it easy. Keep strain under ${target.endInclusive.toInt()}."
    }
    GlassCard(accent = Pulse.Rest, onClick = { onOpenCoach(null) }, padding = 18.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CardLabel(if (isToday) "Today's call" else "The day", Modifier.weight(1f))
            if (recovery != null) Pill("${Scores.label(recovery)} · $recovery%", Pulse.score(recovery)[0])
        }
        Spacer(Modifier.height(10.dp))
        Text(headline, style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp, lineHeight = 24.sp), color = Pulse.TextHi)
        if (isToday) {
            Spacer(Modifier.height(6.dp))
            when {
                brief.text.isNotEmpty() -> Text(
                    brief.text + if (brief.streaming) " ▍" else "",
                    style = MaterialTheme.typography.bodyMedium, color = Pulse.TextMid,
                    maxLines = 4, overflow = TextOverflow.Ellipsis,
                )
                status is ModelStatus.Downloading -> Text("Downloading Gemini Nano to this phone…", style = MaterialTheme.typography.bodyMedium, color = Pulse.TextMid)
                else -> ShimmerLines(2)
            }
        }
        Spacer(Modifier.height(14.dp))
        Box(Modifier.clickable { onOpenMetric(Metric.STRAIN) }) { StrainBar(strain, target) }
        Spacer(Modifier.height(6.dp))
        val toGo = target.start - strain
        val note = when {
            strain >= target.endInclusive -> "Today's optimal strain is reached. More adds fatigue, not fitness."
            strain >= target.start -> "In the optimal zone for your recovery."
            !isToday -> "Finished ${"%.1f".format(toGo)} below the optimal zone."
            else -> {
                val minutes = Scores.minutesFor(strain, toGo, h.value(Metric.ACTIVE_KCAL, date) ?: 0.0, h.value(Metric.EXERCISE, date) ?: 0.0)
                "${"%.1f".format(toGo)} to go." + (minutes?.let { " About $it min of brisk walking." } ?: "")
            }
        }
        Text(note, style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.2.sp), color = Pulse.TextMid)
        if (rest != null) {
            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = Pulse.Stroke)
            Spacer(Modifier.height(12.dp))
            CardLabel("What built today's recovery", color = Pulse.TextLo)
            Spacer(Modifier.height(8.dp))
            Box(Modifier.clickable { onOpenMetric(Metric.REST_SCORE) }) { RecoveryStack(rest.contributors, Scores.RECOVERY_WEIGHTS) }
        }
        if (isToday) {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf("How hard today?", "Sleep tips").forEach { q -> Pill(q, Pulse.Rest[0], onClick = { onOpenCoach(q) }) }
                Spacer(Modifier.weight(1f))
                Text("ASK ›", style = MaterialTheme.typography.labelMedium, color = Pulse.Rest[0])
            }
        }
    }
}

/** A 2-up tile: value, status against your normal, a 30-day sparkline with the normal band, and the band. */
@Composable
fun MetricTile(h: History, m: Metric, date: LocalDate, name: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val r = Insights.reading(h, m, date)
    val colors = Pulse.metric(m)
    GlassCard(modifier, onClick = onClick, padding = 14.dp) {
        Text(name.uppercase(), style = MaterialTheme.typography.labelSmall, color = Pulse.TextMid, maxLines = 1)
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(r?.let { m.format(it.value) } ?: "--", fontFamily = Numeric, fontSize = 26.sp, color = Pulse.TextHi)
            val unit = if (m == Metric.SLEEP) "" else m.unit
            if (unit.isNotEmpty()) Text(" $unit", style = MaterialTheme.typography.labelMedium, color = Pulse.TextLo, modifier = Modifier.padding(bottom = 4.dp))
        }
        if (r != null) StatusLine(r.status) else Text("No reading yet today", style = MaterialTheme.typography.labelMedium, color = Pulse.TextLo)
        Spacer(Modifier.height(8.dp))
        val values = (29 downTo 0).map { h.value(m, date.minusDays(it.toLong())) }
        BandSpark(values, r?.band ?: Insights.band(h, m, date), colors[0])
        Spacer(Modifier.height(4.dp))
        val band = r?.band ?: Insights.band(h, m, date)
        Text(
            when {
                band != null -> "Normal ${m.format(band.lo)}–${m.format(band.hi)}"
                r == null && h.has(m) -> "No reading yet"
                else -> "Learning your normal"
            },
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp), color = Pulse.TextLo, maxLines = 1,
        )
    }
}

/** "Overnight": HRV, resting HR, sleep and breathing as tiles, each against your own normal. */
@Composable
fun OvernightTiles(h: History, date: LocalDate, onOpen: (Metric) -> Unit) {
    val tiles = listOf(
        Metric.HRV to "HRV", Metric.RESTING_HR to "Resting HR", Metric.SLEEP to "Sleep",
        Metric.RESP_RATE to "Breathing", Metric.SPO2 to "Blood oxygen",
    ).filter { h.has(it.first) }.take(4)
    if (tiles.isEmpty()) return
    SectionLabel("Overnight", "vs your 30-day normal")
    Spacer(Modifier.height(4.dp))
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        tiles.chunked(2).forEach { row ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { (m, name) -> MetricTile(h, m, date, name, Modifier.weight(1f).fillMaxHeight()) { onOpen(m) } }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** "5 of 5 normal": the overnight vitals at a glance, flagging two or more off together. */
@Composable
fun VitalsCheckCard(h: History, date: LocalDate, onClick: () -> Unit) {
    val check = Insights.vitals(h, date)
    if (check.readings.isEmpty()) return
    val ok = !check.flagged
    val pillColor = when {
        check.flagged -> Pulse.score(60)[0]
        check.outOfRange.isNotEmpty() -> Pulse.TextMid
        else -> Pulse.score(90)[0]
    }
    GlassCard(accent = Pulse.Oxygen, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CardLabel("Vitals check", Modifier.weight(1f))
            Pill("${check.normal} of ${check.readings.size} normal", pillColor)
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            check.readings.forEach { r ->
                val out = r in check.outOfRange
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.fillMaxWidth().height(32.dp).clip(RoundedCornerShape(9.dp))
                            .background((if (out) Pulse.score(60)[0] else Pulse.score(90)[0]).copy(alpha = 0.13f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        val v = r.metric.format(r.value) + when (r.metric) { Metric.SPO2 -> "%"; Metric.SKIN_TEMP -> "°"; else -> "" }
                        Text(v, fontFamily = Numeric, fontSize = 15.sp, color = Pulse.TextHi, maxLines = 1)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(vitalShort(r.metric), style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.4.sp), color = Pulse.TextLo, maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            when {
                check.flagged -> "${check.outOfRange.joinToString { vitalShort(it.metric) }} are unusual for you together. That can be an early sign of illness or poor recovery; take it easier today."
                check.outOfRange.isNotEmpty() -> "${vitalShort(check.outOfRange.first().metric)} is unusual for you, on its own. Pulse flags 2+ unusual vitals together."
                else -> "Nothing unusual last night. Pulse flags 2+ unusual vitals together, an early sign of illness."
            },
            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.2.sp), color = if (ok) Pulse.TextMid else Pulse.TextHi,
        )
    }
}

fun vitalShort(m: Metric) = when (m) {
    Metric.SPO2 -> "SpO₂"
    Metric.RESP_RATE -> "Breath"
    Metric.SKIN_TEMP -> "Skin"
    Metric.RESTING_HR -> "RHR"
    Metric.HRV -> "HRV"
    else -> m.title
}

/** Goal bars for steps, active energy and exercise, with a tick for where you usually are by now. */
@Composable
fun ActivityCard(h: History, date: LocalDate, goals: Goals, energyPending: Boolean, onOpen: (Metric) -> Unit) {
    val isToday = date == LocalDate.now()
    val rows = listOf(
        Triple(Metric.STEPS, goals.steps.toDouble(), ""),
        Triple(Metric.ACTIVE_KCAL, goals.activeKcal.toDouble(), " kcal"),
        Triple(Metric.EXERCISE, goals.exerciseMin.toDouble(), " min"),
    ).filter { h.has(it.first) }
    val zone = ZoneId.systemDefault()
    val workouts = h.workouts.filter { it.start.atZone(zone).toLocalDate() == date }
    if (rows.isEmpty() && workouts.isEmpty()) return
    SectionLabel(if (isToday) "Today's activity" else "Activity")
    Spacer(Modifier.height(4.dp))
    GlassCard {
        rows.forEachIndexed { i, (m, goal, unit) ->
            val v = h.value(m, date) ?: 0.0
            val usual = if (isToday) Insights.usualByNow(h, m, date) else null
            if (i > 0) Spacer(Modifier.height(12.dp))
            Column(Modifier.clickable { onOpen(m) }) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(m.title.uppercase(), style = MaterialTheme.typography.labelSmall, color = Pulse.TextMid, modifier = Modifier.weight(1f))
                    Text(v.roundToInt().grouped(), fontFamily = Numeric, fontSize = 18.sp, color = Pulse.TextHi)
                    Text("  / ${goal.roundToInt().grouped()}$unit", style = MaterialTheme.typography.labelMedium, color = Pulse.TextLo)
                }
                Spacer(Modifier.height(6.dp))
                GoalBar(v / goal, usual?.let { it / goal }, Pulse.metric(m))
                val note = when {
                    v >= goal -> "Goal reached"
                    usual != null && usual > 0 -> {
                        val diff = v - usual
                        if (abs(diff) < usual * 0.08) "Your usual pace" else if (diff > 0) "Ahead of your usual by ${diff.roundToInt().grouped()}${unit}" else "Behind your usual by ${(-diff).roundToInt().grouped()}${unit}"
                    }
                    else -> "${(goal - v).roundToInt().grouped()}$unit to goal"
                }
                Spacer(Modifier.height(3.dp))
                Text(note, style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp), color = Pulse.TextLo)
            }
        }
        // Total energy: resting plus active, once it has loaded.
        if (h.has(Metric.TOTAL_KCAL) || energyPending) {
            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = Pulse.Stroke)
            Spacer(Modifier.height(12.dp))
            if (energyPending) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("TOTAL ENERGY", style = MaterialTheme.typography.labelSmall, color = Pulse.TextMid, modifier = Modifier.weight(1f))
                    Skeleton(Modifier.width(70.dp), 20.dp)
                }
                Spacer(Modifier.height(8.dp))
                Skeleton(Modifier.fillMaxWidth(), 10.dp)
            } else {
                val total = h.value(Metric.TOTAL_KCAL, date) ?: 0.0
                val active = (h.value(Metric.ACTIVE_KCAL, date) ?: 0.0).coerceAtMost(total)
                Column(Modifier.clickable { onOpen(Metric.TOTAL_KCAL) }) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("TOTAL ENERGY", style = MaterialTheme.typography.labelSmall, color = Pulse.TextMid, modifier = Modifier.weight(1f))
                        Text(total.roundToInt().grouped(), fontFamily = Numeric, fontSize = 18.sp, color = Pulse.TextHi)
                        Text(if (isToday) "  kcal so far" else "  kcal", style = MaterialTheme.typography.labelMedium, color = Pulse.TextLo)
                    }
                    if (total > 0) {
                        Spacer(Modifier.height(6.dp))
                        Row(Modifier.fillMaxWidth().height(8.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            val restingPart = (total - active).coerceAtLeast(0.0)
                            if (restingPart > 0) Box(Modifier.weight(restingPart.toFloat()).height(8.dp).clip(RoundedCornerShape(4.dp)).background(Pulse.Move[1].copy(alpha = 0.5f)))
                            if (active > 0) Box(Modifier.weight(active.toFloat()).height(8.dp).clip(RoundedCornerShape(4.dp)).background(Pulse.Move[0]))
                        }
                        Spacer(Modifier.height(3.dp))
                        Row {
                            Text("Resting ${(total - active).roundToInt().grouped()}", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp), color = Pulse.TextLo, modifier = Modifier.weight(1f))
                            Text("Active ${active.roundToInt().grouped()}", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp), color = Pulse.TextLo)
                        }
                    }
                }
            }
        }
        if (workouts.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = Pulse.Stroke)
            workouts.forEach { w ->
                Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(workoutColors(w.type)[0]))
                    Spacer(Modifier.width(10.dp))
                    Text(w.title, style = MaterialTheme.typography.labelLarge, color = Pulse.TextHi, modifier = Modifier.weight(1f), maxLines = 1)
                    Text("${w.start.clock()} · ${Duration.between(w.start, w.end).hoursMinutes()}", style = MaterialTheme.typography.labelMedium, color = Pulse.TextLo)
                }
            }
        }
    }
}

@Composable
private fun GoalBar(fraction: Double, usual: Double?, colors: List<Color>) {
    Box(Modifier.fillMaxWidth().height(8.dp)) {
        Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(Pulse.ink(0.07f)))
        Box(
            Modifier.fillMaxWidth(fraction.toFloat().coerceIn(0.02f, 1f)).height(8.dp).clip(RoundedCornerShape(4.dp))
                .background(Brush.horizontalGradient(colors))
        )
        if (usual != null && usual in 0.01..1.0) {
            Row(Modifier.fillMaxWidth()) {
                Spacer(Modifier.weight(usual.toFloat()))
                Box(Modifier.width(2.dp).height(8.dp).background(Pulse.TextHi.copy(alpha = 0.55f)))
                Spacer(Modifier.weight((1 - usual).toFloat().coerceAtLeast(0.001f)))
            }
        }
    }
}

/** Sleep, workouts and heart rate on one 24-hour axis. Shows a placeholder while heart rate loads. */
@Composable
fun YourDayCard(h: History, date: LocalDate, detail: DayDetail?, hrPending: Boolean, onOpen: (Metric) -> Unit) {
    val night = h.nights[date]
    val zone = ZoneId.systemDefault()
    val workouts = h.workouts.filter { it.start.atZone(zone).toLocalDate() == date || it.end.atZone(zone).toLocalDate() == date }
    SectionLabel("Your day", if (hrPending) "waiting for heart rate" else "sleep · workouts · heart rate")
    Spacer(Modifier.height(4.dp))
    GlassCard(accent = Pulse.Heart, onClick = { onOpen(if (night != null) Metric.SLEEP else Metric.AVG_HR) }) {
        if (hrPending && detail?.hourlyHr.isNullOrEmpty()) {
            Skeleton(Modifier.width(110.dp), 20.dp)
            Spacer(Modifier.height(12.dp))
            Skeleton(Modifier.fillMaxWidth(), 96.dp)
            Spacer(Modifier.height(10.dp))
            Skeleton(Modifier.fillMaxWidth(0.8f), 8.dp)
            return@GlassCard
        }
        Row(verticalAlignment = Alignment.Bottom) {
            BigValue(detail?.hrAvg?.toString() ?: "--", "avg bpm", Modifier.weight(1f), size = 24)
            if (night != null) Text(
                "Sleep ${night.start.clock()} → ${night.end.clock()}",
                style = MaterialTheme.typography.labelMedium, color = Pulse.TextMid, modifier = Modifier.padding(bottom = 3.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        DayTimeline(date, detail?.hourlyHr.orEmpty(), night, workouts)
        if (night != null && night.hasStages) {
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(
                    Triple("Deep", Pulse.StageDeep, night.deepMin), Triple("Light", Pulse.StageLight, night.lightMin),
                    Triple("REM", Pulse.StageRem, night.remMin), Triple("Awake", Pulse.StageAwake, night.awakeMin),
                ).forEach { (n, c, min) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(6.dp).clip(CircleShape).background(c))
                        Spacer(Modifier.width(4.dp))
                        Text("$n ", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp), color = Pulse.TextLo)
                        Text(Duration.ofMinutes(min).hoursMinutes(), style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp), color = Pulse.TextHi)
                    }
                }
            }
        }
        if (night != null && night.napMin > 0) {
            Spacer(Modifier.height(4.dp))
            Text("+ ${Duration.ofMinutes(night.napMin).hoursMinutes()} nap", style = MaterialTheme.typography.labelSmall, color = Pulse.Sleep[1])
        }
    }
}

/** Health Age and Metabolic side by side: the slow-moving, long-term picture. */
@Composable
fun LongTermTiles(h: History, date: LocalDate, profile: Profile, mmol: Boolean, onHealthAge: () -> Unit, onMetabolic: () -> Unit) {
    SectionLabel("Long-term")
    Spacer(Modifier.height(4.dp))
    // Equal heights, so the pair reads as one row.
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        val age = h.healthAge[date]
        GlassCard(Modifier.weight(1f).fillMaxHeight(), onClick = onHealthAge, padding = 14.dp) {
            Text("HEALTH AGE", style = MaterialTheme.typography.labelSmall, color = Pulse.TextMid)
            Spacer(Modifier.height(6.dp))
            if (age == null) {
                Text("Add your birth year and sex to see it", style = MaterialTheme.typography.labelMedium, color = Pulse.TextMid)
            } else {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("%.1f".format(age.age), fontFamily = Numeric, fontSize = 26.sp, color = Pulse.TextHi)
                    Text(" yrs", style = MaterialTheme.typography.labelMedium, color = Pulse.TextLo, modifier = Modifier.padding(bottom = 4.dp))
                }
                val younger = age.delta < 0
                val c = if (abs(age.delta) < 0.25) Pulse.TextMid else Pulse.score(if (younger) 90 else 60)[0]
                Text(
                    if (abs(age.delta) < 0.25) "On par with your age" else "%.1f %s".format(abs(age.delta), if (younger) "younger" else "older"),
                    style = MaterialTheme.typography.labelMedium, color = c,
                )
                Spacer(Modifier.height(6.dp))
                val pace = HealthAgeModel.pace(h, date)
                val lever = age.factors.filter { it.years > 0.1 }.maxByOrNull { it.years }?.name?.lowercase()
                Text(
                    listOfNotNull(pace?.let { "Pace %.1f×".format(it) }, lever?.let { "biggest lever: $it" }).joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp), color = Pulse.TextLo, maxLines = 2,
                )
            }
        }
        val s = Metabolic.summary(h, profile, date, mmol)
        GlassCard(Modifier.weight(1f).fillMaxHeight(), onClick = onMetabolic, padding = 14.dp) {
            Text("METABOLIC", style = MaterialTheme.typography.labelSmall, color = Pulse.TextMid)
            Spacer(Modifier.height(6.dp))
            if (s == null) {
                Text("Add lab results to estimate insulin resistance", style = MaterialTheme.typography.labelMedium, color = Pulse.TextMid)
            } else {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(s.primary.display, fontFamily = Numeric, fontSize = 26.sp, color = Pulse.TextHi)
                    Text(" ${s.primary.unit.ifEmpty { s.primary.name }}", style = MaterialTheme.typography.labelMedium, color = Pulse.TextLo, modifier = Modifier.padding(bottom = 4.dp), maxLines = 1)
                }
                Text(s.headline, style = MaterialTheme.typography.labelMedium, color = levelColor(s.level), maxLines = 2)
                Spacer(Modifier.height(4.dp))
                ZoneGauge(s.primary.value, markerZones(s.primary.kind), showCuts = false)
            }
        }
    }
}

fun markerZones(kind: MarkerKind) = Metabolic.zones(kind).map { Zone(it.from, it.to, levelColor(it.level)) }

/** Latest weight, blood pressure and glucose, each with the context that matters. */
@Composable
fun BodyCard(h: History, date: LocalDate, onClick: () -> Unit) {
    val rows = buildList<Triple<String, String, String>> {
        Insights.latest(h, Metric.WEIGHT, date)?.let { w ->
            val split = Insights.weightSplit(h, date)
            val note = split?.let { sp ->
                val sign = if (sp.total >= 0) "+" else "−"
                "$sign${"%.1f".format(abs(sp.total))} kg in 30 days" + (sp.fat?.let { f -> if (abs(sp.total) >= 0.2) " · mostly ${if (abs(f) >= abs(sp.lean ?: 0.0)) "fat" else "lean"}" else "" } ?: "")
            } ?: "Last weighed ${w.date.shortDate()}"
            add(Triple("Weight", "${Metric.WEIGHT.format(w.value)} kg", note))
        }
        val sys = Insights.latest(h, Metric.BP_SYSTOLIC, date)
        val dia = sys?.let { h.value(Metric.BP_DIASTOLIC, it.date) }
        if (sys != null && dia != null) {
            add(Triple("Blood pressure", "${sys.value.roundToInt()}/${dia.roundToInt()} mmHg", "${bpCategory(sys.value, dia).first} · ${sys.date.shortDate()}"))
        }
        Insights.latest(h, Metric.GLUCOSE, date)?.let { g ->
            val tir = h.glucose[g.date]?.inRangePct
            add(Triple("Glucose", "${g.value.roundToInt()} mg/dL", tir?.let { "${it.roundToInt()}% in range ${if (g.date == date) "today" else g.date.shortDate()}" } ?: "Average · ${g.date.shortDate()}"))
        }
    }
    if (rows.isEmpty()) return
    GlassCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CardLabel("Body", Modifier.weight(1f))
            Text("LATEST READING", style = MaterialTheme.typography.labelSmall, color = Pulse.TextLo)
        }
        rows.forEachIndexed { i, (name, value, note) ->
            if (i > 0) HorizontalDivider(color = Pulse.Stroke)
            Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(name.uppercase(), style = MaterialTheme.typography.labelSmall, color = Pulse.TextMid)
                    Text(note, style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp), color = Pulse.TextLo)
                }
                Text(value, fontFamily = Numeric, fontSize = 19.sp, color = Pulse.TextHi, textAlign = TextAlign.End)
            }
        }
    }
}

/** "Reading your history": what's in, what's still loading, so the user knows the screen is final. */
@Composable
fun LoadingProgressCard(pending: Set<String>) {
    if (pending.isEmpty()) return
    GlassCard(padding = 14.dp) {
        CardLabel("Reading your history")
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Pill("● Your history", Pulse.score(90)[0])
            if (HealthRepository.HEART_RATE_PERMISSION in pending) Pill("Heart rate…", Pulse.TextMid)
            if (HealthRepository.TOTAL_ENERGY_PERMISSION in pending) Pill("Total energy…", Pulse.TextMid)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Everything you can see is final. Cards still loading show where they'll appear.",
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp), color = Pulse.TextLo,
        )
    }
}
