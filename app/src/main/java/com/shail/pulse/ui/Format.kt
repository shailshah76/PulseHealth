package com.shail.pulse.ui

import com.shail.pulse.data.Metric
import java.text.NumberFormat
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

private val intFormat = NumberFormat.getIntegerInstance(Locale.getDefault())
private val timeFormat = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
private val shortDateFormat = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())

/** "Mar 4": the compact date used in rows and stats. */
fun LocalDate.shortDate(): String = format(shortDateFormat)

fun Number.grouped(): String = intFormat.format(this)

fun Duration.hoursMinutes(): String {
    val h = toHours()
    val m = toMinutes() % 60
    return if (h > 0) "${h}h ${m}m" else "${m}m"
}

fun Instant.clock(): String = atZone(ZoneId.systemDefault()).format(timeFormat)

fun Double.oneDecimal(): String = String.format(Locale.getDefault(), "%.1f", this)

fun Metric.format(v: Double): String = when {
    this == Metric.SLEEP -> Duration.ofMinutes((v * 60).roundToLong()).hoursMinutes()
    // Skin temperature is a change from baseline, so always show its sign.
    this == Metric.SKIN_TEMP -> (if (v > 0.05) "+" else if (v < -0.05) "−" else "") + abs(v).oneDecimal()
    decimals == 0 -> v.roundToLong().grouped()
    else -> v.oneDecimal()
}

/** Unit shown next to a formatted value (sleep is already formatted as hours and minutes). */
val Metric.displayUnit: String get() = if (this == Metric.SLEEP) "" else unit

fun Metric.formatDelta(delta: Double): String = when {
    this == Metric.SLEEP -> Duration.ofMinutes(abs(delta * 60).roundToLong()).hoursMinutes()
    decimals == 0 -> abs(delta).roundToLong().grouped() + if (unit.isNotEmpty() && unit != "steps") " $unit" else ""
    else -> abs(delta).oneDecimal() + " $unit"
}
