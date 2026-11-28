package com.shail.pulse.data

import java.io.Serializable
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class Sex(val label: String) { MALE("Male"), FEMALE("Female") }

/** What the user tells Pulse about themselves. Everything is optional; Health Age needs birth year and sex. */
data class Profile(
    val birthYear: Int? = null,
    val sex: Sex? = null,
    val heightCm: Int? = null,
    /** Latest HbA1c from a blood test, in %. */
    val a1c: Double? = null,
    /** Latest LDL cholesterol from a blood test, in mg/dL. */
    val ldl: Int? = null,
    /** Fasting plasma glucose from a blood test, in mg/dL. */
    val fastingGlucose: Int? = null,
    /** Fasting insulin from a blood test, in µIU/mL. */
    val fastingInsulin: Double? = null,
    /** Fasting triglycerides from a blood test, in mg/dL. */
    val triglycerides: Int? = null,
    /** HDL cholesterol from a blood test, in mg/dL. */
    val hdl: Int? = null,
    /** When the blood test was taken. Lab values only count from this day on. */
    val labDate: LocalDate? = null,
) {
    val complete get() = birthYear != null && sex != null
    val hasLabs get() = a1c != null || ldl != null || fastingGlucose != null || fastingInsulin != null ||
        triglycerides != null || hdl != null

    /** Whether lab results apply on [date]: only from the test day on, so they don't rewrite history. */
    fun labsApplyOn(date: LocalDate) = labDate == null || !date.isBefore(labDate)
}

/** One input to Health Age. [years] is how much it moves you older (+) or younger (-). */
data class AgeFactor(
    val name: String,
    val years: Double,
    val detail: String,
    val estimated: Boolean = false,
    /** From blood test results rather than tracker data. */
    val lab: Boolean = false,
) : Serializable

data class HealthAge(
    val age: Double,
    /** Actual age in fractional years (birth assumed mid-year, since we only ask for the year). */
    val chronological: Double,
    val factors: List<AgeFactor>,
) : Serializable {
    val delta get() = age - chronological
}

/**
 * Pulse's take on the "Health Age" idea Apple announced in September 2026: how your body's markers
 * compare with what's typical for your age. Apple hasn't published its model, so this one is our own
 * and is built from published research:
 *
 * Each factor's link to all-cause mortality (a hazard ratio from large studies) is turned into
 * years using the Gompertz law (mortality risk roughly doubles every 8 years of adult age),
 * i.e. years = 8 / ln 2 x ln(HR), about 11.5 x ln(HR).
 *
 *  - Cardio fitness: each 1 MET (3.5 ml/kg/min) of VO2 max above the norm for your age and sex is
 *    HR 0.87 (Kodama 2009). Norms are FRIEND registry averages. Without a measured VO2 max we
 *    estimate it from resting HR (Uth 2004) and count it half, since resting HR is scored separately.
 *  - Resting heart rate: HR 1.09 per 10 bpm (Zhang 2016), relative to 65 bpm.
 *  - Daily steps: HR about 0.85 per extra 1,000 steps (Banach 2023), relative to 7,000 and
 *    capped at 2,000-12,000, halved because steps overlap with fitness.
 *  - Sleep duration: about HR 1.10 per hour under 7h and 1.13 per hour over 9h (Cappuccio 2010).
 *  - Sleep regularity: irregular sleep timing raises risk by up to HR 1.3 (Windred 2024).
 *  - HRV: a small adjustment against typical RMSSD for your age.
 *  - BMI (with height): HR 1.31 per 5 kg/m2 above 25 (Prospective Studies Collaboration 2009).
 *  - Optional labs: HbA1c above 5.6% and LDL above 100 mg/dL.
 *
 * Because the lifestyle markers overlap, their sum is shrunk by 25% and the total is capped at
 * +/-15 years. This is a wellness estimate, not a medical assessment.
 */
object HealthAgeModel {

    private const val GOMPERTZ = 11.54 // 8 / ln 2
    private const val SHRINK = 0.75

    fun compute(h: History, p: Profile, date: LocalDate): HealthAge? {
        val birth = p.birthYear ?: return null
        val sex = p.sex ?: return null
        val exact = date.year - birth - 0.5 + (date.dayOfYear - 1) / 365.25
        val age = exact.toInt()
        if (age !in 18..100) return null
        val window = (0L..29L).map { date.minusDays(it) }
        fun mean(m: Metric, min: Int = 7, skipToday: Boolean = false) =
            window.filter { !skipToday || it != date }.mapNotNull { h.value(m, it) }
                .takeIf { it.size >= min }?.average()

        val f = mutableListOf<AgeFactor>()
        val rhr = mean(Metric.RESTING_HR)

        // Cardio fitness: the strongest single predictor.
        val measured = (0L..89L).firstNotNullOfOrNull { h.value(Metric.VO2_MAX, date.minusDays(it)) }
        val vo2 = measured ?: rhr?.let { 15.3 * (208 - 0.7 * age) / it }
        if (vo2 != null) {
            // Average treadmill VO2 max by age and sex from the FRIEND registry (Kaminsky 2015).
            val norm = if (sex == Sex.MALE) 60.3 - 0.49 * age else 47.6 - 0.40 * age
            val mets = (vo2 - norm) / 3.5
            var years = GOMPERTZ * ln(0.87) * mets
            if (measured == null) years *= 0.5
            f += AgeFactor(
                "Cardio fitness", years.coerceIn(-8.0, 8.0),
                "VO2 max ${vo2.fmt1()} · typical ${norm.fmt1()} at $age" + if (measured == null) " · estimated" else "",
                estimated = measured == null,
            )
        }

        if (rhr != null) {
            f += AgeFactor(
                "Resting heart rate", (GOMPERTZ * ln(1.09) * (rhr - 65) / 10).coerceIn(-3.0, 5.0),
                "${rhr.roundToInt()} bpm 30-day average",
            )
        }

        mean(Metric.STEPS, skipToday = true)?.let { steps ->
            val years = GOMPERTZ * ln(0.85) * (steps.coerceIn(2_000.0, 12_000.0) - 7_000) / 1_000 * 0.5
            f += AgeFactor("Daily steps", years, "${(steps / 100).roundToInt() * 100} a day on average")
        }

        val nights = window.mapNotNull { h.nights[it] }
        if (nights.size >= 7) {
            val hours = nights.map { it.asleepMin / 60.0 }.average()
            val years = when {
                hours < 7 -> GOMPERTZ * ln(1.10) * (7 - hours)
                hours > 9 -> GOMPERTZ * ln(1.13) * (hours - 9)
                else -> -0.3
            }
            f += AgeFactor("Sleep duration", years.coerceIn(-0.5, 4.0), "${hours.fmt1()}h a night on average")

            // Spread of sleep midpoints, in minutes, wrapped around midnight.
            val zone = ZoneId.systemDefault()
            val mids = nights.map {
                val mid = it.start.plusSeconds(java.time.Duration.between(it.start, it.end).seconds / 2).atZone(zone)
                ((mid.hour * 60 + mid.minute + 720) % 1440).toDouble()
            }
            val m = mids.average()
            val sd = sqrt(mids.sumOf { (it - m) * (it - m) } / mids.size)
            val irregular = if (sd < 30) -0.5 else GOMPERTZ * ln(1 + 0.3 * ((sd - 30) / 60).coerceIn(0.0, 1.0))
            f += AgeFactor("Sleep regularity", irregular, "Sleep timing varies ±${sd.roundToInt()} min")
        }

        mean(Metric.HRV)?.let { hrv ->
            val norm = (55 - 0.5 * age).coerceAtLeast(18.0)
            f += AgeFactor("HRV", (-0.1 * (hrv - norm)).coerceIn(-2.0, 2.0), "${hrv.roundToInt()} ms · typical ${norm.roundToInt()} at $age")
        }

        val height = p.heightCm?.toDouble() ?: h.heightCm
        val weight = (0L..89L).firstNotNullOfOrNull { h.value(Metric.WEIGHT, date.minusDays(it)) }
        if (height != null && weight != null && height > 100) {
            val bmi = weight / (height / 100).let { it * it }
            val years = when {
                bmi > 25 -> GOMPERTZ * ln(1.31) * (bmi - 25) / 5
                bmi < 18.5 -> 0.8 * (18.5 - bmi)
                else -> 0.0
            }
            f += AgeFactor("Body mass index", years.coerceIn(0.0, 6.0), "BMI ${bmi.fmt1()}")
        }

        val lifestyle = f.size
        val labs = p.labsApplyOn(date)
        p.a1c?.takeIf { labs }?.let { a1c ->
            f += AgeFactor("HbA1c", (GOMPERTZ * ln(1.2) * (a1c - 5.6)).coerceIn(0.0, 6.0), "${a1c.fmt1()}% from your lab results", lab = true)
        }
        p.ldl?.takeIf { labs }?.let { ldl ->
            f += AgeFactor("LDL cholesterol", (GOMPERTZ * ln(1.07) * (ldl - 100) / 38.7).coerceIn(-0.5, 3.0), "$ldl mg/dL from your lab results", lab = true)
        }

        if (lifestyle < 2) return null
        val scaled = f.map { it.copy(years = it.years * SHRINK) }
        val total = scaled.sumOf { it.years }.coerceIn(-15.0, 15.0)
        return HealthAge(exact + total, exact, scaled.sortedByDescending { abs(it.years) })
    }

    /**
     * Years of Health Age gained per calendar year over the past ~90 days, WHOOP "pace of aging"
     * style. 1.0x is ageing at the normal rate; below 1x means your markers are improving.
     */
    fun pace(h: History, date: LocalDate): Double? {
        val now = h.healthAge[date] ?: return null
        val then = (85L..95L).firstNotNullOfOrNull { h.healthAge[date.minusDays(it)] } ?: return null
        val elapsed = now.chronological - then.chronological
        if (elapsed <= 0) return null
        // Labs entered part-way through the window would read as sudden ageing, so pace tracks the
        // wearable markers only.
        fun tracked(a: HealthAge) = a.age - a.factors.filter { it.lab }.sumOf { it.years }
        return ((tracked(now) - tracked(then)) / elapsed).coerceIn(-1.0, 3.0)
    }

    private fun Double.fmt1() = String.format(java.util.Locale.US, "%.1f", this)
}
