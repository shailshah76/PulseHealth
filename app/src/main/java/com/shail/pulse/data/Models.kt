package com.shail.pulse.data

import java.io.Serializable
import java.time.Instant
import java.time.LocalDate

data class DayValue(val date: LocalDate, val value: Double)

enum class ChartStyle { BARS, LINE }

/** How metrics are grouped on the Trends tab. */
enum class MetricGroup(val label: String) {
    SCORES("Scores"), SLEEP("Sleep"), ACTIVITY("Activity"), HEART("Heart"),
    VITALS("Vitals"), BODY("Body"), METABOLIC("Metabolic"),
}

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
    val group: MetricGroup,
) {
    REST_SCORE("Recovery", "%", ChartStyle.LINE, false, true, 0, MetricGroup.SCORES),
    STRAIN("Strain", "", ChartStyle.BARS, false, true, 1, MetricGroup.SCORES),
    HEALTH_AGE("Health Age", "yrs", ChartStyle.LINE, false, false, 1, MetricGroup.SCORES),
    SLEEP_SCORE("Sleep score", "", ChartStyle.BARS, false, true, 0, MetricGroup.SLEEP),
    SLEEP("Sleep", "h", ChartStyle.BARS, false, true, 1, MetricGroup.SLEEP),
    STEPS("Steps", "steps", ChartStyle.BARS, true, true, 0, MetricGroup.ACTIVITY),
    ACTIVE_KCAL("Active energy", "kcal", ChartStyle.BARS, true, true, 0, MetricGroup.ACTIVITY),
    TOTAL_KCAL("Total energy", "kcal", ChartStyle.BARS, true, null, 0, MetricGroup.ACTIVITY),
    BMR("Resting energy", "kcal", ChartStyle.BARS, true, null, 0, MetricGroup.ACTIVITY),
    EXERCISE("Exercise", "min", ChartStyle.BARS, true, true, 0, MetricGroup.ACTIVITY),
    DISTANCE("Distance", "km", ChartStyle.BARS, true, true, 1, MetricGroup.ACTIVITY),
    RESTING_HR("Resting heart rate", "bpm", ChartStyle.LINE, false, false, 0, MetricGroup.HEART),
    HRV("Heart rate variability", "ms", ChartStyle.LINE, false, true, 0, MetricGroup.HEART),
    AVG_HR("Average heart rate", "bpm", ChartStyle.LINE, false, null, 0, MetricGroup.HEART),
    VO2_MAX("VO2 max", "ml/kg/min", ChartStyle.LINE, false, true, 1, MetricGroup.HEART),
    BP_SYSTOLIC("Systolic blood pressure", "mmHg", ChartStyle.LINE, false, false, 0, MetricGroup.HEART),
    BP_DIASTOLIC("Diastolic blood pressure", "mmHg", ChartStyle.LINE, false, false, 0, MetricGroup.HEART),
    SPO2("Blood oxygen", "%", ChartStyle.LINE, false, true, 0, MetricGroup.VITALS),
    RESP_RATE("Respiratory rate", "br/min", ChartStyle.LINE, false, null, 1, MetricGroup.VITALS),
    /** Change from the device's own baseline, in °C. */
    SKIN_TEMP("Skin temperature", "°C", ChartStyle.LINE, false, null, 1, MetricGroup.VITALS),
    WEIGHT("Weight", "kg", ChartStyle.LINE, false, null, 1, MetricGroup.BODY),
    BODY_FAT("Body fat", "%", ChartStyle.LINE, false, false, 1, MetricGroup.BODY),
    LEAN_MASS("Lean mass", "kg", ChartStyle.LINE, false, true, 1, MetricGroup.BODY),
    GLUCOSE("Glucose", "mg/dL", ChartStyle.LINE, false, null, 0, MetricGroup.METABOLIC),
    FASTING_GLUCOSE("Fasting glucose", "mg/dL", ChartStyle.LINE, false, false, 0, MetricGroup.METABOLIC),
    /** Share of continuous glucose readings between 70 and 180 mg/dL (only on days with CGM data). */
    GLUCOSE_TIR("Glucose in range", "%", ChartStyle.BARS, false, true, 0, MetricGroup.METABOLIC),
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
    /** Daytime naps that ended this day, not part of the night above. */
    val napMin: Long = 0,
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

/** Glucose readings summarised for one day. [inRangePct] is only set with enough readings (a CGM). */
data class GlucoseDay(
    val avg: Double,
    val min: Double,
    val max: Double,
    /** Coefficient of variation, sd / mean x 100. Under 36% is considered stable. */
    val cvPct: Double?,
    val inRangePct: Double?,
    val readings: Int,
    /** Share of CGM readings under 70 and over 180 mg/dL. */
    val lowPct: Double? = null,
    val highPct: Double? = null,
) : Serializable

/** Daily history for every metric, plus nights, workouts and derived scores. */
data class History(
    val first: LocalDate,
    val last: LocalDate,
    val series: Map<Metric, Map<LocalDate, Double>>,
    val nights: Map<LocalDate, SleepNight>,
    val workouts: List<Workout>,
    val rest: Map<LocalDate, RestScore> = emptyMap(),
    val isSample: Boolean = false,
    /** Time of the newest reading the tracker has synced into Health Connect. */
    val dataThrough: Instant? = null,
    /** Latest height recorded in Health Connect, used for BMI when the profile has none. */
    val heightCm: Double? = null,
    val healthAge: Map<LocalDate, HealthAge> = emptyMap(),
    val glucose: Map<LocalDate, GlucoseDay> = emptyMap(),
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
