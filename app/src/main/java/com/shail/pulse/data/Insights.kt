package com.shail.pulse.data

import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Your normal range for a metric: the 30 days before a day, mean ± 1 standard deviation. */
data class Band(val lo: Double, val mean: Double, val hi: Double)

enum class Standing { IN, ABOVE, BELOW, NONE }

/** Where a value sits against [band], and whether that's good, bad or neutral for the metric. */
data class Status(val standing: Standing, val good: Boolean?, val pct: Int?) {
    val label: String
        get() = when (standing) {
            Standing.IN -> "In your normal"
            Standing.ABOVE -> "Above your normal"
            Standing.BELOW -> "Below your normal"
            Standing.NONE -> "No baseline yet"
        }
}

data class Mover(val metric: Metric, val delta: Double, val z: Double)

data class VitalReading(val metric: Metric, val value: Double, val band: Band?, val status: Status) {
    /**
     * Clearly unusual in the direction that matters, not just outside the ±1 SD band (which a third of
     * normal nights are): 1.5 SD the wrong way, or a fixed limit like SpO₂ under 94% or skin +0.5 °C.
     */
    val unusual: Boolean
        get() {
            val b = band ?: return false
            val sd = (b.hi - b.mean).takeIf { it > 0 } ?: return false
            val z = (value - b.mean) / sd
            return when (metric) {
                Metric.SPO2 -> value < 94 || z <= -1.5
                Metric.SKIN_TEMP -> value >= 0.5 || z >= 1.5
                Metric.RESP_RATE, Metric.RESTING_HR -> z >= 1.5
                Metric.HRV -> z <= -1.5
                else -> kotlin.math.abs(z) >= 1.5
            }
        }
}

data class VitalsCheck(val readings: List<VitalReading>) {
    val outOfRange get() = readings.filter { it.unusual }
    val normal get() = readings.size - outOfRange.size
    /** Two or more vitals clearly off together is an early sign of illness or poor recovery. */
    val flagged get() = outOfRange.size >= 2
}

/**
 * Turns raw numbers into context: your normal range, a status word, a plain-language takeaway, the
 * biggest movers between periods and the overnight vitals check. Everything here is computed from
 * the history already loaded, so it costs no Health Connect reads.
 */
object Insights {

    /** Metrics read once in a while (scales, cuffs, labs), so an older last reading still counts. */
    private val SPARSE = setOf(MetricGroup.BODY, MetricGroup.METABOLIC)
    private val SPARSE_METRICS = setOf(Metric.BP_SYSTOLIC, Metric.BP_DIASTOLIC, Metric.VO2_MAX)

    val VITALS = listOf(Metric.SPO2, Metric.RESP_RATE, Metric.SKIN_TEMP, Metric.RESTING_HR, Metric.HRV)

    fun maxAge(m: Metric): Long = if (m.group in SPARSE || m in SPARSE_METRICS) 30 else 1

    /** The value shown for [m] on [date]: that day's total, or the latest reading recent enough to matter. */
    fun latest(h: History, m: Metric, date: LocalDate): DayValue? =
        if (m.additive) h.value(m, date)?.let { DayValue(date, it) }
        else Periods.latest(h, m, date)?.takeIf { !it.date.isBefore(date.minusDays(maxAge(m))) }

    /** Your normal range on [date], from the 30 days before it. Needs at least 7 readings. */
    fun band(h: History, m: Metric, date: LocalDate): Band? {
        val data = h.series[m] ?: return null
        val vals = (1L..30L).mapNotNull { data[date.minusDays(it)] }
        if (vals.size < 7) return null
        val mean = vals.average()
        // A floor keeps very steady metrics from flagging tiny wiggles as unusual.
        val sd = sqrt(vals.sumOf { (it - mean) * (it - mean) } / vals.size)
            .coerceAtLeast(floor(m, mean))
        return Band(mean - sd, mean, mean + sd)
    }

    private fun floor(m: Metric, mean: Double) = when (m) {
        Metric.SKIN_TEMP -> 0.15
        Metric.SPO2 -> 0.6
        Metric.RESP_RATE -> 0.3
        else -> abs(mean) * 0.03
    }

    fun status(m: Metric, value: Double, band: Band?): Status {
        if (band == null) return Status(Standing.NONE, null, null)
        val pct = if (band.mean != 0.0 && m != Metric.SKIN_TEMP) ((value - band.mean) / abs(band.mean) * 100).roundToInt() else null
        return when {
            value > band.hi -> Status(Standing.ABOVE, m.higherIsBetter, pct)
            value < band.lo -> Status(Standing.BELOW, m.higherIsBetter?.not(), pct)
            else -> Status(Standing.IN, null, pct)
        }
    }

    /** Latest value, band and status in one go, for tiles and rows. */
    fun reading(h: History, m: Metric, date: LocalDate): VitalReading? {
        val v = latest(h, m, date) ?: return null
        val b = band(h, m, v.date)
        // A day still in progress can't be compared with whole days.
        val s = if (m.additive && v.date == LocalDate.now()) Status(Standing.NONE, null, null) else status(m, v.value, b)
        return VitalReading(m, v.value, b, s)
    }

    fun vitals(h: History, date: LocalDate): VitalsCheck =
        VitalsCheck(VITALS.mapNotNull { m -> if (h.has(m)) reading(h, m, date) else null })

    /** The metrics that changed most against the period before, relative to how much each usually varies. */
    fun movers(h: History, metrics: List<Metric>, r: Range, count: Int = 3): List<Mover> {
        if (r == Range.ALL) return emptyList()
        return metrics.mapNotNull { m ->
            val s = Periods.stats(h, m, r)
            val d = s.delta ?: return@mapNotNull null
            val recent = (0L until 180L).mapNotNull { h.value(m, h.last.minusDays(it)) }
            if (recent.size < 10) return@mapNotNull null
            val mean = recent.average()
            val sd = sqrt(recent.sumOf { (it - mean) * (it - mean) } / recent.size)
            if (sd <= 0) return@mapNotNull null
            Mover(m, d, d / sd)
        }.filter { abs(it.z) >= 0.25 }.sortedByDescending { abs(it.z) }.take(count)
    }

    /** How far through a typical waking day (7 AM to 11 PM) we are, for "usual by now" markers. */
    fun dayFraction(now: LocalTime = LocalTime.now()): Double =
        ((now.toSecondOfDay() - 7 * 3600) / (16.0 * 3600)).coerceIn(0.0, 1.0)

    /** Your usual total for [m] by this time of day, from the 30-day average of whole days. */
    fun usualByNow(h: History, m: Metric, date: LocalDate): Double? {
        val avg = (1L..30L).mapNotNull { h.value(m, date.minusDays(it)) }.takeIf { it.size >= 5 }?.average() ?: return null
        return avg * dayFraction()
    }

    /** Coefficient of variation, as a percentage: how much a metric swings day to day. */
    fun cv(values: List<Double>): Double? {
        if (values.size < 3) return null
        val mean = values.average()
        if (mean == 0.0) return null
        val sd = sqrt(values.sumOf { (it - mean) * (it - mean) } / values.size)
        return sd / abs(mean) * 100
    }

    /** Weight change over [days], split into fat and lean when body fat is logged. */
    data class WeightSplit(val total: Double, val fat: Double?, val lean: Double?, val bodyFat: Double?)

    fun weightSplit(h: History, date: LocalDate, days: Long = 30): WeightSplit? {
        val now = Periods.latest(h, Metric.WEIGHT, date) ?: return null
        val then = (days - 7..days + 7).firstNotNullOfOrNull { h.value(Metric.WEIGHT, date.minusDays(it)) } ?: return null
        val bfNow = Periods.latest(h, Metric.BODY_FAT, date)?.value
        val bfThen = (days - 7..days + 7).firstNotNullOfOrNull { h.value(Metric.BODY_FAT, date.minusDays(it)) }
        val total = now.value - then
        if (bfNow == null || bfThen == null) return WeightSplit(total, null, null, bfNow)
        val fat = now.value * bfNow / 100 - then * bfThen / 100
        return WeightSplit(total, fat, total - fat, bfNow)
    }

    /**
     * One plain-language sentence on what a metric means right now. Written from the status and the
     * trend, with a metric-specific reason when the value is out of its normal range.
     */
    fun takeaway(h: History, m: Metric, date: LocalDate): String? {
        val r = reading(h, m, date) ?: return null
        val b = r.band
        val unit = if (m.unit.isBlank() || m == Metric.SLEEP) "" else " ${m.unit}"
        fun f(v: Double) = if (m == Metric.SLEEP) hours(v) else fmt(v, m.decimals)
        val week = (0L..6L).mapNotNull { h.value(m, date.minusDays(it)) }.takeIf { it.size >= 3 }?.average()
        val month = (7L..36L).mapNotNull { h.value(m, date.minusDays(it)) }.takeIf { it.size >= 7 }?.average()
        val trend = if (week != null && month != null && month != 0.0) {
            val pct = ((week - month) / abs(month) * 100).roundToInt()
            when {
                m == Metric.SKIN_TEMP || abs(pct) < 3 -> " Your 7-day average is holding steady."
                else -> " Your 7-day average is ${if (pct > 0) "up" else "down"} ${abs(pct)}% on the weeks before."
            }
        } else ""
        if (b == null) return "Pulse needs about a week of readings to learn your normal range." + trend
        val range = "${f(b.lo)}–${f(b.hi)}$unit"
        return when (r.status.standing) {
            Standing.IN -> "In your normal range of $range." + trend
            Standing.ABOVE, Standing.BELOW -> {
                val dir = if (r.status.standing == Standing.ABOVE) "above" else "below"
                val head = when (r.status.good) {
                    true -> "A good sign: ${dir} your normal range of $range."
                    false -> "Worth watching: $dir your normal range of $range."
                    null -> "Outside your normal range of $range."
                }
                head + (reason(m, r.status.standing)?.let { " $it" } ?: "") + trend
            }
            Standing.NONE -> trend.trim().ifEmpty { null }
        }
    }

    private fun reason(m: Metric, s: Standing): String? = when {
        m == Metric.HRV && s == Standing.BELOW -> "Low HRV often follows a hard day, short sleep, alcohol or the start of illness."
        m == Metric.HRV && s == Standing.ABOVE -> "Your body is well recovered."
        m == Metric.RESTING_HR && s == Standing.ABOVE -> "A raised resting heart rate can mean stress, a late meal, alcohol or illness."
        m == Metric.RESP_RATE && s == Standing.ABOVE -> "Breathing rate is very stable, so a rise is often an early sign of illness."
        m == Metric.SKIN_TEMP && s == Standing.ABOVE -> "A warmer night can come from illness, alcohol, a hot room or the menstrual cycle."
        m == Metric.SPO2 && s == Standing.BELOW -> "Lower overnight oxygen can come with congestion, altitude or disturbed breathing."
        m == Metric.SLEEP && s == Standing.BELOW -> "Short nights add up; an earlier bedtime tonight helps."
        m == Metric.STEPS && s == Standing.BELOW -> "A walk later today closes the gap."
        else -> null
    }

    fun fmt(v: Double, decimals: Int): String =
        if (decimals == 0) String.format(Locale.getDefault(), "%,d", v.roundToInt())
        else String.format(Locale.getDefault(), "%.${decimals}f", v)

    private fun hours(h: Double): String {
        val min = (h * 60).roundToInt()
        return "${min / 60}h ${min % 60}m"
    }
}
