package com.shail.pulse.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shail.pulse.data.AgeFactor
import com.shail.pulse.data.HealthAge
import com.shail.pulse.data.LabUnits
import com.shail.pulse.data.Profile
import com.shail.pulse.data.Sex
import com.shail.pulse.ui.screens.CircleIconButton
import com.shail.pulse.ui.screens.Pill
import com.shail.pulse.ui.theme.Numeric
import com.shail.pulse.ui.theme.Pulse
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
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

/** Birth year, sex and height. Lab results live in [LabEditor]. */
@Composable
fun ProfileEditor(p: Profile, healthConnectHeight: Double?, onChange: ((Profile) -> Profile) -> Unit) {
    val thisYear = LocalDate.now().year
    val years = (thisYear - 100)..(thisYear - 18)
    Column {
        StepperRow("Birth year", p.birthYear?.toString(), null,
            onMinus = { onChange { it.copy(birthYear = ((it.birthYear ?: 1991) - 1).coerceIn(years)) } },
            onPlus = { onChange { it.copy(birthYear = ((it.birthYear ?: 1989) + 1).coerceIn(years)) } },
            entry = NumberEntry(p.birthYear?.toString(), decimal = false, valid = "${years.first}-${years.last}") { v ->
                v.toIntOrNull()?.takeIf { it in years }?.also { y -> onChange { it.copy(birthYear = y) } } != null
            },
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
            onMinus = { onChange { it.copy(heightCm = ((it.heightCm ?: healthConnectHeight?.roundToInt() ?: 171) - 1).coerceIn(HEIGHT)) } },
            onPlus = { onChange { it.copy(heightCm = ((it.heightCm ?: healthConnectHeight?.roundToInt() ?: 169) + 1).coerceIn(HEIGHT)) } },
            entry = NumberEntry(p.heightCm?.toString(), decimal = false, unit = "cm", valid = "120-230 cm") { v ->
                v.toIntOrNull()?.takeIf { it in HEIGHT }?.also { h -> onChange { it.copy(heightCm = h) } } != null
            },
        )
    }
}

private val HEIGHT = 120..230

/**
 * Blood test results: the test date, then the fasting markers behind the insulin resistance scores,
 * then HbA1c and LDL. Values are stored in mg/dL; [mmol] shows and accepts mmol/L instead.
 * Tap a value to type it, or use - and +.
 */
@Composable
fun LabEditor(p: Profile, onChange: ((Profile) -> Profile) -> Unit, mmol: Boolean = false) {
    // Entering a first lab value dates the test today unless the user picks another day.
    fun set(t: (Profile) -> Profile) = onChange { t(it).let { n -> if (n.labDate == null && n.hasLabs) n.copy(labDate = LocalDate.now()) else n } }
    // Clearing the last value also clears the test date, so an empty lab card starts fresh.
    fun clear(t: (Profile) -> Profile) = onChange { t(it).let { n -> if (!n.hasLabs) n.copy(labDate = null) else n } }
    Column {
        LabDateRow(p.labDate) { d -> onChange { it.copy(labDate = d) } }
        HorizontalDivider(color = Pulse.Stroke)
        MgRow("Fasting glucose", "For HOMA-IR and TyG", p.fastingGlucose, mmol, LabUnits.GLUCOSE, 40..400, 1, 90) { v ->
            if (v == null) clear { it.copy(fastingGlucose = null) } else set { it.copy(fastingGlucose = v) }
        }
        HorizontalDivider(color = Pulse.Stroke)
        StepperRow("Fasting insulin", p.fastingInsulin?.let { "${it.fmt1()} µIU/mL" }, "For HOMA-IR",
            onMinus = { set { it.copy(fastingInsulin = ((it.fastingInsulin ?: 6.5) - 0.5).coerceIn(INSULIN)) } },
            onPlus = { set { it.copy(fastingInsulin = ((it.fastingInsulin ?: 5.5) + 0.5).coerceIn(INSULIN)) } },
            onClear = p.fastingInsulin?.let { { clear { it.copy(fastingInsulin = null) } } },
            entry = NumberEntry(p.fastingInsulin?.fmt1(), decimal = true, unit = "µIU/mL", valid = "0.5-100 µIU/mL") { v ->
                v.toDoubleOrNull()?.takeIf { it in INSULIN }?.also { i -> set { it.copy(fastingInsulin = i) } } != null
            },
        )
        HorizontalDivider(color = Pulse.Stroke)
        MgRow("Triglycerides", "For TyG and TG/HDL", p.triglycerides, mmol, LabUnits.TRIGLYCERIDES, 20..1000, 5, 100) { v ->
            if (v == null) clear { it.copy(triglycerides = null) } else set { it.copy(triglycerides = v) }
        }
        HorizontalDivider(color = Pulse.Stroke)
        MgRow("HDL", "\"Good\" cholesterol", p.hdl, mmol, LabUnits.CHOLESTEROL, 10..150, 1, 50) { v ->
            if (v == null) clear { it.copy(hdl = null) } else set { it.copy(hdl = v) }
        }
        HorizontalDivider(color = Pulse.Stroke)
        StepperRow("HbA1c", p.a1c?.let { "${it.fmt1()} %" }, "Also used for Health Age",
            onMinus = { set { it.copy(a1c = ((((it.a1c ?: 5.5) - 0.1) * 10).roundToInt() / 10.0).coerceIn(A1C)) } },
            onPlus = { set { it.copy(a1c = ((((it.a1c ?: 5.3) + 0.1) * 10).roundToInt() / 10.0).coerceIn(A1C)) } },
            onClear = p.a1c?.let { { clear { it.copy(a1c = null) } } },
            entry = NumberEntry(p.a1c?.fmt1(), decimal = true, unit = "%", valid = "3.5-15 %") { v ->
                v.toDoubleOrNull()?.takeIf { it in A1C }?.also { a -> set { it.copy(a1c = (a * 10).roundToInt() / 10.0) } } != null
            },
        )
        HorizontalDivider(color = Pulse.Stroke)
        MgRow("LDL", "Also used for Health Age", p.ldl, mmol, LabUnits.CHOLESTEROL, 20..300, 5, 100) { v ->
            if (v == null) clear { it.copy(ldl = null) } else set { it.copy(ldl = v) }
        }
    }
}

/** HbA1c values a blood test can realistically return. */
private val A1C = 3.5..15.0
private val INSULIN = 0.5..100.0

/**
 * A lab value stored as whole mg/dL. In mmol/L mode it shows one decimal and steps by 0.1 mmol/L.
 * [onSet] gets null when the value is cleared.
 */
@Composable
private fun MgRow(
    label: String, hint: String, value: Int?, mmol: Boolean, perMmol: Double,
    range: IntRange, step: Int, default: Int, onSet: (Int?) -> Unit,
) {
    val unit = if (mmol) "mmol/L" else "mg/dL"
    fun show(mg: Int) = if (mmol) (mg / perMmol).fmt1() else mg.toString()
    fun nudge(dir: Int) {
        val base = value ?: default
        val next = if (mmol) {
            val m = ((base / perMmol) * 10).roundToInt() / 10.0 + dir * 0.1
            (m * perMmol).roundToInt().let { if (it == base) base + dir else it }
        } else base + dir * step
        onSet(next.coerceIn(range))
    }
    StepperRow(label, value?.let { "${show(it)} $unit" }, hint,
        onMinus = { nudge(-1) },
        onPlus = { nudge(1) },
        onClear = value?.let { { onSet(null) } },
        entry = NumberEntry(value?.let(::show), decimal = mmol, unit = unit, valid = "${show(range.first)}-${show(range.last)} $unit") { v ->
            val mg = v.toDoubleOrNull()?.let { if (mmol) (it * perMmol).roundToInt() else it.roundToInt() }
            mg?.takeIf { it in range }?.also { onSet(it) } != null
        },
    )
}

/**
 * Lets a stepper value be typed. [current] pre-fills the field, [valid] describes the accepted range,
 * and [onSet] returns false to reject the text and keep the dialog open.
 */
class NumberEntry(
    val current: String?,
    val decimal: Boolean,
    val unit: String = "",
    val valid: String = "",
    val onSet: (String) -> Boolean,
)

@Composable
private fun StepperRow(
    label: String,
    value: String?,
    hint: String?,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    onClear: (() -> Unit)? = null,
    entry: NumberEntry? = null,
) {
    var typing by rememberSaveable { mutableStateOf(false) }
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
        // A faint well around the value says "tap to type"; screen readers get an explicit label.
        Text(
            value ?: "Not set",
            style = MaterialTheme.typography.titleMedium,
            color = if (value == null) Pulse.TextLo else Pulse.TextHi,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(horizontal = 4.dp)
                .widthIn(min = 88.dp)
                .clip(RoundedCornerShape(10.dp))
                .then(
                    if (entry != null) Modifier
                        .background(Pulse.ink(0.05f))
                        .clickable(role = Role.Button, onClickLabel = "Type $label") { typing = true }
                    else Modifier
                )
                .padding(horizontal = 6.dp, vertical = 8.dp),
        )
        CircleIconButton(Icons.Rounded.Add, size = 32.dp, onClick = onPlus)
    }
    if (typing && entry != null) NumberDialog(label, entry) { typing = false }
}

@Composable
private fun NumberDialog(label: String, entry: NumberEntry, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(entry.current.orEmpty()) }
    var error by remember { mutableStateOf(false) }
    // Focus the field as the dialog opens, so the number keyboard is up straight away.
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    fun save() {
        if (entry.onSet(text.replace(',', '.'))) onDismiss() else error = true
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(label) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { v ->
                    error = false
                    text = v.filter { it.isDigit() || (entry.decimal && (it == '.' || it == ',')) }
                },
                singleLine = true,
                isError = error,
                modifier = Modifier.focusRequester(focus),
                suffix = if (entry.unit.isNotEmpty()) ({ Text(entry.unit) }) else null,
                supportingText = if (entry.valid.isNotEmpty()) ({
                    Text(if (error) "Enter a value between ${entry.valid}" else "Accepted: ${entry.valid}")
                }) else null,
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (entry.decimal) KeyboardType.Decimal else KeyboardType.Number,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { save() }),
            )
        },
        confirmButton = { TextButton(onClick = ::save) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** "Test date" row that opens a date picker. */
@Composable
private fun LabDateRow(date: LocalDate?, onPick: (LocalDate) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = "Change test date") { open = true }
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Test date", style = MaterialTheme.typography.labelLarge, color = Pulse.TextHi)
            Text(
                "Results count from this day on",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp), color = Pulse.TextLo,
            )
        }
        Text(
            date?.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)) ?: "Not set",
            style = MaterialTheme.typography.titleMedium, color = if (date == null) Pulse.TextLo else Pulse.TextHi,
        )
    }
    if (open) {
        PastDatePickerDialog(
            initial = date ?: LocalDate.now(),
            confirmLabel = "Save",
            onDismiss = { open = false },
            onPick = { open = false; onPick(it) },
        )
    }
}

private fun Double.fmt1() = String.format(Locale.getDefault(), "%.1f", this)
