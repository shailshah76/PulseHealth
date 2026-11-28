package com.shail.pulse.data

import java.time.LocalDate
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Sleep score, Recovery and Strain.
 *
 * Sleep score (0-100) for a night:
 *   Duration 55%  : time asleep vs your sleep goal
 *   Depth 25%     : share of deep + REM sleep (40%+ scores full marks)
 *   Efficiency 20%: time asleep vs time in bed
 *
 * Recovery (0-100) for a morning, comparing you with your own 30-day baseline:
 *   Last night's sleep 30% : that night's sleep score
 *   HRV 20%                : higher than your baseline is better
 *   Resting heart rate 20% : lower than your baseline is better
 *   Sleep balance 15%      : sleep debt over the past 7 nights
 *   Activity balance 15%   : yesterday's active energy vs your 4-week norm
 * Missing contributors are left out and the remaining weights are rescaled.
 *
 * Strain (0-21) for a day is cardiovascular load on a logarithmic-feeling scale, like WHOOP's:
 *   load = active kcal + 4 x exercise minutes, strain = 21 x (1 - e^(-load / 730))
 * so a goal-sized day (500 kcal, 30 min) lands around 12 and every extra point gets harder to earn.
 */
object Scores {

    /** How much each contributor counts toward Recovery, before re-weighting for missing ones. */
    val RECOVERY_WEIGHTS = mapOf(
        "Last night's sleep" to 30.0, "HRV" to 20.0, "Resting heart rate" to 20.0,
        "Sleep balance" to 15.0, "Activity balance" to 15.0,
    )

    /**
     * Minutes of brisk walking that add [strainNeeded] on top of today's load. Inverts the strain curve;
     * brisk walking adds about 5 active kcal plus one exercise minute (4 load points) per minute.
     */
    fun minutesFor(strainNow: Double, strainNeeded: Double, kcal: Double, exercise: Double): Int? {
        if (strainNeeded <= 0) return null
        val target = (strainNow + strainNeeded).coerceAtMost(20.9)
        val load = -730.0 * kotlin.math.ln(1 - target / 21.0)
        val extra = load - (kcal + 4 * exercise)
        return (extra / 9.0).takeIf { it > 0 }?.roundToInt()
    }

    fun apply(h: History, goals: Goals, profile: Profile = Profile()): History {
        val nights = h.nights.mapValues { (_, n) -> n.copy(score = sleepScore(n, goals)) }
        val sleepScores = nights.mapValues { it.value.score.toDouble() }

        val rest = mutableMapOf<LocalDate, RestScore>()
        var d = h.first
        while (!d.isAfter(h.last)) {
            restScore(d, h, nights, goals)?.let { rest[d] = it }
            d = d.plusDays(1)
        }

        val series = h.series.toMutableMap()
        if (sleepScores.isNotEmpty()) series[Metric.SLEEP_SCORE] = sleepScores
        if (rest.isNotEmpty()) series[Metric.REST_SCORE] = rest.mapValues { it.value.score.toDouble() }
        val kcal = h.series[Metric.ACTIVE_KCAL].orEmpty()
        val exercise = h.series[Metric.EXERCISE].orEmpty()
        val strain = (kcal.keys + exercise.keys).associateWith { strain(kcal[it] ?: 0.0, exercise[it] ?: 0.0) }
        if (strain.isNotEmpty()) series[Metric.STRAIN] = strain
        // Health Age reads the scored nights and finished series, so it goes last.
        val scored = h.copy(series = series, nights = nights, rest = rest)
        val ages = mutableMapOf<LocalDate, HealthAge>()
        if (profile.complete) {
            var day = h.first.plusDays(29)
            while (!day.isAfter(h.last)) {
                HealthAgeModel.compute(scored, profile, day)?.let { ages[day] = it }
                day = day.plusDays(1)
            }
        }
        if (ages.isNotEmpty()) series[Metric.HEALTH_AGE] = ages.mapValues { it.value.age }
        return scored.copy(series = series, healthAge = ages)
    }

    fun sleepScore(n: SleepNight, goals: Goals): Int {
        val goalMin = goals.sleepHours * 60
        val ratio = n.asleepMin / goalMin
        val duration = if (ratio >= 1) (100 - (ratio - 1.3).coerceAtLeast(0.0) * 100) else 100 - (1 - ratio) * 150
        val inBed = (n.asleepMin + n.awakeMin).coerceAtLeast(1)
        val efficiency = ((n.asleepMin.toDouble() / inBed - 0.75) / 0.20) * 100
        val parts = mutableListOf(duration.clamp() to 55.0, efficiency.clamp() to 20.0)
        if (n.hasStages && n.asleepMin > 0) {
            val share = (n.deepMin + n.remMin).toDouble() / n.asleepMin
            parts += (share / 0.40 * 100).clamp() to 25.0
        }
        return weighted(parts)
    }

    private fun restScore(d: LocalDate, h: History, nights: Map<LocalDate, SleepNight>, goals: Goals): RestScore? {
        val c = mutableListOf<Pair<Contributor, Double>>()

        nights[d]?.let { n ->
            c += Contributor("Last night's sleep", n.score, "${hm(n.asleepMin)} asleep") to 30.0
        }

        baselineScore(h.series[Metric.HRV], d, higherIsBetter = true, minSd = 3.0, gain = 20.0)?.let { (score, x, base) ->
            c += Contributor("HRV", score, "${x.roundToInt()} ms · usual ${base.roundToInt()}") to 20.0
        }
        baselineScore(h.series[Metric.RESTING_HR], d, higherIsBetter = false, minSd = 1.5, gain = 15.0)?.let { (score, x, base) ->
            c += Contributor("Resting heart rate", score, "${x.roundToInt()} bpm · usual ${base.roundToInt()}") to 20.0
        }

        val recent = (0L..6L).mapNotNull { nights[d.minusDays(it)] }
        if (recent.size >= 3) {
            val debtH = recent.sumOf { (goals.sleepHours * 60 - it.asleepMin).coerceAtLeast(0.0) } / 60.0 / recent.size * 7
            val score = (100 - debtH * 9).clamp().roundToInt()
            c += Contributor("Sleep balance", score, if (debtH < 0.5) "No sleep debt" else "${"%.1f".format(debtH)}h debt this week") to 15.0
        }

        val kcal = h.series[Metric.ACTIVE_KCAL]
        val yesterday = kcal?.get(d.minusDays(1))
        val norm = kcal?.let { m -> (2L..29L).mapNotNull { m[d.minusDays(it)] }.filter { it > 0 } }
        if (yesterday != null && norm != null && norm.size >= 7) {
            val avg = norm.average()
            val r = yesterday / avg.coerceAtLeast(1.0)
            val score = if (r <= 1.3) 100.0 else (100 - (r - 1.3) * 80).coerceIn(30.0, 100.0)
            val detail = when {
                r > 1.6 -> "Big day yesterday"
                r < 0.5 -> "Light day yesterday"
                else -> "Balanced load"
            }
            c += Contributor("Activity balance", score.roundToInt(), detail) to 15.0
        }

        if (c.size < 2 || c.none { it.first.name == "Last night's sleep" || it.first.name == "Resting heart rate" }) return null
        return RestScore(weighted(c.map { it.first.score.toDouble() to it.second }), c.map { it.first })
    }

    private fun baselineScore(
        series: Map<LocalDate, Double>?,
        d: LocalDate,
        higherIsBetter: Boolean,
        minSd: Double,
        gain: Double,
    ): Triple<Int, Double, Double>? {
        if (series == null) return null
        // Readings for today may not be written yet; fall back to yesterday's.
        val (day, x) = series.get(d)?.let { d to it }
            ?: series.get(d.minusDays(1))?.let { d.minusDays(1) to it }
            ?: return null
        val base = (1L..30L).mapNotNull { series[day.minusDays(it)] }
        if (base.size < 5) return null
        val mean = base.average()
        val sd = sqrt(base.sumOf { (it - mean) * (it - mean) } / base.size).coerceAtLeast(minSd)
        val z = (if (higherIsBetter) x - mean else mean - x) / sd
        return Triple((75 + gain * z).clamp().roundToInt(), x, mean)
    }

    fun strain(activeKcal: Double, exerciseMin: Double): Double =
        21.0 * (1 - kotlin.math.exp(-(activeKcal + 4 * exerciseMin) / 730.0))

    /** Strain range that suits a given recovery, WHOOP "Strain Coach" style. */
    fun strainTarget(recovery: Int?): ClosedFloatingPointRange<Double> = when {
        recovery == null -> 10.0..14.0
        recovery >= 85 -> 15.0..18.0
        recovery >= 70 -> 13.0..16.0
        recovery >= 55 -> 10.0..13.0
        else -> 5.0..10.0
    }

    fun strainLabel(strain: Double) = when {
        strain >= 18 -> "All out"
        strain >= 14 -> "Strenuous"
        strain >= 10 -> "Moderate"
        else -> "Light"
    }

    fun label(score: Int) = when {
        score >= 85 -> "Primed"
        score >= 70 -> "Ready"
        score >= 55 -> "Fair"
        else -> "Take it easy"
    }

    fun advice(score: Int) = when {
        score >= 85 -> "Your body is well recovered. A great day to push harder."
        score >= 70 -> "You're in good shape. Go about your day as planned."
        score >= 55 -> "Recovery is moderate. Keep intensity in check today."
        else -> "Your body is asking for rest. Prioritise sleep and easy movement."
    }

    fun sleepLabel(score: Int) = when {
        score >= 85 -> "Excellent"
        score >= 70 -> "Good"
        score >= 55 -> "Fair"
        else -> "Poor"
    }

    private fun weighted(parts: List<Pair<Double, Double>>): Int {
        val w = parts.sumOf { it.second }
        if (w == 0.0) return 0
        return (parts.sumOf { it.first * it.second } / w).roundToInt().coerceIn(0, 100)
    }

    private fun Double.clamp() = coerceIn(0.0, 100.0)

    private fun hm(min: Long) = "${min / 60}h ${min % 60}m"
}
