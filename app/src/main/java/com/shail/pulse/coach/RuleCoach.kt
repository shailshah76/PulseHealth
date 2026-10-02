package com.shail.pulse.coach

import kotlin.math.roundToInt

/**
 * Deterministic coaching from the same snapshot, used when Gemini Nano isn't available on the phone
 * so the Coach tab still gives grounded, useful answers.
 */
object RuleCoach {

    fun brief(s: CoachSnapshot): String {
        val target = "${s.strainTarget.start.roundToInt()}-${s.strainTarget.endInclusive.roundToInt()}"
        val r = s.recovery ?: return "I need a few more nights of sleep and heart data to learn your baseline. " +
            "Until then, aim for a strain of $target and ${s.sleepGoalH.fmt()}h of sleep tonight."
        val why = drivers(s)
        val today = when {
            r >= 85 -> "You're primed. Go after a hard session and aim for a strain of $target."
            r >= 70 -> "You're ready to train. A solid session landing at a strain of $target fits well."
            r >= 55 -> "Keep it moderate today, around a strain of $target, and favour technique over intensity."
            else -> "Make it a recovery day: easy movement only, keeping strain around $target."
        }
        val tonight = s.sleepDebtH?.takeIf { it >= 1.0 }
            ?.let { "You're carrying ${it.fmt()}h of sleep debt, so get to bed 30-45 minutes earlier tonight." }
            ?: "Protect a consistent bedtime tonight to keep the streak going."
        return "Recovery is $r%$why. $today $tonight"
    }

    fun answer(q: String, s: CoachSnapshot): String {
        val t = q.lowercase()
        return when {
            listOf("age", "older", "younger", "longevity", "aging", "ageing").any { it in t } -> age(s)
            listOf("sleep", "bed", "tired", "nap").any { it in t } -> sleep(s)
            listOf("hrv", "variability").any { it in t } -> hrv(s)
            listOf("resting", "heart rate", "rhr", "pulse").any { it in t } -> rhr(s)
            listOf("week", "plan", "schedule").any { it in t } -> week(s)
            listOf("strain", "train", "workout", "run", "lift", "gym", "push", "today", "exercise").any { it in t } -> train(s)
            listOf("recover", "low", "why", "score").any { it in t } -> brief(s)
            else -> brief(s) + "\n\nAsk me about training, sleep, HRV or resting heart rate for more detail."
        }
    }

    private fun drivers(s: CoachSnapshot): String {
        val parts = buildList {
            if (s.hrv != null && s.hrvBase != null) add(if (s.hrv >= s.hrvBase) "HRV above your usual" else "HRV below your usual")
            if (s.rhr != null && s.rhrBase != null && s.rhr > s.rhrBase + 2) add("resting heart rate running high")
            if (s.asleepMin != null && s.asleepMin < s.sleepGoalH * 60 - 45) add("short sleep")
        }
        return if (parts.isEmpty()) "" else ", driven by " + parts.joinToString(" and ")
    }

    private fun train(s: CoachSnapshot): String {
        val lo = s.strainTarget.start
        val hi = s.strainTarget.endInclusive
        val now = s.strain ?: 0.0
        return when {
            now >= hi -> "You've hit ${now.fmt()} strain, already at the top of today's ${lo.roundToInt()}-${hi.roundToInt()} target. " +
                "Anything more should be easy: a walk or mobility work."
            now >= lo -> "You're at ${now.fmt()}, inside today's target of ${lo.roundToInt()}-${hi.roundToInt()}. " +
                "A short, moderate session would round it out without overreaching."
            else -> "You're at ${now.fmt()} strain against a target of ${lo.roundToInt()}-${hi.roundToInt()}. " +
                when {
                    (s.recovery ?: 70) >= 70 -> "There's room for a quality session: intervals, a tempo run or heavy lifts."
                    (s.recovery ?: 70) >= 55 -> "Choose steady, zone 2 work for 30-45 minutes."
                    else -> "Keep it light: a walk, yoga or easy spin."
                }
        }
    }

    private fun sleep(s: CoachSnapshot): String {
        val last = s.asleepMin?.let { "You slept ${hm(it)} last night against a ${s.sleepGoalH.fmt()}h goal" }
            ?: "I don't see sleep for last night"
        val week = s.weekSleepH?.let { ", averaging ${it.fmt()}h this week" } ?: ""
        val debt = s.sleepDebtH?.takeIf { it >= 1 }?.let { " That leaves ${it.fmt()}h of debt; go to bed 30-45 minutes earlier for a few nights." }
            ?: " Keep your bedtime within 30 minutes of the same time each night."
        val stages = if (s.deepMin != null && s.asleepMin != null && s.asleepMin > 0 && s.deepMin * 100 / s.asleepMin < 13)
            " Deep sleep was light; skip late caffeine and alcohol and keep the room cool." else ""
        return "$last$week.$debt$stages"
    }

    private fun hrv(s: CoachSnapshot): String {
        val h = s.hrv ?: return "I don't have HRV readings yet. Wear your tracker overnight so it can capture them."
        val base = s.hrvBase?.let { " against a usual ${it.roundToInt()} ms" } ?: ""
        val trend = s.hrvTrend?.let { if (it >= 0) " It's up ${it.fmt()} ms on last week, a good sign." else " It's down ${(-it).fmt()} ms on last week; prioritise sleep and easier sessions." } ?: ""
        return "Your HRV is ${h.roundToInt()} ms$base.$trend Higher than your own baseline generally means better recovery."
    }

    private fun rhr(s: CoachSnapshot): String {
        val r = s.rhr ?: return "I don't have resting heart rate yet. It's measured best overnight."
        val base = s.rhrBase
        val note = when {
            base == null -> ""
            r > base + 5 -> " That's well above your usual ${base.roundToInt()} bpm, which often follows illness, alcohol, stress or hard training. Take it easy, and see a doctor if it stays high for several days."
            r > base + 2 -> " That's a little above your usual ${base.roundToInt()} bpm; keep intensity in check."
            else -> " That's right around your usual ${base.roundToInt()} bpm."
        }
        return "Your resting heart rate is ${r.roundToInt()} bpm.$note"
    }

    private fun age(s: CoachSnapshot): String {
        val a = s.healthAge ?: return "Add your birth year and sex in the You tab and I can estimate your Health Age."
        val d = a.age - a.chronological
        val head = "Your Health Age is ${a.age.fmt()}, " +
            (if (d < 0) "${(-d).fmt()} years younger" else "${d.fmt()} years older") + " than your actual age."
        val worst = a.factors.filter { it.years > 0.2 }.maxByOrNull { it.years }
        val tip = when (worst?.name) {
            null -> " Everything is pulling in the right direction; keep it consistent."
            "Cardio fitness" -> " Cardio fitness is the biggest lever: two 20-30 minute interval sessions a week raise VO2 max within a couple of months."
            "Daily steps" -> " Steps are adding years: build toward 8,000-10,000 a day, for example a 20-minute walk after meals."
            "Sleep duration" -> " Short sleep is adding years: aim for at least 7 hours by moving bedtime earlier."
            "Sleep regularity" -> " Irregular sleep timing is adding years: keep bed and wake times within 30 minutes, even on weekends."
            "Resting heart rate" -> " Resting heart rate is high for you: regular zone 2 cardio, less alcohol and better sleep bring it down."
            "Body mass index" -> " BMI is adding years: steady activity plus a modest calorie deficit helps."
            else -> " ${worst.name} is the biggest factor adding years (${worst.detail}); worth discussing with your doctor."
        }
        return head + tip
    }

    private fun week(s: CoachSnapshot): String {
        val r = s.weekRecovery?.roundToInt()
        val hard = if ((r ?: 65) >= 67) 3 else 2
        return "Your recovery has averaged ${r ?: "--"}% this week. Plan $hard harder days on mornings you're 70%+, " +
            "with easy or rest days after each one. Fill the rest with 30-45 minutes of zone 2, and keep sleep near " +
            "${s.sleepGoalH.fmt()}h to support it."
    }
}
