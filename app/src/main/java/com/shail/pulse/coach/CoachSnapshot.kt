package com.shail.pulse.coach

import com.shail.pulse.data.Goals
import com.shail.pulse.data.HealthAge
import com.shail.pulse.data.HealthAgeModel
import com.shail.pulse.data.History
import com.shail.pulse.data.Metabolic
import com.shail.pulse.data.Metric
import com.shail.pulse.data.Profile
import com.shail.pulse.data.Scores
import com.shail.pulse.data.WorkoutKind
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/**
 * The handful of numbers the coach reasons about, pulled out of [History] for one day. It is
 * rendered into a compact text block for the on-device model (which only takes ~4k tokens) and is
 * also what the rule-based fallback reads.
 */
data class CoachSnapshot(
    val date: LocalDate,
    val recovery: Int?,
    val recoveryWhy: List<String>,
    val sleepScore: Int?,
    val asleepMin: Long?,
    val deepMin: Long?,
    val remMin: Long?,
    val bedtime: String?,
    val wake: String?,
    val sleepGoalH: Double,
    val sleepDebtH: Double?,
    val strain: Double?,
    val strainTarget: ClosedFloatingPointRange<Double>,
    val hrv: Double?,
    val hrvBase: Double?,
    val rhr: Double?,
    val rhrBase: Double?,
    val steps: Double?,
    val stepGoal: Int,
    val activeKcal: Double?,
    val exerciseMin: Double?,
    val weekRecovery: Double?,
    val weekSleepH: Double?,
    val weekStrain: Double?,
    val weekWorkouts: Map<WorkoutKind, Int>,
    val hrvTrend: Double?,
    val rhrTrend: Double?,
    val healthAge: HealthAge? = null,
    val pace: Double? = null,
    /** One line per vital, body or metabolic reading, already phrased for the model. */
    val extras: List<String> = emptyList(),
) {
    /** Stable key so the daily brief is only regenerated when something meaningful changed. */
    val briefKey: String get() = "$date|$recovery|$sleepScore|${strain?.roundToInt()}"

    fun toPrompt(): String = buildString {
        val now = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a", Locale.US))
        appendLine("Today: ${date.format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.US))}, local time $now.")
        recovery?.let {
            appendLine("Recovery: $it% (${Scores.label(it)}). Drivers: ${recoveryWhy.joinToString("; ")}.")
        } ?: appendLine("Recovery: not enough data yet.")
        if (asleepMin != null) {
            append("Last night: ${hm(asleepMin)} asleep (goal ${sleepGoalH.fmt()}h), sleep score $sleepScore")
            if (deepMin != null && remMin != null) append(", deep ${hm(deepMin)}, REM ${hm(remMin)}")
            if (bedtime != null) append(", in bed $bedtime to $wake")
            appendLine(".")
        } else appendLine("Last night: no sleep recorded.")
        sleepDebtH?.let { appendLine("Sleep debt over the past 7 nights: ${it.fmt()}h.") }
        appendLine(
            "Strain so far today: ${strain?.fmt() ?: "0"} of 21. Suggested strain for today given recovery: " +
                "${strainTarget.start.roundToInt()}-${strainTarget.endInclusive.roundToInt()}."
        )
        if (hrv != null) appendLine("HRV: ${hrv.roundToInt()} ms (30-day usual ${hrvBase?.roundToInt() ?: "?"}).")
        if (rhr != null) appendLine("Resting heart rate: ${rhr.roundToInt()} bpm (30-day usual ${rhrBase?.roundToInt() ?: "?"}).")
        appendLine(
            "Activity today: ${steps?.roundToInt() ?: 0} steps (goal $stepGoal), " +
                "${activeKcal?.roundToInt() ?: 0} active kcal, ${exerciseMin?.roundToInt() ?: 0} exercise min."
        )
        append("Past 7 days: avg recovery ${weekRecovery?.roundToInt() ?: "?"}%, avg sleep ${weekSleepH?.fmt() ?: "?"}h, ")
        append("avg strain ${weekStrain?.fmt() ?: "?"}")
        if (weekWorkouts.isNotEmpty()) append(", workouts: " + weekWorkouts.entries.joinToString { "${it.key.label} x${it.value}" })
        appendLine(".")
        healthAge?.let { a ->
            append("Health Age: ${a.age.fmt()} vs actual age ${a.chronological.toInt()}")
            pace?.let { append(", pace of ageing ${it.fmt()}x") }
            appendLine(". Biggest drivers (years, + is older): " +
                a.factors.take(4).joinToString("; ") { "${it.name} ${if (it.years >= 0) "+" else ""}${it.years.fmt()} (${it.detail})" } + ".")
        }
        extras.forEach { appendLine(it) }
        if (hrvTrend != null || rhrTrend != null) {
            appendLine(
                "This week vs last week: HRV ${hrvTrend?.signed() ?: "n/a"} ms, resting HR ${rhrTrend?.signed() ?: "n/a"} bpm."
            )
        }
    }.trim()

    companion object {
        fun from(h: History, goals: Goals, date: LocalDate = h.last, profile: Profile = Profile()): CoachSnapshot {
            val zone = ZoneId.systemDefault()
            val night = h.nights[date]
            val rest = h.rest[date]
            val clock = DateTimeFormatter.ofPattern("h:mm a", Locale.US)
            fun avg(m: Metric, from: Long, to: Long) =
                (from..to).mapNotNull { h.value(m, date.minusDays(it)) }.takeIf { it.isNotEmpty() }?.average()
            fun latest(m: Metric) = h.value(m, date) ?: h.value(m, date.minusDays(1))
            val week = (0L..6L).map { date.minusDays(it) }
            val nights = week.mapNotNull { h.nights[it] }
            return CoachSnapshot(
                date = date,
                recovery = rest?.score,
                recoveryWhy = rest?.contributors.orEmpty().map { "${it.name} ${it.score}/100 (${it.detail})" },
                sleepScore = night?.score,
                asleepMin = night?.asleepMin,
                deepMin = night?.takeIf { it.hasStages }?.deepMin,
                remMin = night?.takeIf { it.hasStages }?.remMin,
                bedtime = night?.start?.atZone(zone)?.format(clock),
                wake = night?.end?.atZone(zone)?.format(clock),
                sleepGoalH = goals.sleepHours,
                sleepDebtH = nights.takeIf { it.size >= 3 }
                    ?.sumOf { (goals.sleepHours * 60 - it.asleepMin).coerceAtLeast(0.0) }?.div(60.0),
                strain = h.value(Metric.STRAIN, date),
                strainTarget = Scores.strainTarget(rest?.score),
                hrv = latest(Metric.HRV),
                hrvBase = avg(Metric.HRV, 1, 30),
                rhr = latest(Metric.RESTING_HR),
                rhrBase = avg(Metric.RESTING_HR, 1, 30),
                steps = h.value(Metric.STEPS, date),
                stepGoal = goals.steps,
                activeKcal = h.value(Metric.ACTIVE_KCAL, date),
                exerciseMin = h.value(Metric.EXERCISE, date),
                weekRecovery = avg(Metric.REST_SCORE, 0, 6),
                weekSleepH = nights.takeIf { it.isNotEmpty() }?.map { it.asleepMin / 60.0 }?.average(),
                weekStrain = avg(Metric.STRAIN, 1, 7),
                weekWorkouts = h.workouts
                    .filter { it.start.atZone(zone).toLocalDate().let { d -> !d.isAfter(date) && d.isAfter(date.minusDays(7)) } }
                    .groupingBy { it.type }.eachCount(),
                hrvTrend = diff(avg(Metric.HRV, 0, 6), avg(Metric.HRV, 7, 13)),
                rhrTrend = diff(avg(Metric.RESTING_HR, 0, 6), avg(Metric.RESTING_HR, 7, 13)),
                healthAge = h.healthAge[date],
                pace = HealthAgeModel.pace(h, date),
                extras = extras(h, date, profile),
            )
        }

        private fun extras(h: History, date: LocalDate, p: Profile): List<String> = buildList {
            fun recent(m: Metric, days: Long) = (0L until days).firstNotNullOfOrNull { h.value(m, date.minusDays(it)) }
            fun base(m: Metric) = (1L..30L).mapNotNull { h.value(m, date.minusDays(it)) }.takeIf { it.size >= 5 }?.average()
            recent(Metric.RESP_RATE, 2)?.let { add("Respiratory rate: ${it.fmt()} br/min (usual ${base(Metric.RESP_RATE)?.fmt() ?: "?"}).") }
            recent(Metric.SKIN_TEMP, 2)?.let { add("Skin temperature: ${if (it >= 0) "+" else ""}${it.fmt()} °C vs baseline.") }
            recent(Metric.SPO2, 2)?.let { add("Blood oxygen: ${it.roundToInt()}%.") }
            val sys = recent(Metric.BP_SYSTOLIC, 30)
            val dia = recent(Metric.BP_DIASTOLIC, 30)
            if (sys != null && dia != null) add("Latest blood pressure: ${sys.roundToInt()}/${dia.roundToInt()} mmHg.")
            recent(Metric.BODY_FAT, 30)?.let { add("Body fat: ${it.fmt()}%.") }
            h.glucose[date]?.let { g ->
                add("Glucose today: avg ${g.avg.roundToInt()} mg/dL" + (g.inRangePct?.let { ", ${it.roundToInt()}% in 70-180 range" } ?: "") + ".")
            }
            Metabolic.summary(h, p, date)?.let { m ->
                add("Metabolic labs: ${m.headline}. " + m.markers.joinToString("; ") { "${it.name} ${it.display}${if (it.unit.isNotEmpty()) " " + it.unit else ""} (${it.level.label})" } + ".")
            }
        }

        private fun diff(a: Double?, b: Double?) = if (a != null && b != null) a - b else null
    }
}

internal fun hm(min: Long) = Duration.ofMinutes(min).let { "${it.toHours()}h ${it.toMinutes() % 60}m" }
internal fun Double.fmt() = String.format(Locale.US, "%.1f", this)
private fun Double.signed() = (if (this >= 0) "+" else "") + String.format(Locale.US, "%.1f", this)
