package com.shail.pulse.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shail.pulse.data.AgeFactor
import com.shail.pulse.data.HealthAge
import com.shail.pulse.data.Profile
import com.shail.pulse.data.Sex
import com.shail.pulse.ui.screens.CircleIconButton
import com.shail.pulse.ui.screens.Pill
import com.shail.pulse.ui.theme.Numeric
import com.shail.pulse.ui.theme.Pulse
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Overview card: Health Age vs actual age, pace of ageing and the biggest drivers. */
@Composable
fun HealthAgeCard(age: HealthAge?, pace: Double?, onClick: () -> Unit) {
    GlassCard(accent = Pulse.Rest, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("HEALTH AGE", style = MaterialTheme.typography.labelMedium, color = Pulse.TextHi, modifier = Modifier.weight(1f))
            if (age != null) Text("30-DAY VIEW", style = MaterialTheme.typography.labelSmall, color = Pulse.TextLo)
        }
        if (age == null) {
            Spacer(Modifier.height(8.dp))
            Text(
                "See how old your body looks compared with your actual age, based on fitness, heart, sleep and activity.",
                style = MaterialTheme.typography.bodyMedium, color = Pulse.TextMid,
            )
            Spacer(Modifier.height(12.dp))
            Pill("Add your birth year and sex  ›", Pulse.Rest[0], onClick = onClick)
            return@GlassCard
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                BigValue(age.age.fmt1(), "yrs", size = 40)
                Spacer(Modifier.height(8.dp))
                AgeDeltaChip(age.delta)
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MiniStat("Actual", age.chronological.toInt().toString())
                if (pace != null) MiniStat("Pace", "%.1fx".format(pace), paceColor(pace))
            }
        }
        Spacer(Modifier.height(16.dp))
        HorizontalDivider(color = Pulse.Stroke)
        Spacer(Modifier.height(12.dp))
        FactorBars(age.factors.take(3))
    }
}

@Composable
fun AgeDeltaChip(delta: Double) {
    val younger = delta < 0
    val text = when {
        abs(delta) < 0.25 -> "ON PAR WITH YOUR AGE"
        younger -> "${abs(delta).fmt1()} YRS YOUNGER"
        else -> "${delta.fmt1()} YRS OLDER"
    }
    Pill(text, if (abs(delta) < 0.25) Pulse.TextMid else Pulse.score(if (younger) 90 else 40)[0])
}

fun paceColor(pace: Double) = when {
    pace < 0.9 -> Pulse.score(90)[0]
    pace <= 1.1 -> Pulse.TextHi
    else -> Pulse.score(40)[0]
}

/** Diverging bars: younger to the left (green), older to the right (red). */
@Composable
fun FactorBars(factors: List<AgeFactor>, scale: Double = 4.0) {
    val young = Pulse.score(90)[0]
    val old = Pulse.score(40)[0]
    val track = Pulse.ink(0.06f)
    val mid = Pulse.ink(0.25f)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        factors.forEach { f ->
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(f.name, style = MaterialTheme.typography.labelLarge, color = Pulse.TextHi, modifier = Modifier.weight(1f))
                    Text(
                        (if (f.years > 0.05) "+" else if (f.years < -0.05) "−" else "") + abs(f.years).fmt1() + " yrs",
                        color = if (f.years < -0.05) young else if (f.years > 0.05) old else Pulse.TextMid,
                        fontFamily = Numeric, fontSize = 16.sp,
                    )
                }
                Text(f.detail, style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp), color = Pulse.TextLo)
                Spacer(Modifier.height(6.dp))
                Canvas(Modifier.fillMaxWidth().height(6.dp)) {
                    val r = CornerRadius(size.height / 2)
                    drawRoundRect(track, size = size, cornerRadius = r)
                    val cx = size.width / 2
                    val w = (abs(f.years) / scale).coerceAtMost(1.0).toFloat() * cx
                    if (f.years < 0) drawRoundRect(young, Offset(cx - w, 0f), Size(w, size.height), r)
                    else drawRoundRect(old, Offset(cx, 0f), Size(w, size.height), r)
                    drawRect(mid, Offset(cx - 1f, -2f), Size(2f, size.height + 4f))
                }
            }
        }
    }
}

/** Birth year, sex, height and optional lab values. */
@Composable
fun ProfileEditor(p: Profile, healthConnectHeight: Double?, onChange: ((Profile) -> Profile) -> Unit) {
    val thisYear = LocalDate.now().year
    Column {
        StepperRow("Birth year", p.birthYear?.toString(), null,
            onMinus = { onChange { it.copy(birthYear = ((it.birthYear ?: 1991) - 1).coerceIn(thisYear - 100, thisYear - 18)) } },
            onPlus = { onChange { it.copy(birthYear = ((it.birthYear ?: 1989) + 1).coerceIn(thisYear - 100, thisYear - 18)) } },
        )
        HorizontalDivider(color = Pulse.Stroke)
        Row(Modifier.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Sex", style = MaterialTheme.typography.labelLarge, color = Pulse.TextHi, modifier = Modifier.width(96.dp))
            SegmentedControl<Sex?>(Sex.entries, p.sex, { it?.label.orEmpty() }) { s -> onChange { it.copy(sex = s) } }
        }
        HorizontalDivider(color = Pulse.Stroke)
        StepperRow(
            "Height", p.heightCm?.let { "$it cm" },
            hint = if (p.heightCm == null && healthConnectHeight != null) "${healthConnectHeight.roundToInt()} cm from Health Connect" else null,
            onMinus = { onChange { it.copy(heightCm = ((it.heightCm ?: healthConnectHeight?.roundToInt() ?: 171) - 1).coerceIn(120, 230)) } },
            onPlus = { onChange { it.copy(heightCm = ((it.heightCm ?: healthConnectHeight?.roundToInt() ?: 169) + 1).coerceIn(120, 230)) } },
        )
        HorizontalDivider(color = Pulse.Stroke)
        StepperRow("HbA1c", p.a1c?.let { "%.1f %%".format(it) }, "Optional, from a blood test",
            onMinus = { onChange { it.copy(a1c = (((it.a1c ?: 5.5) - 0.1) * 10).roundToInt() / 10.0) } },
            onPlus = { onChange { it.copy(a1c = (((it.a1c ?: 5.3) + 0.1) * 10).roundToInt() / 10.0) } },
            onClear = if (p.a1c != null) ({ onChange { it.copy(a1c = null) } }) else null,
        )
        HorizontalDivider(color = Pulse.Stroke)
        StepperRow("LDL", p.ldl?.let { "$it mg/dL" }, "Optional, from a blood test",
            onMinus = { onChange { it.copy(ldl = ((it.ldl ?: 105) - 5).coerceIn(20, 300)) } },
            onPlus = { onChange { it.copy(ldl = ((it.ldl ?: 95) + 5).coerceIn(20, 300)) } },
            onClear = if (p.ldl != null) ({ onChange { it.copy(ldl = null) } }) else null,
        )
    }
}

@Composable
private fun StepperRow(
    label: String,
    value: String?,
    hint: String?,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    onClear: (() -> Unit)? = null,
) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = Pulse.TextHi)
            if (hint != null) Text(hint, style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp), color = Pulse.TextLo)
        }
        if (onClear != null) {
            CircleIconButton(Icons.Rounded.Close, size = 28.dp, onClick = onClear)
            Spacer(Modifier.width(8.dp))
        }
        CircleIconButton(Icons.Rounded.Remove, size = 32.dp, onClick = onMinus)
        Text(
            value ?: "Not set",
            style = MaterialTheme.typography.titleMedium,
            color = if (value == null) Pulse.TextLo else Pulse.TextHi,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = 92.dp),
        )
        CircleIconButton(Icons.Rounded.Add, size = 32.dp, onClick = onPlus)
    }
}

private fun Double.fmt1() = String.format(Locale.getDefault(), "%.1f", this)
