package com.shail.pulse.data

import java.io.Serializable
import java.time.Instant
import java.time.LocalDate

data class DayValue(val date: LocalDate, val value: Double)

enum class ChartStyle { BARS, LINE }

/**
 * Every metric Pulse can trend. [additive] metrics (steps, energy...) make sense as totals;
 * the rest are averaged. [higherIsBetter] drives the colour of period-over-period deltas.
 */
enum class Metric(
    val title: String,
    val unit: String,
    val style: ChartStyle,
    val additive: Boolean,
    val higherIsBetter: Boolean?,
    val decimals: Int,
) {
    REST_SCORE("Recovery", "%", ChartStyle.LINE, false, true, 0),
    STRAIN("Strain", "", ChartStyle.BARS, false, true, 1),
    HEALTH_AGE("Health Age", "yrs", ChartStyle.LINE, false, false, 1),
    SLEEP_SCORE("Sleep score", "", ChartStyle.BARS, false, true, 0),
    SLEEP("Sleep", "h", ChartStyle.BARS, false, true, 1),
    STEPS("Steps", "steps", ChartStyle.BARS, true, true, 0),
    ACTIVE_KCAL("Active energy", "kcal", ChartStyle.BARS, true, true, 0),
    EXERCISE("Exercise", "min", ChartStyle.BARS, true, true, 0),
    DISTANCE("Distance", "km", ChartStyle.BARS, true, true, 1),
    RESTING_HR("Resting heart rate", "bpm", ChartStyle.LINE, false, false, 0),
    HRV("Heart rate variability", "ms", ChartStyle.LINE, false, true, 0),
    AVG_HR("Average heart rate", "bpm", ChartStyle.LINE, false, null, 0),
    WEIGHT("Weight", "kg", ChartStyle.LINE, false, null, 1),
    VO2_MAX("VO2 max", "ml/kg/min", ChartStyle.LINE, false, true, 1),
}

enum class SleepStage { AWAKE, REM, LIGHT, DEEP }

data class SleepStageSpan(val stage: SleepStage, val start: Instant, val end: Instant) : Serializable

/** One night of sleep, keyed by the date the user woke up. */
data class SleepNight(
    val wakeDate: LocalDate,
    val start: Instant,
    val end: Instant,
    val stages: List<SleepStageSpan>,
    val hasStages: Boolean,
    val asleepMin: Long,
    val awakeMin: Long,
    val deepMin: Long,
    val remMin: Long,
    val lightMin: Long,
    val score: Int = 0,
) : Serializable

data class Contributor(val name: String, val score: Int, val detail: String) : Serializable

data class RestScore(val score: Int, val contributors: List<Contributor>) : Serializable

data class Workout(
    val title: String,
    val type: WorkoutKind,
    val start: Instant,
    val end: Instant,
) : Serializable

enum class WorkoutKind(val label: String) {
    RUN("Run"), WALK("Walk"), RIDE("Ride"), SWIM("Swim"), STRENGTH("Strength"),
    YOGA("Yoga"), HIKE("Hike"), HIIT("HIIT"), OTHER("Workout"),
}

/** Daily history for every metric, plus nights, workouts and derived scores. */
data class History(
    val first: LocalDate,
    val last: LocalDate,
    val series: Map<Metric, Map<LocalDate, Double>>,
    val nights: Map<LocalDate, SleepNight>,
    val workouts: List<Workout>,
    val rest: Map<LocalDate, RestScore> = emptyMap(),
    val spo2Latest: Double? = null,
    val isSample: Boolean = false,
    /** Time of the newest reading the tracker has synced into Health Connect. */
    val dataThrough: Instant? = null,
    /** Latest height recorded in Health Connect, used for BMI when the profile has none. */
    val heightCm: Double? = null,
    val healthAge: Map<LocalDate, HealthAge> = emptyMap(),
) : Serializable {
    fun value(m: Metric, d: LocalDate): Double? = series[m]?.get(d)
    fun has(m: Metric) = !series[m].isNullOrEmpty()
}

/** Intraday detail that is only loaded for the day being viewed. */
data class DayDetail(
    val date: LocalDate,
    val hourlyHr: List<Pair<Float, Float>>,
    val hrMin: Long?,
    val hrMax: Long?,
    val hrAvg: Long?,
)

data class Goals(
    val steps: Int = 10_000,
    val activeKcal: Int = 500,
    val exerciseMin: Int = 30,
    val sleepHours: Double = 8.0,
)
