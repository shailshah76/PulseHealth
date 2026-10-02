package com.shail.pulse.data

import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/** A year of realistic-looking demo data so every screen can be explored without real records. */
object SampleData {

    fun history(days: Long = 365): History {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val first = today.minusDays(days - 1)
        val rnd = Random(42)

        val steps = mutableMapOf<LocalDate, Double>()
        val kcal = mutableMapOf<LocalDate, Double>()
        val exercise = mutableMapOf<LocalDate, Double>()
        val distance = mutableMapOf<LocalDate, Double>()
        val resting = mutableMapOf<LocalDate, Double>()
        val hrv = mutableMapOf<LocalDate, Double>()
        val avgHr = mutableMapOf<LocalDate, Double>()
        val weight = mutableMapOf<LocalDate, Double>()
        val vo2 = mutableMapOf<LocalDate, Double>()
        val nights = mutableMapOf<LocalDate, SleepNight>()
        val workouts = mutableListOf<Workout>()

        var fitness = 0.0
        var d = first
        var i = 0
        while (!d.isAfter(today)) {
            val season = sin(i / 365.0 * 2 * PI)
            val weekend = d.dayOfWeek == DayOfWeek.SATURDAY || d.dayOfWeek == DayOfWeek.SUNDAY
            val dayFrac = if (d == today) LocalTime.now().toSecondOfDay() / 86400.0 else 1.0
            fitness = (fitness + rnd.nextDouble(-0.02, 0.025)).coerceIn(-0.3, 0.6)

            val s = (7_500 + season * 1_200 + fitness * 2_500 + (if (weekend) 1_800 else 0) + rnd.nextInt(-2_800, 3_600))
                .coerceAtLeast(1_500.0) * dayFrac
            steps[d] = s
            distance[d] = s * 0.00074
            val worked = rnd.nextDouble() < 0.55
            val ex = if (worked) rnd.nextInt(20, 75).toDouble() else rnd.nextInt(0, 15).toDouble()
            exercise[d] = ex * dayFrac
            kcal[d] = (s * 0.035 + ex * 6.5 + rnd.nextInt(-40, 60)).coerceAtLeast(60.0) * dayFrac

            resting[d] = 58 - fitness * 6 + rnd.nextDouble(-2.5, 2.5) + if (rnd.nextDouble() < 0.06) 5.0 else 0.0
            hrv[d] = 46 + fitness * 14 + rnd.nextDouble(-8.0, 8.0)
            avgHr[d] = resting.getValue(d) + 14 + rnd.nextDouble(-3.0, 4.0)
            if (worked && rnd.nextDouble() < 0.3) vo2[d] = 42 + fitness * 9 + rnd.nextDouble(-1.0, 1.0)
            if (rnd.nextDouble() < 0.45) weight[d] = 80.5 - i * 0.006 + season * 0.6 + rnd.nextDouble(-0.4, 0.4)

            if (rnd.nextDouble() < 0.94) nights[d] = night(d, zone, rnd, weekend)

            if (worked && (d != today || LocalTime.now().hour >= 8)) {
                val kind = listOf(WorkoutKind.RUN, WorkoutKind.STRENGTH, WorkoutKind.RIDE, WorkoutKind.YOGA, WorkoutKind.WALK, WorkoutKind.HIIT)
                    .let { it[rnd.nextInt(it.size)] }
                val start = d.atTime(if (rnd.nextBoolean()) 7 else 18, rnd.nextInt(0, 50)).atZone(zone).toInstant()
                workouts += Workout(titleFor(kind), kind, start, start.plus(Duration.ofMinutes(ex.toLong().coerceAtLeast(20))))
            }
            d = d.plusDays(1)
            i++
        }

        return History(
            first = first,
            last = today,
            series = mapOf(
                Metric.STEPS to steps, Metric.DISTANCE to distance, Metric.ACTIVE_KCAL to kcal,
                Metric.EXERCISE to exercise, Metric.RESTING_HR to resting, Metric.HRV to hrv,
                Metric.AVG_HR to avgHr, Metric.WEIGHT to weight, Metric.VO2_MAX to vo2,
                Metric.SLEEP to nights.mapValues { it.value.asleepMin / 60.0 },
            ),
            nights = nights,
            workouts = workouts.sortedByDescending { it.start },
            spo2Latest = 97.0,
            isSample = true,
            heightCm = 178.0,
            dataThrough = java.time.Instant.now().minus(Duration.ofMinutes(4)),
        )
    }

    /** Used in sample mode until the user enters their own details, so Health Age can be explored. */
    val profile = Profile(birthYear = 1992, sex = Sex.MALE, heightCm = 178)

    fun dayDetail(date: LocalDate): DayDetail {
        val rnd = Random(date.toEpochDay())
        val isToday = date == LocalDate.now()
        val slots = if (isToday) (LocalTime.now().toSecondOfDay() / 1800) else 48
        val hourly = (0 until slots).map { slot ->
            val h = slot / 2f
            val base = 58f + 18f * sin(((h - 8f) / 24f) * 2 * PI).toFloat().coerceAtLeast(-0.4f)
            val spike = if (h in 7f..8f || h in 18f..19f && rnd.nextBoolean()) 45f else 0f
            h to (base + spike + rnd.nextFloat() * 8f)
        }
        return DayDetail(
            date, hourly,
            hrMin = hourly.minOfOrNull { it.second }?.toLong(),
            hrMax = hourly.maxOfOrNull { it.second }?.toLong(),
            hrAvg = hourly.map { it.second }.average().takeIf { !it.isNaN() }?.toLong(),
        )
    }

    private fun night(wake: LocalDate, zone: ZoneId, rnd: Random, weekend: Boolean): SleepNight {
        val bedMinute = 22 * 60 + 40 + rnd.nextInt(-40, 90) + if (weekend) 45 else 0
        var t = wake.minusDays(1).atStartOfDay(zone).toInstant().plus(Duration.ofMinutes(bedMinute.toLong()))
        val start = t
        val target = rnd.nextInt(330, 500)
        val spans = mutableListOf<SleepStageSpan>()
        var elapsed = 0
        var cycle = 0
        while (elapsed < target) {
            val plan = buildList {
                add(SleepStage.LIGHT to rnd.nextInt(15, 35))
                add(SleepStage.DEEP to (if (cycle < 2) rnd.nextInt(25, 50) else rnd.nextInt(0, 15)))
                add(SleepStage.LIGHT to rnd.nextInt(10, 25))
                add(SleepStage.REM to (10 + cycle * 8 + rnd.nextInt(0, 12)))
                if (rnd.nextDouble() < 0.35) add(SleepStage.AWAKE to rnd.nextInt(2, 9))
            }
            for ((stage, m) in plan) {
                if (m == 0) continue
                val end = t.plus(Duration.ofMinutes(m.toLong()))
                spans += SleepStageSpan(stage, t, end)
                t = end
                elapsed += m
            }
            cycle++
        }
        fun mins(s: SleepStage) = spans.filter { it.stage == s }.sumOf { Duration.between(it.start, it.end).toMinutes() }
        val awake = mins(SleepStage.AWAKE)
        return SleepNight(
            wakeDate = wake, start = start, end = t, stages = spans, hasStages = true,
            asleepMin = Duration.between(start, t).toMinutes() - awake, awakeMin = awake,
            deepMin = mins(SleepStage.DEEP), remMin = mins(SleepStage.REM), lightMin = mins(SleepStage.LIGHT),
        )
    }

    private fun titleFor(k: WorkoutKind) = when (k) {
        WorkoutKind.RUN -> "Morning run"
        WorkoutKind.STRENGTH -> "Strength session"
        WorkoutKind.RIDE -> "Bike ride"
        WorkoutKind.YOGA -> "Yoga flow"
        WorkoutKind.WALK -> "Brisk walk"
        WorkoutKind.HIIT -> "HIIT"
        else -> k.label
    }
}
