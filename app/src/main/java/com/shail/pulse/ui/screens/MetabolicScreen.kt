package com.shail.pulse.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shail.pulse.data.History
import com.shail.pulse.data.LabUnits
import com.shail.pulse.data.MarkerKind
import com.shail.pulse.data.Metabolic
import com.shail.pulse.data.MetabolicMarker
import com.shail.pulse.data.Metric
import com.shail.pulse.data.Profile
import com.shail.pulse.ui.components.GlassCard
import com.shail.pulse.ui.components.PastDatePickerDialog
import com.shail.pulse.ui.components.SegmentedControl
import com.shail.pulse.ui.components.TirBar
import com.shail.pulse.ui.components.ZoneGauge
import com.shail.pulse.ui.components.levelColor
import com.shail.pulse.ui.shortDate
import com.shail.pulse.ui.theme.Numeric
import com.shail.pulse.ui.theme.Pulse
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt

/** Insulin sensitivity from labs, every marker on its gauge, CGM glucose, and lab entry. */
@Composable
fun MetabolicScreen(
    h: History,
    profile: Profile,
    scoringProfile: Profile,
    onProfile: ((Profile) -> Profile) -> Unit,
    mmol: Boolean,
    onMmol: (Boolean) -> Unit,
    onBack: () -> Unit,
    onOpenMetric: (Metric) -> Unit,
) {
    // Sample mode without your own labs scores with the sample person's, same as the Overview.
    val sampleLabs = h.isSample && !profile.hasLabs && scoringProfile.hasLabs
    val summary = Metabolic.summary(h, if (sampleLabs) scoringProfile else profile, h.last, mmol)
    Box(Modifier.fillMaxSize().background(Pulse.Bg)) {
        AmbientGlow(Pulse.Weight[0])
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item { Spacer(Modifier.statusBarsPadding()) }
            item { ScreenTitle("Metabolic health", onBack) }
            if (summary != null) item {
                GlassCard(accent = Pulse.Weight) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CardLabel("Insulin sensitivity", Modifier.weight(1f))
                        Text(
                            listOfNotNull((if (sampleLabs) scoringProfile else profile).labDate?.let { "Labs ${it.shortDate()}" }, summary.sourceLabel.takeIf { "HEALTH" in it }?.let { "Health Connect" }).joinToString(" + ").uppercase(),
                            style = MaterialTheme.typography.labelSmall, color = Pulse.TextLo,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    val p = summary.primary
                    Row(verticalAlignment = Alignment.Bottom) {
                        Column(Modifier.weight(1f)) {
                            Text(p.name.uppercase(), style = MaterialTheme.typography.labelSmall, color = Pulse.TextLo)
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(p.display, fontFamily = Numeric, fontSize = 44.sp, color = Pulse.TextHi)
                                if (p.unit.isNotEmpty()) Text(" ${p.unit}", style = MaterialTheme.typography.labelMedium, color = Pulse.TextLo, modifier = Modifier.padding(bottom = 7.dp))
                            }
                        }
                        Pill(summary.headline, levelColor(summary.level))
                    }
                    Spacer(Modifier.height(8.dp))
                    ZoneGauge(p.value, markerZones(p.kind))
                    Metabolic.headroom(p)?.let {
                        Text("${p.level.label}, $it.", style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.2.sp), color = Pulse.TextMid)
                    }
                    summary.markers.filter { it != p }.forEach { m -> MarkerRow(m) }
                    if (summary.missing.isNotEmpty() && summary.markers.none { it.kind == MarkerKind.HOMA_IR }) {
                        Spacer(Modifier.height(10.dp))
                        Text("Add ${summary.missing.joinToString(", ")} below for a fuller picture.", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp), color = Pulse.TextLo)
                    }
                }
            }
            if (h.glucose.isNotEmpty()) item { GlucoseCard(h) { onOpenMetric(Metric.GLUCOSE) } }
            item { LabEntryCard(profile, onProfile, mmol, onMmol, summary == null || sampleLabs, sampleLabs) }
            item {
                Text(
                    "Pulse is not a medical device. Use fasting results (8+ hours without food) and talk to your doctor about them.",
                    style = MaterialTheme.typography.labelSmall, color = Pulse.TextLo, modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
            item { Spacer(Modifier.navigationBarsPadding()) }
        }
        StatusBarScrim()
    }
}

@Composable
private fun MarkerRow(m: MetabolicMarker) {
    Spacer(Modifier.height(12.dp))
    HorizontalDivider(color = Pulse.Stroke)
    Spacer(Modifier.height(12.dp))
    Row(verticalAlignment = Alignment.Bottom) {
        Text(m.name, style = MaterialTheme.typography.labelLarge, color = Pulse.TextHi, modifier = Modifier.weight(1f))
        Text(m.display, fontFamily = Numeric, fontSize = 20.sp, color = Pulse.TextHi)
        if (m.unit.isNotEmpty()) Text(" ${m.unit}", style = MaterialTheme.typography.labelMedium, color = Pulse.TextLo)
        Text(
            "  ${m.level.label.uppercase()}", style = MaterialTheme.typography.labelSmall, color = levelColor(m.level),
            modifier = Modifier.padding(bottom = 3.dp),
        )
    }
    Spacer(Modifier.height(6.dp))
    ZoneGauge(m.value, markerZones(m.kind))
    Text(
        listOfNotNull(m.source, Metabolic.headroom(m)).joinToString(" · "),
        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp), color = Pulse.TextLo,
    )
}

/** CGM: the latest day's average, time in range split low / in / high, and day-to-day variability. */
@Composable
private fun GlucoseCard(h: History, onClick: () -> Unit) {
    val date = h.glucose.keys.max()
    val g = h.glucose.getValue(date)
    val recent = (0L..13L).mapNotNull { h.glucose[date.minusDays(it)] }
    GlassCard(accent = Pulse.Distance, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CardLabel(if (date == LocalDate.now()) "Glucose today" else "Glucose · ${date.shortDate()}", Modifier.weight(1f))
            Text("${recent.size}-DAY VIEW", style = MaterialTheme.typography.labelSmall, color = Pulse.TextLo)
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Stat2("${g.avg.roundToInt()}", "mg/dL avg", 32)
            g.inRangePct?.let { Stat2("${it.roundToInt()}%", "in range", 22) }
            g.cvPct?.let { Stat2("${it.roundToInt()}%", "CV", 22) }
        }
        if (g.inRangePct != null) {
            val low = g.lowPct ?: 0.0
            val high = g.highPct ?: (100 - g.inRangePct - low).coerceAtLeast(0.0)
            Spacer(Modifier.height(10.dp))
            TirBar(low, g.inRangePct, high)
            Spacer(Modifier.height(4.dp))
            Row {
                Text("Low ${low.roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = Pulse.TextLo, modifier = Modifier.weight(1f))
                Text("In range ${g.inRangePct.roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = Pulse.score(90)[0], modifier = Modifier.weight(1f))
                Text("High ${high.roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = Pulse.TextLo)
            }
        }
        Spacer(Modifier.height(8.dp))
        val avg14 = recent.map { it.avg }.average()
        val tir14 = recent.mapNotNull { it.inRangePct }.takeIf { it.isNotEmpty() }?.average()
        Text(
            "${recent.size}-day average ${avg14.roundToInt()} mg/dL" + (tir14?.let { ", ${it.roundToInt()}% in range. " + if (it >= 90) "Steady, healthy control." else if (it >= 70) "Within the clinical target." else "Below the 70% target." } ?: "."),
            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.2.sp), color = Pulse.TextMid,
        )
    }
}

@Composable
private fun Stat2(value: String, label: String, size: Int) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(value, fontFamily = Numeric, fontSize = size.sp, color = Pulse.TextHi)
        Text(" $label", style = MaterialTheme.typography.labelMedium, color = Pulse.TextLo, modifier = Modifier.padding(bottom = 3.dp))
    }
}

private data class LabSpec(
    val label: String,
    val get: (Profile) -> Double?,
    val set: (Profile, Double?) -> Profile,
    val perMmol: Double?,
    val range: ClosedFloatingPointRange<Double>,
    val unit: String,
    val decimals: Int,
)

private val LAB_SPECS = listOf(
    LabSpec("Fasting glucose", { it.fastingGlucose?.toDouble() }, { p, v -> p.copy(fastingGlucose = v?.roundToInt()) }, LabUnits.GLUCOSE, 40.0..400.0, "mg/dL", 0),
    LabSpec("Fasting insulin", { it.fastingInsulin }, { p, v -> p.copy(fastingInsulin = v) }, null, 0.5..100.0, "µIU/mL", 1),
    LabSpec("Triglycerides", { it.triglycerides?.toDouble() }, { p, v -> p.copy(triglycerides = v?.roundToInt()) }, LabUnits.TRIGLYCERIDES, 20.0..1000.0, "mg/dL", 0),
    LabSpec("HDL", { it.hdl?.toDouble() }, { p, v -> p.copy(hdl = v?.roundToInt()) }, LabUnits.CHOLESTEROL, 10.0..150.0, "mg/dL", 0),
    LabSpec("HbA1c", { it.a1c }, { p, v -> p.copy(a1c = v?.let { (it * 10).roundToInt() / 10.0 }) }, null, 3.5..15.0, "%", 1),
    LabSpec("LDL", { it.ldl?.toDouble() }, { p, v -> p.copy(ldl = v?.roundToInt()) }, LabUnits.CHOLESTEROL, 20.0..300.0, "mg/dL", 0),
)

/** Type values straight from the report; the markers above update as you type. */
@Composable
private fun LabEntryCard(
    profile: Profile,
    onProfile: ((Profile) -> Profile) -> Unit,
    mmol: Boolean,
    onMmol: (Boolean) -> Unit,
    empty: Boolean,
    sampleLabs: Boolean = false,
) {
    var picking by remember { mutableStateOf(false) }
    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CardLabel(if (empty) "Add lab results" else "Lab results", Modifier.weight(1f))
        }
        Spacer(Modifier.height(4.dp))
        Text(
            when {
                sampleLabs -> "Showing sample lab results above until you add your own."
                empty -> "Type values from your blood test to estimate insulin resistance (HOMA-IR, TyG and TG/HDL)."
                else -> "Type values from your report. Results above update as you type."
            },
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp), color = Pulse.TextLo,
        )
        Spacer(Modifier.height(12.dp))
        SegmentedControl(listOf(false, true), mmol, { if (it) "mmol/L" else "mg/dL" }, onMmol)
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Test date", style = MaterialTheme.typography.labelLarge, color = Pulse.TextHi, modifier = Modifier.weight(1f))
            Pill(profile.labDate?.shortDate() ?: "Set date", Pulse.Rest[0], onClick = { picking = true })
        }
        LAB_SPECS.chunked(2).forEach { pair ->
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { spec -> LabField(spec, profile, onProfile, mmol, Modifier.weight(1f)) }
            }
        }
    }
    if (picking) PastDatePickerDialog(
        initial = profile.labDate ?: LocalDate.now(),
        title = "Test date",
        onDismiss = { picking = false },
        onPick = { d -> picking = false; onProfile { it.copy(labDate = d) } },
    )
}

@Composable
private fun LabField(spec: LabSpec, profile: Profile, onProfile: ((Profile) -> Profile) -> Unit, mmol: Boolean, modifier: Modifier) {
    val factor = spec.perMmol?.takeIf { mmol }
    val unit = if (factor != null) "mmol/L" else spec.unit
    val decimals = if (factor != null) 1 else spec.decimals
    fun show(v: Double?) = v?.let { String.format(Locale.US, "%.${decimals}f", if (factor != null) it / factor else it) }.orEmpty()
    // Re-seed the text when the unit flips; otherwise keep what the user is typing.
    var text by rememberSaveable(mmol, spec.label) { mutableStateOf(show(spec.get(profile))) }
    var error by remember(mmol, spec.label) { mutableStateOf(false) }
    val lo = if (factor != null) spec.range.start / factor else spec.range.start
    val hi = if (factor != null) spec.range.endInclusive / factor else spec.range.endInclusive
    OutlinedTextField(
        value = text,
        onValueChange = { v ->
            text = v.filter { it.isDigit() || it == '.' || it == ',' }.replace(',', '.')
            if (text.isEmpty()) {
                error = false
                onProfile { p -> spec.set(p, null).let { n -> if (!n.hasLabs) n.copy(labDate = null) else n } }
                return@OutlinedTextField
            }
            val parsed = text.toDoubleOrNull()?.let { if (factor != null) it * factor else it }
            error = parsed == null || parsed !in spec.range
            if (!error) onProfile { p -> spec.set(p, parsed).let { n -> if (n.labDate == null) n.copy(labDate = LocalDate.now()) else n } }
        },
        label = { Text(spec.label) },
        suffix = { Text(unit, style = MaterialTheme.typography.labelSmall) },
        singleLine = true,
        isError = error,
        supportingText = if (error) ({ Text(String.format(Locale.getDefault(), "%.${decimals}f–%.${decimals}f", lo, hi)) }) else null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
        modifier = modifier,
    )
}
