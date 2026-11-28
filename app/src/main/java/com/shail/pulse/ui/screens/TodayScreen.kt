package com.shail.pulse.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shail.pulse.SyncStatus
import com.shail.pulse.coach.Brief
import com.shail.pulse.coach.ModelStatus
import com.shail.pulse.data.DayDetail
import com.shail.pulse.data.DayValue
import com.shail.pulse.data.Goals
import com.shail.pulse.data.HealthAgeModel
import com.shail.pulse.data.History
import com.shail.pulse.data.Metabolic
import com.shail.pulse.data.Metric
import com.shail.pulse.data.MetricGroup
import com.shail.pulse.data.Periods
import com.shail.pulse.data.Profile
import com.shail.pulse.data.Range
import com.shail.pulse.data.Scores
import com.shail.pulse.data.SleepNight
import com.shail.pulse.data.SleepStage
import com.shail.pulse.ui.clock
import com.shail.pulse.ui.components.ActivityRings
import com.shail.pulse.ui.components.BigValue
import com.shail.pulse.ui.components.CardHeader
import com.shail.pulse.ui.components.ContributorRow
import com.shail.pulse.ui.components.Dial
import com.shail.pulse.ui.components.EnterAnimated
import com.shail.pulse.ui.components.GlassCard
import com.shail.pulse.ui.components.HealthAgeCard
import com.shail.pulse.ui.components.Hypnogram
import com.shail.pulse.ui.components.IconBadge
import com.shail.pulse.ui.components.LegendDot
import com.shail.pulse.ui.components.MetabolicCard
import com.shail.pulse.ui.components.MetricTile
import com.shail.pulse.ui.components.MiniStat
import com.shail.pulse.ui.components.ScoreGauge
import com.shail.pulse.ui.components.SectionHeader
import com.shail.pulse.ui.components.SegmentBar
import com.shail.pulse.ui.components.SmoothAreaChart
import com.shail.pulse.ui.components.StatRow
import com.shail.pulse.ui.components.StrainGauge
import com.shail.pulse.ui.components.SyncChip
import com.shail.pulse.ui.components.ThinProgress
import com.shail.pulse.ui.components.TrendChart
import com.shail.pulse.ui.components.stageColor
import com.shail.pulse.ui.displayUnit
import com.shail.pulse.ui.format
import com.shail.pulse.ui.grouped
import com.shail.pulse.ui.hoursMinutes
import com.shail.pulse.ui.shortDate
import com.shail.pulse.ui.theme.Numeric
import com.shail.pulse.ui.theme.Pulse
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    h: History,
    date: LocalDate,
    detail: DayDetail?,
    goals: Goals,
    refreshing: Boolean,
    sync: SyncStatus,
    brief: Brief,
    coachStatus: ModelStatus,
    bottomInset: androidx.compose.ui.unit.Dp,
    onRefresh: () -> Unit,
    onDate: (LocalDate) -> Unit,
    onOpenMetric: (Metric) -> Unit,
    onOpenCoach: (String?) -> Unit,
    missingPermissions: Int = 0,
    onGrant: () -> Unit = {},
    profile: Profile = Profile(),
    onOpenLabs: () -> Unit = {},
    newTypes: List<String> = emptyList(),
    onNewTypes: (allow: Boolean) -> Unit = {},
    labsInMmol: Boolean = false,
) {
    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize().background(Pulse.Bg),
    ) {
        // Re-key on date so cards replay their entrance animation when switching days.
        key(date) {
            val isToday = date == LocalDate.now()
            val sections: List<@Composable () -> Unit> = listOf(
                { Header(h, date, sync, onDate, onRefresh) },
                { Dials(h, date, onOpenMetric) },
                { if (missingPermissions > 0) PermissionBanner(missingPermissions, onGrant) },
                { if (newTypes.isNotEmpty() && !h.isSample) NewTypesBanner(newTypes, onNewTypes) },
                { if (isToday) CoachCard(brief, coachStatus, onOpenCoach) },
                { StrainCard(h, date) { onOpenMetric(Metric.STRAIN) } },
                { HealthAgeCard(h.healthAge[date], HealthAgeModel.pace(h, date)) { onOpenMetric(Metric.HEALTH_AGE) } },
                { Metabolic.summary(h, profile, date, labsInMmol)?.let { MetabolicCard(it, onOpenLabs) } },
                { DayActivities(h, date) },
                { KeyStats(h, date, goals, onOpenMetric) },
                { VitalsAndBody(h, date, onOpenMetric) },
                { HeartCard(detail) { onOpenMetric(Metric.AVG_HR) } },
                { SleepCard(h.nights[date]) { onOpenMetric(Metric.SLEEP) } },
                { if (h.isSample) SampleFootnote() },
            )
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomInset + 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item { Spacer(Modifier.statusBarsPadding()) }
                sections.forEachIndexed { i, section -> item { EnterAnimated(i) { section() } } }
            }
        }
        StatusBarScrim()
    }
}

@Composable
private fun Header(h: History, date: LocalDate, sync: SyncStatus, onDate: (LocalDate) -> Unit, onSync: () -> Unit) {
    val today = LocalDate.now()
    val title = when (date) {
        today -> "TODAY"
        today.minusDays(1) -> "YESTERDAY"
        else -> date.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())).uppercase()
    }
    Column(Modifier.padding(top = 6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(36.dp).clip(CircleShape).background(Brush.linearGradient(Pulse.Rest)),
                contentAlignment = Alignment.Center,
            ) {
                Text("P", color = Pulse.OnAccent, fontFamily = Numeric, fontSize = 18.sp)
            }
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircleIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, enabled = date.isAfter(h.first), size = 32.dp) {
                    onDate(date.minusDays(1))
                }
                Text(
                    title, style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.4.sp), color = Pulse.TextHi,
                    textAlign = TextAlign.Center, modifier = Modifier.width(118.dp),
                )
                CircleIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowRight, enabled = date.isBefore(h.last), size = 32.dp) {
                    onDate(date.plusDays(1))
                }
            }
            Spacer(Modifier.weight(1f))
            SyncChip(sync.syncedAt, sync.syncing, onSync)
        }
        Spacer(Modifier.height(8.dp))
        val source = if (h.isSample) "Sample data" else "Tracker data"
        Text(
            h.dataThrough?.let { "$source through ${it.clock()} · ${relativeDay(it)}" } ?: "$source · waiting for first sync",
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.6.sp),
            color = Pulse.TextLo,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private fun relativeDay(t: java.time.Instant): String {
    val d = t.atZone(ZoneId.systemDefault()).toLocalDate()
    return when (d) {
        LocalDate.now() -> "today"
        LocalDate.now().minusDays(1) -> "yesterday"
        else -> d.format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()))
    }
}

@Composable
private fun Dials(h: History, date: LocalDate, onOpen: (Metric) -> Unit) {
    val sleep = h.nights[date]?.score
    val recovery = h.rest[date]?.score
    val strain = h.value(Metric.STRAIN, date)
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
        Dial(
            sleep?.let { it / 100f }, sleep?.toString() ?: "--", "%", "Sleep", Pulse.Sleep,
            Modifier.weight(1f), onClick = { onOpen(Metric.SLEEP_SCORE) },
        )
        Dial(
            recovery?.let { it / 100f }, recovery?.toString() ?: "--", "%", "Recovery",
            recovery?.let { Pulse.score(it) } ?: Pulse.Rest,
            Modifier.weight(1f), size = 118.dp, stroke = 10.dp, onClick = { onOpen(Metric.REST_SCORE) },
        )
        Dial(
            strain?.let { (it / 21).toFloat() }, strain?.let { "%.1f".format(it) } ?: "--", "", "Strain", Pulse.Exercise,
            Modifier.weight(1f), onClick = { onOpen(Metric.STRAIN) },
        )
    }
}

@Composable
private fun CoachCard(brief: Brief, status: ModelStatus, onOpenCoach: (String?) -> Unit) {
    GlassCard(accent = Pulse.Rest, onClick = { onOpenCoach(null) }, padding = 18.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Rounded.AutoAwesome, Pulse.Rest, size = 30.dp)
            Spacer(Modifier.width(10.dp))
            Text("COACH", style = MaterialTheme.typography.labelMedium, color = Pulse.TextHi, modifier = Modifier.weight(1f))
            CoachBadge(status)
        }
        Spacer(Modifier.height(12.dp))
        when {
            brief.text.isNotEmpty() -> Text(
                brief.text + if (brief.streaming) " ▍" else "",
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                color = Pulse.TextHi,
                maxLines = 5,
                overflow = TextOverflow.Ellipsis,
            )
            status is ModelStatus.Downloading -> {
                Text("Downloading Gemini Nano to this phone…", style = MaterialTheme.typography.bodyMedium, color = Pulse.TextMid)
                Spacer(Modifier.height(10.dp))
                ThinProgress(status.progress, Pulse.Rest)
            }
            else -> ShimmerLines()
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("How hard today?", "Sleep tips").forEach { q ->
                Pill(q, Pulse.Rest[0], onClick = { onOpenCoach(q) })
            }
            Spacer(Modifier.weight(1f))
            Text(
                "ASK ›", style = MaterialTheme.typography.labelMedium, color = Pulse.Rest[0],
                modifier = Modifier.padding(top = 5.dp),
            )
        }
    }
}

@Composable
private fun StrainCard(h: History, date: LocalDate, onClick: () -> Unit) {
    val strain = h.value(Metric.STRAIN, date) ?: 0.0
    val recovery = h.rest[date]?.score
    val target = Scores.strainTarget(recovery)
    GlassCard(accent = Pulse.Exercise, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("STRAIN COACH", style = MaterialTheme.typography.labelMedium, color = Pulse.TextHi, modifier = Modifier.weight(1f))
            Text(
                "TARGET ${target.start.toInt()}–${target.endInclusive.toInt()}",
                style = MaterialTheme.typography.labelSmall, color = Pulse.Exercise[0],
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            BigValue("%.1f".format(strain), Scores.strainLabel(strain).uppercase(), Modifier.weight(1f), size = 34)
        }
        Spacer(Modifier.height(4.dp))
        val note = when {
            strain >= target.endInclusive -> "You've reached today's optimal strain. Anything more adds fatigue."
            strain >= target.start -> "You're in the optimal zone for your recovery."
            date == LocalDate.now() ->
                "${"%.1f".format(target.start - strain)} more to reach the optimal zone for ${recovery?.let { "$it% recovery" } ?: "today"}."
            else -> "Finished below the optimal zone for that day's recovery."
        }
        Text(note, style = MaterialTheme.typography.labelMedium, color = Pulse.TextMid)
        Spacer(Modifier.height(14.dp))
        StrainGauge(strain, target, Pulse.Exercise)
    }
}

@Composable
private fun DayActivities(h: History, date: LocalDate) {
    val zone = ZoneId.systemDefault()
    val workouts = h.workouts.filter { it.start.atZone(zone).toLocalDate() == date }.sortedBy { it.start }
    val night = h.nights[date]
    SectionHeader(if (date == LocalDate.now()) "Today's activities" else "Activities")
    Spacer(Modifier.height(8.dp))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (night != null) ActivityRow(
            metricIcon(Metric.SLEEP), "Sleep", "${night.start.clock()} – ${night.end.clock()}",
            Duration.ofMinutes(night.asleepMin).hoursMinutes(), Pulse.Sleep,
        )
        workouts.forEach { w ->
            ActivityRow(
                workoutIcon(w.type), w.title, "${w.start.clock()} – ${w.end.clock()}",
                Duration.between(w.start, w.end).hoursMinutes(), workoutColors(w.type),
            )
        }
        if (night == null && workouts.isEmpty()) {
            GlassCard(padding = 16.dp) {
                Text("No sleep or workouts recorded for this day.", style = MaterialTheme.typography.bodyMedium, color = Pulse.TextLo)
            }
        }
    }
}

@Composable
private fun ActivityRow(icon: ImageVector, title: String, time: String, value: String, colors: List<Color>) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Pulse.Surface)
            .border(1.dp, Pulse.Stroke, RoundedCornerShape(16.dp))
            .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.width(78.dp).fillMaxHeight().background(Brush.verticalGradient(colors.map { it.copy(alpha = 0.85f) })),
            contentAlignment = Alignment.Center,
        ) {
            Text(value, color = Color.White, fontFamily = Numeric, fontSize = 17.sp, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.width(14.dp))
        Icon(icon, null, tint = colors[0], modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f).padding(vertical = 14.dp)) {
            Text(title.uppercase(), style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 0.8.sp), color = Pulse.TextHi)
            Text(time, style = MaterialTheme.typography.labelMedium, color = Pulse.TextLo)
        }
    }
}

@Composable
private fun KeyStats(h: History, date: LocalDate, goals: Goals, onOpen: (Metric) -> Unit) {
    SectionHeader("Key statistics", "30-day avg")
    Spacer(Modifier.height(4.dp))
    GlassCard(padding = 10.dp) {
        if (h.has(Metric.HRV)) MetricStatRow(h, date, Metric.HRV, onOpen, "HRV")
        if (h.has(Metric.RESTING_HR)) MetricStatRow(h, date, Metric.RESTING_HR, onOpen, "Resting HR")
        if (h.has(Metric.SLEEP)) MetricStatRow(h, date, Metric.SLEEP, onOpen, "Hours of sleep")
        if (h.has(Metric.STEPS)) MetricStatRow(h, date, Metric.STEPS, onOpen, goal = goals.steps)
        if (h.has(Metric.ACTIVE_KCAL)) MetricStatRow(h, date, Metric.ACTIVE_KCAL, onOpen, "Calories", goal = goals.activeKcal)
        if (h.has(Metric.EXERCISE)) MetricStatRow(h, date, Metric.EXERCISE, onOpen, goal = goals.exerciseMin)
        if (h.has(Metric.TOTAL_KCAL)) MetricStatRow(h, date, Metric.TOTAL_KCAL, onOpen, "Total energy")
    }
}

/**
 * The newer, slower-moving readings: vitals from the tracker and body, blood pressure and glucose
 * from scales, cuffs and CGMs. Only rows with data show, and the card hides when there are none.
 */
@Composable
private fun VitalsAndBody(h: History, date: LocalDate, onOpen: (Metric) -> Unit) {
    val vitals = listOf(Metric.SPO2, Metric.RESP_RATE, Metric.SKIN_TEMP).filter { h.has(it) }
    val bp = h.has(Metric.BP_SYSTOLIC) && h.has(Metric.BP_DIASTOLIC)
    val body = listOf(Metric.WEIGHT, Metric.BODY_FAT, Metric.LEAN_MASS, Metric.GLUCOSE).filter { h.has(it) }
    if (vitals.isEmpty() && !bp && body.isEmpty()) return
    SectionHeader("Vitals & body", "30-day avg")
    Spacer(Modifier.height(4.dp))
    GlassCard(padding = 10.dp) {
        vitals.forEach { MetricStatRow(h, date, it, onOpen, shortName(it)) }
        if (bp) BloodPressureRow(h, date) { onOpen(Metric.BP_SYSTOLIC) }
        body.forEach { MetricStatRow(h, date, it, onOpen, shortName(it)) }
    }
}

private fun shortName(m: Metric) = when (m) {
    Metric.SPO2 -> "Blood oxygen"
    Metric.RESP_RATE -> "Breathing rate"
    Metric.SKIN_TEMP -> "Skin temp vs baseline"
    else -> m.title
}

/** One metric against its 30-day average. Point-in-time metrics show the latest reading of the last ~week. */
@Composable
private fun MetricStatRow(h: History, date: LocalDate, m: Metric, onOpen: (Metric) -> Unit, name: String = m.title, goal: Int? = null) {
    val isToday = date == LocalDate.now()
    // Scales and cuffs aren't used daily, so allow an older last reading for body metrics.
    val maxAge = if (m.group == MetricGroup.BODY || m.group == MetricGroup.METABOLIC) 30L else 1L
    val latest = if (m.additive) h.value(m, date)?.let { DayValue(date, it) }
    else Periods.latest(h, m, date)?.takeIf { !it.date.isBefore(date.minusDays(maxAge)) }
    val v = latest?.value
    val base = (1L..30L).mapNotNull { h.value(m, (latest?.date ?: date).minusDays(it)) }.takeIf { it.size >= 3 }?.average()
    // A day in progress can't be fairly compared with full days, so show progress to goal instead.
    val partial = isToday && m.additive
    val up = if (v != null && base != null && !partial && abs(v - base) >= deadband(m)) v > base else null
    val stale = latest != null && latest.date.isBefore(date.minusDays(1))
    StatRow(
        metricIcon(m), name, v?.let { m.format(it) } ?: "--", m.displayUnit.takeIf { it != "steps" }.orEmpty(),
        baseline = when {
            partial && goal != null -> "Goal ${goal.grouped()}"
            stale -> "Last reading " + latest.date.shortDate()
            base != null -> "Avg ${m.format(base)}"
            else -> null
        },
        up = up,
        good = up?.let { u -> m.higherIsBetter?.let { it == u } },
        colors = Pulse.metric(m),
        onClick = { onOpen(m) },
    )
}

/** Below this, a difference from the average is noise and gets no arrow. */
private fun deadband(m: Metric) = when (m.decimals) { 0 -> 0.5; else -> 0.05 }

@Composable
private fun BloodPressureRow(h: History, date: LocalDate, onClick: () -> Unit) {
    val sys = Periods.latest(h, Metric.BP_SYSTOLIC, date)?.takeIf { !it.date.isBefore(date.minusDays(30)) }
    val dia = sys?.let { h.value(Metric.BP_DIASTOLIC, it.date) }
    val (label, _) = if (sys != null && dia != null) bpCategory(sys.value, dia) else "No recent reading" to Pulse.TextLo
    StatRow(
        Icons.Rounded.Speed, "Blood pressure",
        if (sys != null && dia != null) "${sys.value.roundToInt()}/${dia.roundToInt()}" else "--", "mmHg",
        baseline = label + (sys?.takeIf { it.date != date }?.let { " · " + it.date.shortDate() } ?: ""),
        up = null, good = null, colors = Pulse.Heart, onClick = onClick,
    )
}

@Composable
fun CoachBadge(status: ModelStatus) {
    val (text, color) = when (status) {
        ModelStatus.Ready -> "ON-DEVICE AI" to Pulse.Rest[0]
        is ModelStatus.Downloading -> "DOWNLOADING" to Pulse.Weight[0]
        ModelStatus.Checking -> "STARTING" to Pulse.TextMid
        is ModelStatus.Unavailable -> "BASIC" to Pulse.TextMid
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Lock, null, tint = color, modifier = Modifier.size(11.dp))
        Spacer(Modifier.width(4.dp))
        Text(text, style = MaterialTheme.typography.labelSmall, color = color)
    }
}

@Composable
fun ShimmerLines(lines: Int = 3) {
    val t = rememberInfiniteTransition(label = "shimmer")
    val a by t.animateFloat(0.04f, 0.12f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "a")
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(lines) { i ->
            Box(
                Modifier
                    .fillMaxWidth(if (i == lines - 1) 0.6f else 1f)
                    .height(12.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Pulse.ink(a))
            )
        }
    }
}

@Composable
private fun HeartCard(d: DayDetail?, onClick: () -> Unit) {
    GlassCard(accent = Pulse.Heart, onClick = onClick) {
        CardHeader(Icons.Rounded.MonitorHeart, "Heart rate", Pulse.Heart, trailing = "Through the day")
        if (d == null) {
            EmptyHint("Loading…")
            return@GlassCard
        }
        if (d.hrAvg == null && d.hourlyHr.isEmpty()) {
            EmptyHint("No heart rate readings for this day.")
            return@GlassCard
        }
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            BigValue(d.hrAvg?.toString() ?: "--", "avg bpm", Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                MiniStat("Min", d.hrMin?.toString() ?: "--")
                MiniStat("Max", d.hrMax?.toString() ?: "--", Pulse.Heart[0])
            }
        }
        if (d.hourlyHr.size >= 2) {
            Spacer(Modifier.height(18.dp))
            SmoothAreaChart(d.hourlyHr, Pulse.Heart, Modifier.fillMaxWidth().height(130.dp), xMin = 0f, xMax = 24f)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("12 AM", "6 AM", "12 PM", "6 PM", "12 AM").forEach {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = Pulse.TextLo)
                }
            }
        }
    }
}

@Composable
fun SleepCard(n: SleepNight?, title: String = "Sleep", onClick: (() -> Unit)? = null) {
    GlassCard(accent = Pulse.Sleep, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(metricIcon(Metric.SLEEP), Pulse.Sleep)
            Spacer(Modifier.width(12.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = Pulse.TextHi, modifier = Modifier.weight(1f))
            if (n != null) Pill("Score ${n.score} · ${Scores.sleepLabel(n.score)}", Pulse.score(n.score)[0])
        }
        if (n == null) {
            EmptyHint("No sleep recorded for this night.")
            return@GlassCard
        }
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            BigValue(Duration.ofMinutes(n.asleepMin).hoursMinutes(), "asleep", Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(bottom = 6.dp)) {
                Text(
                    "${n.start.clock()}  →  ${n.end.clock()}",
                    style = MaterialTheme.typography.labelMedium, color = Pulse.TextMid,
                )
                if (n.napMin > 0) Text(
                    "+ ${Duration.ofMinutes(n.napMin).hoursMinutes()} nap",
                    style = MaterialTheme.typography.labelSmall, color = Pulse.Sleep[1],
                )
            }
        }
        if (n.hasStages) {
            Spacer(Modifier.height(18.dp))
            Row {
                Column(Modifier.height(120.dp), verticalArrangement = Arrangement.SpaceAround) {
                    listOf("Awake", "REM", "Light", "Deep").forEach {
                        Text(it, style = MaterialTheme.typography.labelSmall, color = Pulse.TextLo, modifier = Modifier.width(44.dp))
                    }
                }
                Hypnogram(n.stages, n.start, n.end, Modifier.weight(1f).height(120.dp))
            }
            Spacer(Modifier.height(18.dp))
            val mins = mapOf(
                SleepStage.AWAKE to n.awakeMin, SleepStage.REM to n.remMin,
                SleepStage.LIGHT to n.lightMin, SleepStage.DEEP to n.deepMin,
            )
            SegmentBar(SleepStage.entries.map { mins.getValue(it).toFloat() to stageColor(it) })
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LegendDot(Pulse.StageDeep, "Deep", Duration.ofMinutes(n.deepMin).hoursMinutes())
                    LegendDot(Pulse.StageLight, "Light", Duration.ofMinutes(n.lightMin).hoursMinutes())
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LegendDot(Pulse.StageRem, "REM", Duration.ofMinutes(n.remMin).hoursMinutes())
                    LegendDot(Pulse.StageAwake, "Awake", Duration.ofMinutes(n.awakeMin).hoursMinutes())
                }
            }
        } else {
            EmptyHint("No sleep stage data for this night.")
        }
    }
}

@Composable
private fun SampleFootnote() {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Text("Showing generated sample data · switch in You", style = MaterialTheme.typography.labelSmall, color = Pulse.TextLo)
    }
}

@Composable
private fun NewTypesBanner(types: List<String>, onAction: (allow: Boolean) -> Unit) {
    GlassCard(accent = Pulse.Rest, padding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Rounded.Spa, Pulse.Rest)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("New in Pulse 1.1", style = MaterialTheme.typography.labelLarge, color = Pulse.TextHi)
                Text(
                    "Pulse can now show ${types.joinToString()}. Allow access to see them.",
                    style = MaterialTheme.typography.labelSmall, color = Pulse.TextLo,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("Allow access", Pulse.Rest[0], onClick = { onAction(true) })
            Pill("Not now", Pulse.TextMid, onClick = { onAction(false) })
        }
    }
}

@Composable
private fun PermissionBanner(count: Int, onGrant: () -> Unit) {
    GlassCard(accent = Pulse.Weight, onClick = onGrant, padding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Rounded.Spa, Pulse.Weight)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "$count data type${if (count == 1) "" else "s"} not shared",
                    style = MaterialTheme.typography.labelLarge, color = Pulse.TextHi,
                )
                Text(
                    "Allow access for a more accurate Recovery",
                    style = MaterialTheme.typography.labelSmall, color = Pulse.TextLo,
                )
            }
            Pill("Allow", Pulse.Weight[0])
        }
    }
}
