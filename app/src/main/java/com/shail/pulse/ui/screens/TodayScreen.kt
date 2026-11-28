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
import com.shail.pulse.data.HealthRepository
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
import com.shail.pulse.ui.components.Hypnogram
import com.shail.pulse.ui.components.IconBadge
import com.shail.pulse.ui.components.LegendDot
import com.shail.pulse.ui.components.MiniStat
import com.shail.pulse.ui.components.SectionHeader
import com.shail.pulse.ui.components.SegmentBar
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
    pending: Set<String> = emptySet(),
    onOpenVitals: () -> Unit = {},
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
                { LoadingProgressCard(pending) },
                { TodaysCall(h, date, brief, coachStatus, onOpenCoach, onOpenMetric) },
                { OvernightTiles(h, date, onOpenMetric) },
                { VitalsCheckCard(h, date, onOpenVitals) },
                { ActivityCard(h, date, goals, HealthRepository.TOTAL_ENERGY_PERMISSION in pending, onOpenMetric) },
                { YourDayCard(h, date, detail, HealthRepository.HEART_RATE_PERMISSION in pending, onOpenMetric) },
                { LongTermTiles(h, date, profile, labsInMmol, { onOpenMetric(Metric.HEALTH_AGE) }, onOpenLabs) },
                { BodyCard(h, date, onOpenVitals) },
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
