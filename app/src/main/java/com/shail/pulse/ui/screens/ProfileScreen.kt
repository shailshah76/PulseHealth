package com.shail.pulse.ui.screens

import android.os.Build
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shail.pulse.data.Accent
import com.shail.pulse.data.Appearance
import com.shail.pulse.data.DarkStyle
import com.shail.pulse.data.Goals
import com.shail.pulse.data.History
import com.shail.pulse.data.ImportRange
import com.shail.pulse.data.LightStyle
import com.shail.pulse.data.Metabolic
import com.shail.pulse.data.SampleData
import com.shail.pulse.data.Metric
import com.shail.pulse.data.Profile
import com.shail.pulse.data.ThemeMode
import com.shail.pulse.ui.components.EnterAnimated
import com.shail.pulse.ui.components.GlassCard
import com.shail.pulse.ui.components.IconBadge
import com.shail.pulse.ui.components.ImportPicker
import com.shail.pulse.ui.components.LabEditor
import com.shail.pulse.ui.components.ProfileEditor
import com.shail.pulse.ui.components.SegmentedControl
import com.shail.pulse.ui.components.levelColor
import com.shail.pulse.ui.grouped
import com.shail.pulse.ui.theme.Pulse
import com.shail.pulse.ui.theme.accentColors
import com.shail.pulse.ui.theme.palette
import java.time.LocalDate

@Composable
fun ProfileScreen(
    h: History,
    goals: Goals,
    bottomInset: Dp,
    onGoals: ((Goals) -> Goals) -> Unit,
    onSampleMode: (Boolean) -> Unit,
    onManagePermissions: () -> Unit,
    onOpenHealthConnect: () -> Unit,
    appearance: Appearance,
    onAppearance: (Appearance) -> Unit,
    profile: Profile,
    onProfile: ((Profile) -> Profile) -> Unit,
    historyAccess: Boolean,
    importRange: ImportRange,
    onImportRange: (ImportRange) -> Unit,
    labsInMmol: Boolean,
    onLabsInMmol: (Boolean) -> Unit,
    onOpenMetabolic: () -> Unit = {},
) {
    Box(Modifier.fillMaxSize().background(Pulse.Bg)) {
        AmbientGlow(Pulse.Move[0])
        val sections: List<@Composable () -> Unit> = listOf(
            {
                Column(Modifier.padding(top = 8.dp)) {
                    Text("SETTINGS", style = MaterialTheme.typography.labelMedium, color = Pulse.TextLo)
                    Spacer(Modifier.height(4.dp))
                    Text("You", style = MaterialTheme.typography.headlineLarge, color = Pulse.TextHi)
                }
            },
            { SummaryCard(h) },
            {
                GlassCard {
                    Text("Your details", style = MaterialTheme.typography.titleMedium, color = Pulse.TextHi)
                    Spacer(Modifier.height(4.dp))
                    Text("Used for Health Age. Stored only on this phone.", style = MaterialTheme.typography.labelMedium, color = Pulse.TextLo)
                    Spacer(Modifier.height(6.dp))
                    ProfileEditor(profile, h.heightCm, onProfile)
                }
            },
            { LabsLink(h, profile, labsInMmol, onOpenMetabolic) },
            { AppearanceCard(appearance, onAppearance) },
            {
                GlassCard {
                    Text("Daily goals", style = MaterialTheme.typography.titleMedium, color = Pulse.TextHi)
                    Spacer(Modifier.height(4.dp))
                    Text("Used for your rings, charts and Sleep score.", style = MaterialTheme.typography.labelMedium, color = Pulse.TextLo)
                    Spacer(Modifier.height(12.dp))
                    GoalRow(Metric.STEPS, "Steps", goals.steps.grouped()) { d -> onGoals { it.copy(steps = (it.steps + d * 500).coerceIn(1_000, 50_000)) } }
                    HorizontalDivider(color = Pulse.Stroke)
                    GoalRow(Metric.ACTIVE_KCAL, "Move", "${goals.activeKcal} kcal") { d -> onGoals { it.copy(activeKcal = (it.activeKcal + d * 25).coerceIn(50, 3_000)) } }
                    HorizontalDivider(color = Pulse.Stroke)
                    GoalRow(Metric.EXERCISE, "Exercise", "${goals.exerciseMin} min") { d -> onGoals { it.copy(exerciseMin = (it.exerciseMin + d * 5).coerceIn(5, 300)) } }
                    HorizontalDivider(color = Pulse.Stroke)
                    GoalRow(Metric.SLEEP, "Sleep", "%.1f h".format(goals.sleepHours)) { d -> onGoals { it.copy(sleepHours = (it.sleepHours + d * 0.5).coerceIn(5.0, 11.0)) } }
                }
            },
            {
                GlassCard {
                    Text("Data", style = MaterialTheme.typography.titleMedium, color = Pulse.TextHi)
                    Spacer(Modifier.height(12.dp))
                    Text("Import history from", style = MaterialTheme.typography.labelLarge, color = Pulse.TextHi)
                    Text(
                        "How far back Pulse reads Health Connect. Longer ranges take longer to sync the first time.",
                        style = MaterialTheme.typography.labelSmall, color = Pulse.TextLo,
                    )
                    Spacer(Modifier.height(10.dp))
                    ImportPicker(importRange, onImportRange)
                    if (!historyAccess && !h.isSample && importRange.start(LocalDate.now()).isBefore(LocalDate.now().minusDays(30))) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Past data access is off, so Health Connect only shares about 30 days before you connected Pulse. " +
                                "Turn it on under Manage access.",
                            style = MaterialTheme.typography.labelSmall, color = Pulse.Weight[0],
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider(color = Pulse.Stroke)
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Sample data", style = MaterialTheme.typography.labelLarge, color = Pulse.TextHi)
                            Text("Explore Pulse with a generated year of data", style = MaterialTheme.typography.labelSmall, color = Pulse.TextLo)
                        }
                        Switch(
                            checked = h.isSample,
                            onCheckedChange = onSampleMode,
                            colors = SwitchDefaults.colors(checkedTrackColor = Pulse.Move[0], uncheckedTrackColor = Pulse.Surface),
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ActionButton("Manage access", Modifier.weight(1f), onManagePermissions)
                        ActionButton("Health Connect", Modifier.weight(1f), onOpenHealthConnect)
                    }
                }
            },
            {
                GlassCard {
                    Text("About your scores", style = MaterialTheme.typography.titleMedium, color = Pulse.TextHi)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Recovery blends last night's sleep, HRV and resting heart rate against your own " +
                            "30-day baseline, plus your weekly sleep balance and yesterday's activity load.\n\n" +
                            "Sleep score weighs time asleep against your goal, the share of deep and REM sleep, " +
                            "and how efficiently you slept.\n\n" +
                            "Strain (0-21) tracks the day's cardio load from active energy and exercise; " +
                            "your Recovery sets how much strain is optimal.\n\n" +
                            "Coach runs Gemini Nano on this phone, so your data never leaves it.\n\n" +
                            "Pulse is not a medical device. Scores are for general wellness only.",
                        style = MaterialTheme.typography.bodyMedium, color = Pulse.TextMid,
                    )
                }
            },
            {
                Text(
                    "Pulse · read-only · your data never leaves this phone",
                    style = MaterialTheme.typography.labelSmall, color = Pulse.TextLo,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                )
            },
        )
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomInset + 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item { Spacer(Modifier.statusBarsPadding()) }
            sections.forEachIndexed { i, s -> item { EnterAnimated(i) { s() } } }
        }
        StatusBarScrim()
    }
}

/** Lab results now live on the Metabolic health screen; this row shows the headline and opens it. */
@Composable
private fun LabsLink(h: History, profile: Profile, mmol: Boolean, onOpen: () -> Unit) {
    // Same as the Overview: sample mode without your own labs shows the sample person's.
    val p = if (h.isSample && !profile.hasLabs) SampleData.profile else profile
    val summary = Metabolic.summary(h, p, mmol = mmol)
    GlassCard(accent = if (summary != null) Pulse.Weight else null, onClick = onOpen) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Lab results & metabolic health", style = MaterialTheme.typography.titleMedium, color = Pulse.TextHi)
                Spacer(Modifier.height(2.dp))
                Text(
                    summary?.let { "${it.primary.name} ${it.primary.display} · ${it.headline}" }
                        ?: "Add blood test results to estimate insulin resistance",
                    style = MaterialTheme.typography.labelMedium, color = summary?.let { levelColor(it.level) } ?: Pulse.TextLo,
                )
            }
            Text("›", style = MaterialTheme.typography.headlineMedium, color = Pulse.TextLo)
        }
    }
}

@Composable
private fun SummaryCard(h: History) {
    val days = h.series.values.flatMap { it.keys }.toSet().size
    GlassCard(accent = Pulse.Sleep) {
        Row {
            Summary("${h.nights.size}", "nights tracked", Modifier.weight(1f))
            Summary("$days", "days with data", Modifier.weight(1f))
            Summary("${h.workouts.size}", "workouts", Modifier.weight(1f))
        }
    }
}

@Composable
private fun Summary(value: String, label: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.headlineMedium, color = Pulse.TextHi)
        Text(label, style = MaterialTheme.typography.labelSmall, color = Pulse.TextLo)
    }
}

@Composable
private fun GoalRow(m: Metric, label: String, value: String, onStep: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        IconBadge(metricIcon(m), Pulse.metric(m))
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = Pulse.TextHi, modifier = Modifier.weight(1f))
        CircleIconButton(Icons.Rounded.Remove, size = 32.dp) { onStep(-1) }
        Text(
            value, style = MaterialTheme.typography.titleMedium, color = Pulse.TextHi,
            textAlign = TextAlign.Center, modifier = Modifier.widthIn(min = 84.dp),
        )
        CircleIconButton(Icons.Rounded.Add, size = 32.dp) { onStep(1) }
    }
}

@Composable
private fun ActionButton(text: String, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(50))
            .background(Pulse.SurfaceHi)
            .border(1.dp, Pulse.ink(0.08f), RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = Pulse.TextHi)
    }
}

@Composable
private fun AppearanceCard(a: Appearance, onChange: (Appearance) -> Unit) {
    val dynamicSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val dynamicOn = a.dynamicColor && dynamicSupported
    GlassCard {
        Text("Appearance", style = MaterialTheme.typography.titleMedium, color = Pulse.TextHi)
        Spacer(Modifier.height(4.dp))
        Text("System follows your phone's dark theme setting.", style = MaterialTheme.typography.labelMedium, color = Pulse.TextLo)
        Spacer(Modifier.height(14.dp))
        SegmentedControl(ThemeMode.entries, a.mode, { it.label }) { onChange(a.copy(mode = it)) }

        Spacer(Modifier.height(16.dp))
        ThemeLabel("Dark theme")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DarkStyle.entries.forEach { st ->
                val p = palette(true, a.copy(darkStyle = st))
                ThemeSwatch(st.label, p.bg, p.surface, p.rest, a.darkStyle == st && !dynamicOn, Modifier.weight(1f)) { onChange(a.copy(darkStyle = st)) }
            }
        }
        Spacer(Modifier.height(12.dp))
        ThemeLabel("Light theme")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LightStyle.entries.forEach { st ->
                val p = palette(false, a.copy(lightStyle = st))
                ThemeSwatch(st.label, p.bg, p.surface, p.rest, a.lightStyle == st && !dynamicOn, Modifier.weight(1f)) { onChange(a.copy(lightStyle = st)) }
            }
            Spacer(Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        ThemeLabel("Accent")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Accent.entries.forEach { ac ->
                val c = accentColors(ac, Pulse.isDark)
                val selected = a.accent == ac && !dynamicOn
                Box(
                    Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(c))
                        .border(if (selected) 3.dp else 0.dp, if (selected) Pulse.TextHi else Color.Transparent, CircleShape)
                        .selectable(selected = selected, role = Role.RadioButton) { onChange(a.copy(accent = ac)) }
                        .semantics { contentDescription = "${ac.label} accent" },
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Material You colours", style = MaterialTheme.typography.labelLarge, color = Pulse.TextHi)
                Text(
                    if (dynamicSupported) "Use your wallpaper's colours instead of the theme and accent above"
                    else "Needs Android 12 or newer",
                    style = MaterialTheme.typography.labelSmall, color = Pulse.TextLo,
                )
            }
            Switch(
                checked = dynamicOn,
                enabled = dynamicSupported,
                onCheckedChange = { onChange(a.copy(dynamicColor = it)) },
                colors = SwitchDefaults.colors(checkedTrackColor = Pulse.Rest[0], uncheckedTrackColor = Pulse.Surface),
            )
        }
    }
}

@Composable
private fun ThemeLabel(text: String) {
    Text(text.uppercase(), style = MaterialTheme.typography.labelSmall, color = Pulse.TextLo, modifier = Modifier.padding(bottom = 8.dp))
}

/** A mini preview of a theme: its background, a card and the accent. */
@Composable
private fun ThemeSwatch(label: String, bg: Color, card: Color, accent: List<Color>, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(54.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(bg)
                .border(if (selected) 2.dp else 1.dp, if (selected) Pulse.Rest[0] else Pulse.Stroke, RoundedCornerShape(14.dp))
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .padding(8.dp),
        ) {
            Box(Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)).background(card)) {
                Box(Modifier.align(Alignment.BottomStart).padding(6.dp).width(26.dp).height(5.dp).clip(RoundedCornerShape(3.dp)).background(Brush.horizontalGradient(accent)))
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = if (selected) Pulse.TextHi else Pulse.TextMid)
    }
}
