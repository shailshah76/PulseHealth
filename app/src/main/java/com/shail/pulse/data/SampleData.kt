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

    fun history(days: Long = 365): History = history(LocalDate.now().minusDays(days - 1))

    fun history(first: LocalDate): History {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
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
        val spo2 = mutableMapOf<LocalDate, Double>()
        val resp = mutableMapOf<LocalDate, Double>()
        val skin = mutableMapOf<LocalDate, Double>()
        val sys = mutableMapOf<LocalDate, Double>()
        val dia = mutableMapOf<LocalDate, Double>()
        val fat = mutableMapOf<LocalDate, Double>()
        val lean = mutableMapOf<LocalDate, Double>()
        val total = mutableMapOf<LocalDate, Double>()
        val bmr = mutableMapOf<LocalDate, Double>()
        val glucose = mutableMapOf<LocalDate, GlucoseDay>()
        val fasting = mutableMapOf<LocalDate, Double>()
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

            if (rnd.nextDouble() < 0.94) nights[d] = night(d, zone, rnd, weekend).let {
                if (weekend && rnd.nextDouble() < 0.3) it.copy(napMin = rnd.nextLong(15, 50)) else it
            }

            val ill = rnd.nextDouble() < 0.03
            spo2[d] = 96.5 + rnd.nextDouble(-1.2, 1.8) - if (ill) 1.5 else 0.0
            resp[d] = 14.2 - fitness + rnd.nextDouble(-0.6, 0.6) + if (ill) 1.8 else 0.0
            skin[d] = rnd.nextDouble(-0.4, 0.4) + if (ill) 0.9 else 0.0
            if (rnd.nextDouble() < 0.25) {
                sys[d] = 121 - fitness * 6 + rnd.nextDouble(-6.0, 6.0)
                dia[d] = 79 - fitness * 4 + rnd.nextDouble(-4.0, 4.0)
            }
            weight[d]?.let { w ->
                fat[d] = 19.5 - fitness * 3 + rnd.nextDouble(-0.5, 0.5)
                lean[d] = w * (1 - fat.getValue(d) / 100)
            }
            bmr[d] = 1_760.0 * dayFrac
            total[d] = bmr.getValue(d) + kcal.getValue(d)
            // The last 3 weeks have a CGM on; before that, the odd fasting finger prick.
            if (!d.isBefore(today.minusDays(20))) {
                val avg = 98 + rnd.nextDouble(-6.0, 8.0)
                val inRange = rnd.nextDouble(91.0, 99.5)
                val low = rnd.nextDouble(0.0, (100 - inRange) / 3)
                glucose[d] = GlucoseDay(avg, avg - 22, avg + 55, rnd.nextDouble(14.0, 24.0), inRange, 96, low, 100 - inRange - low)
                fasting[d] = 88 + rnd.nextDouble(-5.0, 7.0)
            } else if (rnd.nextDouble() < 0.1) {
                val f = 91 + rnd.nextDouble(-6.0, 8.0)
                glucose[d] = GlucoseDay(f, f, f, null, null, 1)
                fasting[d] = f
            }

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
                Metric.SPO2 to spo2, Metric.RESP_RATE to resp, Metric.SKIN_TEMP to skin,
                Metric.BP_SYSTOLIC to sys, Metric.BP_DIASTOLIC to dia,
                Metric.BODY_FAT to fat, Metric.LEAN_MASS to lean,
                Metric.TOTAL_KCAL to total, Metric.BMR to bmr,
                Metric.GLUCOSE to glucose.mapValues { it.value.avg }, Metric.FASTING_GLUCOSE to fasting,
                Metric.GLUCOSE_TIR to glucose.mapNotNull { (k, v) -> v.inRangePct?.let { k to it } }.toMap(),
            ),
            nights = nights,
            workouts = workouts.sortedByDescending { it.start },
            glucose = glucose,
            isSample = true,
            heightCm = 178.0,
            dataThrough = java.time.Instant.now().minus(Duration.ofMinutes(4)),
        )
    }

    /** Used in sample mode until the user enters their own details, so Health Age can be explored. */
    val profile = Profile(
        birthYear = 1992, sex = Sex.MALE, heightCm = 178,
        fastingGlucose = 92, fastingInsulin = 7.5, triglycerides = 110, hdl = 52,
        labDate = LocalDate.now().minusDays(45),
    )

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
