package com.shail.pulse.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shail.pulse.SyncStatus
import com.shail.pulse.coach.CoachViewModel
import com.shail.pulse.data.Appearance
import com.shail.pulse.data.DayDetail
import com.shail.pulse.data.Goals
import com.shail.pulse.data.History
import com.shail.pulse.data.ImportRange
import com.shail.pulse.data.Metric
import com.shail.pulse.data.Profile
import com.shail.pulse.data.Range
import com.shail.pulse.ui.screens.CoachScreen
import com.shail.pulse.ui.screens.MetabolicScreen
import com.shail.pulse.ui.screens.MetricDetailScreen
import com.shail.pulse.ui.screens.VitalsScreen
import com.shail.pulse.ui.screens.ProfileScreen
import com.shail.pulse.ui.screens.TodayScreen
import com.shail.pulse.ui.screens.TrendsScreen
import com.shail.pulse.ui.theme.Pulse
import java.time.LocalDate

/** Full screens opened from Overview or You, drawn over the tabs. */
enum class SubScreen { VITALS, METABOLIC }

enum class Tab(val label: String, val icon: ImageVector) {
    TODAY("Overview", Icons.Rounded.Home),
    COACH("Coach", Icons.Rounded.AutoAwesome),
    TRENDS("Trends", Icons.Rounded.Insights),
    YOU("You", Icons.Rounded.Person),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PulseApp(
    history: History,
    refreshing: Boolean,
    sync: SyncStatus,
    date: LocalDate,
    detail: DayDetail?,
    goals: Goals,
    missingPermissions: Int,
    onRefresh: () -> Unit,
    onSync: () -> Unit,
    onDate: (LocalDate) -> Unit,
    onGoals: ((Goals) -> Goals) -> Unit,
    onSampleMode: (Boolean) -> Unit,
    onManagePermissions: () -> Unit,
    onOpenHealthConnect: () -> Unit,
    appearance: Appearance,
    onAppearance: (Appearance) -> Unit,
    profile: Profile,
    scoringProfile: Profile,
    onProfile: ((Profile) -> Profile) -> Unit,
    labsInMmol: Boolean,
    onLabsInMmol: (Boolean) -> Unit,
    historyAccess: Boolean,
    pending: Set<String>,
    newTypes: List<String>,
    onNewTypes: (allow: Boolean) -> Unit,
    importRange: ImportRange,
    onImportRange: (ImportRange) -> Unit,
) {
    val coach: CoachViewModel = viewModel()
    val coachStatus by coach.status.collectAsStateWithLifecycle()
    val brief by coach.brief.collectAsStateWithLifecycle()
    val messages by coach.messages.collectAsStateWithLifecycle()
    val busy by coach.busy.collectAsStateWithLifecycle()
    LaunchedEffect(history, goals, scoringProfile) { coach.update(history, goals, scoringProfile) }

    var tab by rememberSaveable { mutableStateOf(Tab.TODAY) }
    var trendsRange by rememberSaveable { mutableStateOf(Range.WEEK) }
    var openMetric by rememberSaveable { mutableStateOf<Metric?>(null) }
    var detailRange by rememberSaveable { mutableStateOf(Range.WEEK) }
    var pendingQuestion by remember { mutableStateOf<String?>(null) }
    var sub by rememberSaveable { mutableStateOf<SubScreen?>(null) }
    var shownSub by remember { mutableStateOf(sub) }
    if (sub != null) shownSub = sub
    // "All" disappears when the import range shrinks to a year or less.
    val ranges = Range.available(history)
    LaunchedEffect(ranges) {
        if (trendsRange !in ranges) trendsRange = Range.YEAR
        if (detailRange !in ranges) detailRange = Range.YEAR
    }
    // Keep the last metric around so the exit animation has something to draw.
    var shownMetric by remember { mutableStateOf(openMetric) }
    if (openMetric != null) shownMetric = openMetric

    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 68.dp
    val imeOpen = WindowInsets.isImeVisible

    fun open(m: Metric, range: Range = Range.WEEK) {
        detailRange = range
        openMetric = m
    }

    fun askCoach(q: String?) {
        pendingQuestion = q
        openMetric = null
        sub = null
        tab = Tab.COACH
    }

    BackHandler(enabled = openMetric == null && sub == null && tab != Tab.TODAY) { tab = Tab.TODAY }
    BackHandler(enabled = openMetric == null && sub != null) { sub = null }
    BackHandler(enabled = openMetric != null) { openMetric = null }

    Box(Modifier.fillMaxSize().background(Pulse.Bg)) {
        Crossfade(tab, label = "tab") { t ->
            when (t) {
                Tab.TODAY -> TodayScreen(
                    h = history, date = date, detail = detail, goals = goals, refreshing = refreshing,
                    sync = sync, brief = brief, coachStatus = coachStatus,
                    bottomInset = bottomInset, onRefresh = onRefresh, onDate = onDate,
                    onOpenMetric = { open(it) },
                    onOpenCoach = ::askCoach,
                    missingPermissions = missingPermissions,
                    onGrant = onManagePermissions,
                    profile = scoringProfile,
                    labsInMmol = labsInMmol,
                    onOpenLabs = { sub = SubScreen.METABOLIC },
                    onOpenVitals = { sub = SubScreen.VITALS },
                    pending = pending,
                    newTypes = if (missingPermissions == 0) newTypes else emptyList(),
                    onNewTypes = onNewTypes,
                )
                Tab.COACH -> CoachScreen(
                    h = history, status = coachStatus, brief = brief, messages = messages, busy = busy,
                    bottomInset = bottomInset,
                    pendingQuestion = pendingQuestion,
                    onConsumePending = { pendingQuestion = null },
                    onAsk = coach::ask, onStop = coach::stop, onClear = coach::clearChat, onRetry = coach::retryModel,
                )
                Tab.TRENDS -> TrendsScreen(
                    h = history, goals = goals, range = trendsRange, bottomInset = bottomInset,
                    onRange = { trendsRange = it }, onOpenMetric = { open(it, trendsRange) },
                )
                Tab.YOU -> ProfileScreen(
                    h = history, goals = goals, bottomInset = bottomInset, onGoals = onGoals,
                    onSampleMode = onSampleMode, onManagePermissions = onManagePermissions,
                    onOpenHealthConnect = onOpenHealthConnect,
                    appearance = appearance, onAppearance = onAppearance,
                    profile = profile, onProfile = onProfile,
                    historyAccess = historyAccess, importRange = importRange, onImportRange = onImportRange,
                    labsInMmol = labsInMmol, onLabsInMmol = onLabsInMmol,
                    onOpenMetabolic = { sub = SubScreen.METABOLIC },
                )
            }
        }

        AnimatedVisibility(
            visible = openMetric == null && sub == null && !imeOpen,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            BottomBar(tab) { tab = it }
        }

        AnimatedVisibility(
            visible = sub != null,
            enter = slideInHorizontally { it } + fadeIn(),
            exit = slideOutHorizontally { it } + fadeOut(),
        ) {
            when (shownSub) {
                SubScreen.VITALS -> VitalsScreen(history, onBack = { sub = null }, onOpenMetric = { open(it) })
                SubScreen.METABOLIC -> MetabolicScreen(
                    history, profile, scoringProfile, onProfile, labsInMmol, onLabsInMmol,
                    onBack = { sub = null }, onOpenMetric = { open(it) },
                )
                null -> Unit
            }
        }

        AnimatedVisibility(
            visible = openMetric != null,
            enter = slideInHorizontally { it } + fadeIn(),
            exit = slideOutHorizontally { it } + fadeOut(),
        ) {
            shownMetric?.let { m ->
                MetricDetailScreen(
                    h = history, metric = m, goals = goals, range = detailRange,
                    onRange = { detailRange = it },
                    onBack = { openMetric = null },
                    onOpenDay = { d ->
                        onDate(d)
                        openMetric = null
                        sub = null
                        tab = Tab.TODAY
                    },
                    onAskCoach = ::askCoach,
                    profile = profile, onProfile = onProfile, labsInMmol = labsInMmol,
                )
            }
        }
    }
}

/** Flat, full-width WHOOP-style tab bar with a glowing indicator over the active tab. */
@Composable
private fun BottomBar(selected: Tab, onSelect: (Tab) -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Pulse.Bg.copy(alpha = 0.97f))
            .navigationBarsPadding()
    ) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Pulse.Stroke))
        Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
            Tab.entries.forEach { t ->
                val active = t == selected
                val tint by animateColorAsState(if (active) Pulse.TextHi else Pulse.TextLo, label = "tint")
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSelect(t) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        Modifier
                            .width(28.dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (active) Brush.horizontalGradient(Pulse.Rest) else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent)))
                    )
                    Spacer(Modifier.height(8.dp))
                    Icon(t.icon, t.label, tint = if (active && t == Tab.COACH) Pulse.Rest[0] else tint, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.height(3.dp))
                    Text(t.label.uppercase(), style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = tint)
                }
            }
        }
    }
}
