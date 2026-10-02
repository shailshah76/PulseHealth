package com.shail.pulse.data

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

enum class Range(val label: String, val days: Long, val caption: String) {
    WEEK("Week", 7, "Last 7 days"),
    MONTH("Month", 30, "Last 30 days"),
    QUARTER("3 Months", 91, "Last 3 months"),
    YEAR("Year", 365, "Last 12 months"),
}

/** One bar / point on a trend chart. [value] is the daily average of days that have data. */
data class Bucket(val start: LocalDate, val end: LocalDate, val value: Double?, val label: String)

data class PeriodStats(
    val average: Double?,
    val min: DayValue?,
    val max: DayValue?,
    val total: Double,
    val daysWithData: Int,
    val previousAverage: Double?,
) {
    val delta: Double? get() = if (average != null && previousAverage != null) average - previousAverage else null
}

object Periods {
    private val locale get() = Locale.getDefault()
    private val dayMonth get() = DateTimeFormatter.ofPattern("MMM d", locale)

    fun buckets(h: History, m: Metric, r: Range, end: LocalDate = h.last): List<Bucket> {
        val data = h.series[m].orEmpty()
        fun avg(from: LocalDate, to: LocalDate): Double? {
            val vals = generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(to) }.mapNotNull { data[it] }.toList()
            return if (vals.isEmpty()) null else vals.average()
        }
        return when (r) {
            Range.WEEK -> (6 downTo 0).map { i ->
                val d = end.minusDays(i.toLong())
                Bucket(d, d, data[d], d.dayOfWeek.getDisplayName(TextStyle.SHORT, locale))
            }
            Range.MONTH -> (29 downTo 0).map { i ->
                val d = end.minusDays(i.toLong())
                Bucket(d, d, data[d], d.format(dayMonth))
            }
            Range.QUARTER -> (12 downTo 0).map { i ->
                val to = end.minusDays(i * 7L)
                val from = to.minusDays(6)
                Bucket(from, to, avg(from, to), from.format(dayMonth))
            }
            Range.YEAR -> (11 downTo 0).map { i ->
                val ym = YearMonth.from(end).minusMonths(i.toLong())
                val from = ym.atDay(1)
                val to = minOf(ym.atEndOfMonth(), end)
                Bucket(from, to, avg(from, to), ym.month.getDisplayName(TextStyle.NARROW, locale))
            }
        }
    }

    fun stats(h: History, m: Metric, r: Range, end: LocalDate = h.last): PeriodStats {
        val data = h.series[m].orEmpty()
        fun window(endDay: LocalDate) = (0 until r.days).mapNotNull { i ->
            val d = endDay.minusDays(i)
            data[d]?.let { DayValue(d, it) }
        }
        val cur = window(end)
        val prev = window(end.minusDays(r.days))
        // Today is still in progress, so it would drag down averages and minimums of daily totals.
        val complete = if (m.additive) cur.filter { it.date != LocalDate.now() } else cur
        return PeriodStats(
            average = complete.takeIf { it.isNotEmpty() }?.map { it.value }?.average(),
            min = complete.minByOrNull { it.value },
            max = cur.maxByOrNull { it.value },
            total = cur.sumOf { it.value },
            daysWithData = cur.size,
            previousAverage = prev.takeIf { it.size >= 2 }?.map { it.value }?.average(),
        )
    }

    /** Most recent value at or before [end], with its date. */
    fun latest(h: History, m: Metric, end: LocalDate = h.last): DayValue? {
        val data = h.series[m] ?: return null
        return data.filterKeys { !it.isAfter(end) }.maxByOrNull { it.key }?.let { DayValue(it.key, it.value) }
    }

    fun labelEvery(r: Range) = when (r) {
        Range.WEEK -> 1
        Range.MONTH -> 7
        Range.QUARTER -> 4
        Range.YEAR -> 1
    }
}
