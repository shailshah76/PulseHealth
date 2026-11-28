package com.shail.pulse.data

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.aggregate.AggregateMetric
import androidx.health.connect.client.aggregate.AggregationResultGroupedByPeriod
import androidx.health.connect.client.changes.DeletionChange
import androidx.health.connect.client.changes.UpsertionChange
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.BasalMetabolicRateRecord
import androidx.health.connect.client.records.BloodGlucoseRecord
import androidx.health.connect.client.records.BloodPressureRecord
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.HeightRecord
import androidx.health.connect.client.records.LeanBodyMassRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RespiratoryRateRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SkinTemperatureRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.Vo2MaxRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ChangesTokenRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Period
import java.time.ZoneId
import kotlin.math.sqrt
import kotlin.reflect.KClass
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

class HealthRepository(context: Context) {

    private val client by lazy { HealthConnectClient.getOrCreate(context) }
    private val zone: ZoneId get() = ZoneId.systemDefault()

    suspend fun grantedPermissions(): Set<String> =
        client.permissionController.getGrantedPermissions()

    /** Skin temperature needs a newer Health Connect; asking for it on an older one is pointless. */
    private val skinTempAvailable: Boolean by lazy {
        runCatching {
            client.features.getFeatureStatus(HealthConnectFeatures.FEATURE_SKIN_TEMPERATURE) ==
                HealthConnectFeatures.FEATURE_STATUS_AVAILABLE
        }.getOrDefault(false)
    }

    /** Everything Pulse asks Health Connect for on this device. */
    val permissions: Set<String> by lazy {
        if (skinTempAvailable) PERMISSIONS + HealthPermission.getReadPermission(SkinTemperatureRecord::class) else PERMISSIONS
    }

    /**
     * Loads daily history from [first] through [until] (default today). [only] limits the read to those
     * permissions, used to fetch just the data types the user has newly allowed; [skip] leaves some out,
     * used to load slow types after the rest is already on screen.
     */
    suspend fun loadSince(
        first: LocalDate,
        until: LocalDate? = null,
        only: Set<String>? = null,
        skip: Set<String> = emptySet(),
    ): History = coroutineScope {
        val granted = grantedPermissions()
        fun has(type: KClass<out Record>) = HealthPermission.getReadPermission(type).let {
            it in granted && (only == null || it in only) && it !in skip
        }

        val today = until?.let { minOf(it, LocalDate.now(zone)) } ?: LocalDate.now(zone)
        val from = first.atStartOfDay(zone).toInstant()
        val now = if (until == null) Instant.now() else minOf(Instant.now(), today.plusDays(1).atStartOfDay(zone).toInstant())
        val range = TimeRangeFilter.between(from, now)
        val t0 = android.os.SystemClock.elapsedRealtime()
        // Logs how long each data type took, so slow sources are easy to spot.
        suspend fun <T> timed(name: String, block: suspend () -> T?): T? {
            val t = android.os.SystemClock.elapsedRealtime()
            return block().also { r ->
                val ms = android.os.SystemClock.elapsedRealtime() - t
                if (r != null && ms > 300) android.util.Log.i("Pulse", "  $name: $ms ms (${(r as? Map<*, *>)?.size ?: (r as? List<*>)?.size ?: "-"})")
            }
        }

        // All daily totals in one request per 60 days. Health Connect handles aggregate requests one
        // at a time, so five separate ones queue behind each other and the first screen waits ~17 s.
        val dailyMetrics = buildSet<AggregateMetric<*>> {
            if (has(StepsRecord::class)) add(StepsRecord.COUNT_TOTAL)
            if (has(DistanceRecord::class)) add(DistanceRecord.DISTANCE_TOTAL)
            if (has(ActiveCaloriesBurnedRecord::class)) add(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL)
            if (has(ExerciseSessionRecord::class)) add(ExerciseSessionRecord.EXERCISE_DURATION_TOTAL)
            if (skinTempAvailable && has(SkinTemperatureRecord::class)) add(SkinTemperatureRecord.TEMPERATURE_DELTA_AVG)
        }
        val totals = async { timed("daily totals") { if (dailyMetrics.isEmpty()) null else dailyGroups(dailyMetrics, first, today) } }
        // Average heart rate is the slowest aggregate (it averages every sample), so it runs on its own.
        val avgHr = async {
            timed("avgHr") {
                if (has(HeartRateRecord::class)) safe { dailyGroups(setOf(HeartRateRecord.BPM_AVG), first, today).series(HeartRateRecord.BPM_AVG) { it.toDouble() } } else null
            }
        }
        val resting = async {
            timed("resting") {
                if (has(RestingHeartRateRecord::class)) safe {
                    readAll(RestingHeartRateRecord::class, range)
                        .groupBy { it.time.atZone(zone).toLocalDate() }
                        .mapValues { (_, v) -> v.map { it.beatsPerMinute }.average() }
                } else null
            }
        }
        val hrv = async {
            timed("hrv") {
                if (has(HeartRateVariabilityRmssdRecord::class)) safe {
                    readAll(HeartRateVariabilityRmssdRecord::class, range)
                        .groupBy { it.time.atZone(zone).toLocalDate() }
                        .mapValues { (_, v) -> v.map { it.heartRateVariabilityMillis }.average() }
                } else null
            }
        }
        val weight = async {
            timed("weight") {
                if (has(WeightRecord::class)) safe {
                    readAll(WeightRecord::class, range)
                        .sortedBy { it.time }
                        .associate { it.time.atZone(zone).toLocalDate() to it.weight.inKilograms }
                } else null
            }
        }
        val nights = async {
            timed("nights") {
                if (has(SleepSessionRecord::class)) safe {
                    // Start a day early so the first night (which began the evening before) is complete.
                    buildNights(readAll(SleepSessionRecord::class, TimeRangeFilter.between(from.minus(Duration.ofDays(1)), now)))
                        // The extra day is only there to complete the first night; don't let it overwrite cached nights.
                        .filterKeys { !it.isBefore(first) }
                } else null
            }
        }
        val workouts = async {
            timed("workouts") {
                if (has(ExerciseSessionRecord::class)) safe {
                    readAll(ExerciseSessionRecord::class, range)
                        .sortedByDescending { it.startTime }
                        .map {
                            val kind = kindOf(it.exerciseType)
                            Workout(it.title ?: kind.label, kind, it.startTime, it.endTime)
                        }
                } else null
            }
        }
        val spo2 = async {
            timed("spo2") {
                if (has(OxygenSaturationRecord::class)) safe {
                    readAll(OxygenSaturationRecord::class, range).dailyAverage({ it.time }) { it.percentage.value }
                } else null
            }
        }
        val resp = async {
            timed("resp") {
                if (has(RespiratoryRateRecord::class)) safe {
                    readAll(RespiratoryRateRecord::class, range).dailyAverage({ it.time }) { it.rate }
                } else null
            }
        }
        val bp = async {
            timed("bp") {
                if (has(BloodPressureRecord::class)) safe { readAll(BloodPressureRecord::class, range) } else null
            }
        }
        val bodyFat = async {
            timed("bodyFat") {
                if (has(BodyFatRecord::class)) safe {
                    readAll(BodyFatRecord::class, range).dailyAverage({ it.time }) { it.percentage.value }
                } else null
            }
        }
        val lean = async {
            timed("lean") {
                if (has(LeanBodyMassRecord::class)) safe {
                    readAll(LeanBodyMassRecord::class, range).dailyAverage({ it.time }) { it.mass.inKilograms }
                } else null
            }
        }
        // Energy is summed from the records themselves. Health Connect's own totals pad missing time with
        // estimated resting burn (inventing calories, even for hours still to come) and are very slow to
        // compute: over two minutes for 40 days on a Pixel, against seconds for everything else.
        val totalKcal = async {
            timed("totalKcal") {
                if (has(TotalCaloriesBurnedRecord::class)) safe {
                    // Several apps can write the same calories (a tracker and its companion app), so
                    // each day uses the single source with the most complete total instead of adding them.
                    readAll(TotalCaloriesBurnedRecord::class, range)
                        .groupBy { it.startTime.atZone(zone).toLocalDate() }
                        .mapValues { (_, v) ->
                            v.groupBy { it.metadata.dataOrigin.packageName }.values.maxOf { recs -> recs.sumOf { it.energy.inKilocalories } }
                        }
                } else null
            }
        }
        val bmr = async {
            timed("bmr") {
                if (has(BasalMetabolicRateRecord::class)) safe {
                    readAll(BasalMetabolicRateRecord::class, range).dailyAverage({ it.time }) { it.basalMetabolicRate.inKilocaloriesPerDay }
                } else null
            }
        }
        val glucose = async {
            timed("glucose") {
                if (has(BloodGlucoseRecord::class)) safe { readAll(BloodGlucoseRecord::class, range) } else null
            }
        }
        val vo2 = async {
            timed("vo2") {
                if (has(Vo2MaxRecord::class)) safe {
                    readAll(Vo2MaxRecord::class, range)
                        .groupBy { it.time.atZone(zone).toLocalDate() }
                        .mapValues { (_, v) -> v.map { it.vo2MillilitersPerMinuteKilogram }.average() }
                } else null
            }
        }
        val height = async {
            timed("height") {
                if (has(HeightRecord::class)) safe {
                    // Height rarely changes, so look back further than the history window.
                    readAll(HeightRecord::class, TimeRangeFilter.between(now.minus(Duration.ofDays(3 * 365)), now))
                        .maxByOrNull { it.time }?.height?.inMeters?.times(100)
                } else null
            }
        }
        // Cheap (one record), and the header needs it, so it's read even when heart rate is skipped.
        val through = async {
            if (HealthPermission.getReadPermission(HeartRateRecord::class) in granted) safe { latestReading() } else null
        }

        val nightMap = nights.await().orEmpty()
        val series = buildMap {
            totals.await()?.let { g ->
                put(Metric.STEPS, g.series(StepsRecord.COUNT_TOTAL) { it.toDouble() })
                put(Metric.DISTANCE, g.series(DistanceRecord.DISTANCE_TOTAL) { it.inKilometers })
                put(Metric.ACTIVE_KCAL, g.series(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL) { it.inKilocalories })
                put(Metric.EXERCISE, g.series(ExerciseSessionRecord.EXERCISE_DURATION_TOTAL) { it.toMinutes().toDouble() })
                put(Metric.SKIN_TEMP, g.series(SkinTemperatureRecord.TEMPERATURE_DELTA_AVG) { it.inCelsius })
            }
            avgHr.await()?.let { put(Metric.AVG_HR, it) }
            resting.await()?.let { put(Metric.RESTING_HR, it) }
            hrv.await()?.let { put(Metric.HRV, it) }
            weight.await()?.let { put(Metric.WEIGHT, it) }
            vo2.await()?.let { put(Metric.VO2_MAX, it) }
            if (nightMap.isNotEmpty()) put(Metric.SLEEP, nightMap.mapValues { it.value.asleepMin / 60.0 })
            spo2.await()?.let { put(Metric.SPO2, it) }
            resp.await()?.let { put(Metric.RESP_RATE, it) }
            bodyFat.await()?.let { put(Metric.BODY_FAT, it) }
            lean.await()?.let { put(Metric.LEAN_MASS, it) }
            totalKcal.await()?.let { put(Metric.TOTAL_KCAL, it) }
            bmr.await()?.let { put(Metric.BMR, it) }
            bp.await()?.let { list ->
                put(Metric.BP_SYSTOLIC, list.dailyAverage({ it.time }) { it.systolic.inMillimetersOfMercury })
                put(Metric.BP_DIASTOLIC, list.dailyAverage({ it.time }) { it.diastolic.inMillimetersOfMercury })
            }
        }.filterValues { it.isNotEmpty() }
        val glucoseReadings = glucose.await().orEmpty()
        val glucoseDays = glucoseReadings.groupBy { it.time.atZone(zone).toLocalDate() }
            .mapValues { (_, v) -> glucoseDay(v.map { it.level.inMilligramsPerDeciliter }) }
        val fasting = glucoseReadings.filter { it.relationToMeal == BloodGlucoseRecord.RELATION_TO_MEAL_FASTING }
            .dailyAverage({ it.time }) { it.level.inMilligramsPerDeciliter }
        val allSeries = series + buildMap {
            if (glucoseDays.isNotEmpty()) put(Metric.GLUCOSE, glucoseDays.mapValues { it.value.avg })
            if (fasting.isNotEmpty()) put(Metric.FASTING_GLUCOSE, fasting)
            val tir = glucoseDays.mapNotNull { (d, g) -> g.inRangePct?.let { d to it } }.toMap()
            if (tir.isNotEmpty()) put(Metric.GLUCOSE_TIR, tir)
        }

        android.util.Log.i("Pulse", "Read $first..$today${only?.let { " (${it.size} new types)" } ?: ""} in ${android.os.SystemClock.elapsedRealtime() - t0} ms")
        History(
            first = first,
            last = today,
            series = allSeries,
            nights = nightMap,
            workouts = workouts.await().orEmpty(),
            glucose = glucoseDays,
            dataThrough = through.await(),
            heightCm = height.await(),
        )
    }

    /** Timestamp of the newest heart rate sample, i.e. how fresh the tracker's last sync is. */
    private suspend fun latestReading(): Instant? {
        val now = Instant.now()
        val newest = client.readRecords(
            ReadRecordsRequest(
                HeartRateRecord::class,
                TimeRangeFilter.between(now.minus(Duration.ofDays(2)), now),
                ascendingOrder = false,
                pageSize = 1,
            )
        ).records.firstOrNull()
        return newest?.samples?.maxOfOrNull { it.time } ?: newest?.endTime
    }

    /** A token that marks "now" in Health Connect's change log, for the record types we can read. */
    suspend fun changesToken(): String? {
        val granted = grantedPermissions()
        val all = if (skinTempAvailable) RECORD_TYPES + SkinTemperatureRecord::class else RECORD_TYPES
        val types = all.filter { HealthPermission.getReadPermission(it) in granted }.toSet()
        if (types.isEmpty()) return null
        return safe { client.getChangesToken(ChangesTokenRequest(types)) }
    }

    /**
     * Asks Health Connect what changed since [token]. This is a cheap call: when nothing changed we skip
     * re-reading entirely, and otherwise we only re-read from the oldest day that was touched.
     */
    suspend fun changesSince(token: String): Changes {
        var next = token
        var earliest: LocalDate? = null
        var deleted = false
        var any = false
        do {
            val res = safe { client.getChanges(next) } ?: return Changes.Expired
            if (res.changesTokenExpired) return Changes.Expired
            for (c in res.changes) {
                any = true
                when (c) {
                    is UpsertionChange -> {
                        val d = recordDay(c.record)
                        if (d != null && (earliest == null || d.isBefore(earliest))) earliest = d
                    }
                    is DeletionChange -> deleted = true
                }
            }
            next = res.nextChangesToken
        } while (res.hasMore)
        if (!any) return Changes.None(next)
        val today = LocalDate.now(zone)
        // Deletions only carry an id, so re-read the past week to be safe. Sleep is keyed by wake-up day.
        var from = earliest ?: today
        if (deleted) from = minOf(from, today.minusDays(7))
        return Changes.Since(minOf(from, today.minusDays(1)), next)
    }

    private fun recordDay(r: Record): LocalDate? = when (r) {
        is SleepSessionRecord -> r.endTime
        is StepsRecord -> r.startTime
        is DistanceRecord -> r.startTime
        is ActiveCaloriesBurnedRecord -> r.startTime
        is ExerciseSessionRecord -> r.startTime
        is HeartRateRecord -> r.startTime
        is RestingHeartRateRecord -> r.time
        is HeartRateVariabilityRmssdRecord -> r.time
        is WeightRecord -> r.time
        is OxygenSaturationRecord -> r.time
        is Vo2MaxRecord -> r.time
        is HeightRecord -> r.time
        is RespiratoryRateRecord -> r.time
        is SkinTemperatureRecord -> r.startTime
        is BloodPressureRecord -> r.time
        is BloodGlucoseRecord -> r.time
        is BodyFatRecord -> r.time
        is LeanBodyMassRecord -> r.time
        is TotalCaloriesBurnedRecord -> r.startTime
        is BasalMetabolicRateRecord -> r.time
        else -> null
    }?.atZone(zone)?.toLocalDate()

    sealed interface Changes {
        data object Expired : Changes
        data class None(val token: String) : Changes
        data class Since(val first: LocalDate, val token: String) : Changes
    }

    /** Heart rate detail for a single day, bucketed into 30 minute slots. */
    suspend fun loadDayDetail(date: LocalDate): DayDetail {
        val granted = grantedPermissions()
        val start = date.atStartOfDay(zone).toInstant()
        val end = minOf(date.plusDays(1).atStartOfDay(zone).toInstant(), Instant.now())
        if (HealthPermission.getReadPermission(HeartRateRecord::class) !in granted || !end.isAfter(start)) {
            return DayDetail(date, emptyList(), null, null, null)
        }
        val range = TimeRangeFilter.between(start, end)
        val agg = safe {
            client.aggregate(
                AggregateRequest(setOf(HeartRateRecord.BPM_AVG, HeartRateRecord.BPM_MIN, HeartRateRecord.BPM_MAX), range)
            )
        }
        val hourly = safe {
            readAll(HeartRateRecord::class, range)
                .flatMap { it.samples }
                .groupBy { Duration.between(start, it.time).toMinutes() / 30 }
                .toSortedMap()
                .map { (slot, samples) -> (slot / 2f) to samples.map { it.beatsPerMinute }.average().toFloat() }
        }
        return DayDetail(
            date = date,
            hourlyHr = hourly.orEmpty(),
            hrMin = agg?.get(HeartRateRecord.BPM_MIN),
            hrMax = agg?.get(HeartRateRecord.BPM_MAX),
            hrAvg = agg?.get(HeartRateRecord.BPM_AVG),
        )
    }

    /** Day-by-day aggregates for several metrics at once, in 60-day requests. */
    private suspend fun dailyGroups(
        metrics: Set<AggregateMetric<*>>,
        first: LocalDate,
        last: LocalDate,
    ): List<AggregationResultGroupedByPeriod> {
        val out = mutableListOf<AggregationResultGroupedByPeriod>()
        var chunkStart = first
        while (!chunkStart.isAfter(last)) {
            val chunkEnd = minOf(chunkStart.plusDays(59), last)
            // One failed chunk only loses those days, not the whole history.
            safe {
                out += client.aggregateGroupByPeriod(
                    AggregateGroupByPeriodRequest(
                        metrics = metrics,
                        // Stop at "now" for today, so nothing is counted for hours still to come.
                        timeRangeFilter = TimeRangeFilter.between(
                            chunkStart.atStartOfDay(), minOf(chunkEnd.plusDays(1).atStartOfDay(), LocalDateTime.now(zone)),
                        ),
                        timeRangeSlicer = Period.ofDays(1),
                    )
                )
            }
            chunkStart = chunkEnd.plusDays(1)
        }
        return out
    }

    private fun <T : Any> List<AggregationResultGroupedByPeriod>.series(metric: AggregateMetric<T>, map: (T) -> Double) =
        mapNotNull { g -> g.result[metric]?.let { g.startTime.toLocalDate() to map(it) } }.toMap()

    /**
     * Turns raw sleep sessions into one night per wake-up day.
     *
     * 1. Duplicates: when two sources (say a watch and a phone app) record the same sleep, sessions
     *    overlap. The longest one wins and anything overlapping it is dropped, so time isn't counted twice.
     * 2. Split nights: sessions within 90 minutes of each other are chained into one sleep, even across
     *    midnight (21:30-23:40 then 00:30-06:30), with the gaps counted as awake.
     * 3. The longest sleep that ends on a day is that day's night; other sleeps ending that day are naps.
     */
    private fun buildNights(sessions: List<SleepSessionRecord>): Map<LocalDate, SleepNight> {
        val kept = mutableListOf<SleepSessionRecord>()
        for (s in sessions.sortedByDescending { Duration.between(it.startTime, it.endTime) }) {
            if (kept.none { it.startTime.isBefore(s.endTime) && s.startTime.isBefore(it.endTime) }) kept += s
        }
        val gap = Duration.ofMinutes(90)
        val chains = mutableListOf<MutableList<SleepSessionRecord>>()
        for (s in kept.sortedBy { it.startTime }) {
            val last = chains.lastOrNull()
            if (last != null && !s.startTime.isAfter(last.last().endTime.plus(gap))) last += s else chains += mutableListOf(s)
        }
        val sleeps = chains.map { joined(it) }
        return sleeps.groupBy { it.wakeDate }.mapValues { (_, day) ->
            val night = day.maxBy { it.asleepMin + it.awakeMin }
            night.copy(napMin = day.filter { it !== night }.sumOf { it.asleepMin })
        }
    }

    /** One continuous sleep from sessions already sorted by start time and free of overlaps. */
    private fun joined(chain: List<SleepSessionRecord>): SleepNight {
        val parts = chain.map { segment(it) }
        val gaps = parts.zipWithNext().mapNotNull { (a, b) ->
            if (b.start.isAfter(a.end)) SleepStageSpan(SleepStage.AWAKE, a.end, b.start) else null
        }
        val gapMin = gaps.sumOf { Duration.between(it.start, it.end).toMinutes() }
        val last = parts.last()
        return SleepNight(
            wakeDate = last.wakeDate,
            start = parts.first().start,
            end = last.end,
            stages = (parts.flatMap { it.stages } + gaps).sortedBy { it.start },
            hasStages = parts.any { it.hasStages },
            asleepMin = parts.sumOf { it.asleepMin },
            awakeMin = parts.sumOf { it.awakeMin } + gapMin,
            deepMin = parts.sumOf { it.deepMin },
            remMin = parts.sumOf { it.remMin },
            lightMin = parts.sumOf { it.lightMin },
        )
    }

    private fun segment(s: SleepSessionRecord): SleepNight {
        val spans = s.stages.mapNotNull { st ->
            val stage = when (st.stage) {
                SleepSessionRecord.STAGE_TYPE_AWAKE,
                SleepSessionRecord.STAGE_TYPE_AWAKE_IN_BED,
                SleepSessionRecord.STAGE_TYPE_OUT_OF_BED -> SleepStage.AWAKE
                SleepSessionRecord.STAGE_TYPE_REM -> SleepStage.REM
                SleepSessionRecord.STAGE_TYPE_DEEP -> SleepStage.DEEP
                SleepSessionRecord.STAGE_TYPE_LIGHT,
                SleepSessionRecord.STAGE_TYPE_SLEEPING -> SleepStage.LIGHT
                else -> null
            }
            stage?.let { SleepStageSpan(it, st.startTime, st.endTime) }
        }.sortedBy { it.start }
        fun minutes(stage: SleepStage) =
            spans.filter { it.stage == stage }.sumOf { Duration.between(it.start, it.end).toMinutes() }
        val hasStages = spans.isNotEmpty()
        val total = Duration.between(s.startTime, s.endTime).toMinutes()
        val awake = minutes(SleepStage.AWAKE)
        return SleepNight(
            wakeDate = s.endTime.atZone(zone).toLocalDate(),
            start = s.startTime,
            end = s.endTime,
            stages = spans.ifEmpty { listOf(SleepStageSpan(SleepStage.LIGHT, s.startTime, s.endTime)) },
            hasStages = hasStages,
            asleepMin = if (hasStages) total - awake else total,
            awakeMin = awake,
            deepMin = minutes(SleepStage.DEEP),
            remMin = minutes(SleepStage.REM),
            lightMin = if (hasStages) minutes(SleepStage.LIGHT) else total,
        )
    }

    private fun <T> List<T>.dailyAverage(time: (T) -> Instant, value: (T) -> Double): Map<LocalDate, Double> =
        groupBy { time(it).atZone(zone).toLocalDate() }.mapValues { (_, v) -> v.map(value).average() }

    private fun glucoseDay(values: List<Double>): GlucoseDay {
        val mean = values.average()
        val sd = sqrt(values.sumOf { (it - mean) * (it - mean) } / values.size)
        // A CGM writes a reading every 1-15 minutes; finger pricks are too sparse for time in range.
        val cgm = values.size >= 24
        return GlucoseDay(
            avg = mean,
            min = values.min(),
            max = values.max(),
            cvPct = if (values.size >= 3 && mean > 0) sd / mean * 100 else null,
            inRangePct = if (cgm) values.count { it in 70.0..180.0 } * 100.0 / values.size else null,
            readings = values.size,
            lowPct = if (cgm) values.count { it < 70.0 } * 100.0 / values.size else null,
            highPct = if (cgm) values.count { it > 180.0 } * 100.0 / values.size else null,
        )
    }

    private suspend fun <T : Record> readAll(type: KClass<T>, range: TimeRangeFilter): List<T> {
        val out = mutableListOf<T>()
        var token: String? = null
        do {
            // 5000 is the largest page Health Connect allows; fewer round trips for dense data like SpO2.
            val response = client.readRecords(ReadRecordsRequest(type, range, pageSize = 5000, pageToken = token))
            out += response.records
            token = response.pageToken
        } while (token != null)
        return out
    }

    private inline fun <T> safe(block: () -> T): T? = try {
        block()
    } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        android.util.Log.w("Pulse", "Health Connect read failed", e)
        null
    }

    companion object {
        const val PROVIDER_PACKAGE = "com.google.android.apps.healthdata"

        private val RECORD_TYPES = listOf(
            StepsRecord::class, DistanceRecord::class, ActiveCaloriesBurnedRecord::class, ExerciseSessionRecord::class,
            HeartRateRecord::class, RestingHeartRateRecord::class, HeartRateVariabilityRmssdRecord::class,
            SleepSessionRecord::class, WeightRecord::class, OxygenSaturationRecord::class,
            Vo2MaxRecord::class, HeightRecord::class,
            RespiratoryRateRecord::class, BloodPressureRecord::class, BloodGlucoseRecord::class,
            BodyFatRecord::class, LeanBodyMassRecord::class, TotalCaloriesBurnedRecord::class,
            BasalMetabolicRateRecord::class,
        )

        val HEART_RATE_PERMISSION = HealthPermission.getReadPermission(HeartRateRecord::class)
        val TOTAL_ENERGY_PERMISSION = HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class)

        /** Types that take ~20 s for a year of data. A fresh install reads them after everything else. */
        val SLOW_TYPES = setOf(
            HealthPermission.getReadPermission(HeartRateRecord::class),
            HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class),
        )

        /** Short names for the data types added in 1.1, for the "new data" banner. */
        val NEW_TYPE_LABELS: Map<String, String> = mapOf(
            HealthPermission.getReadPermission(OxygenSaturationRecord::class) to "blood oxygen",
            HealthPermission.getReadPermission(RespiratoryRateRecord::class) to "breathing rate",
            HealthPermission.getReadPermission(SkinTemperatureRecord::class) to "skin temperature",
            HealthPermission.getReadPermission(BloodPressureRecord::class) to "blood pressure",
            HealthPermission.getReadPermission(BodyFatRecord::class) to "body fat",
            HealthPermission.getReadPermission(LeanBodyMassRecord::class) to "lean mass",
            HealthPermission.getReadPermission(BloodGlucoseRecord::class) to "glucose",
            HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class) to "total energy",
            HealthPermission.getReadPermission(BasalMetabolicRateRecord::class) to "resting energy",
        )

        /** The data types Recovery, Strain and Health Age are built on. Only these drive the "not shared" banner. */
        val CORE_PERMISSIONS = setOf(
            HealthPermission.getReadPermission(StepsRecord::class),
            HealthPermission.getReadPermission(DistanceRecord::class),
            HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class),
            HealthPermission.getReadPermission(ExerciseSessionRecord::class),
            HealthPermission.getReadPermission(HeartRateRecord::class),
            HealthPermission.getReadPermission(RestingHeartRateRecord::class),
            HealthPermission.getReadPermission(HeartRateVariabilityRmssdRecord::class),
            HealthPermission.getReadPermission(SleepSessionRecord::class),
        )

        private val PERMISSIONS = setOf(
            HealthPermission.getReadPermission(StepsRecord::class),
            HealthPermission.getReadPermission(DistanceRecord::class),
            HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class),
            HealthPermission.getReadPermission(ExerciseSessionRecord::class),
            HealthPermission.getReadPermission(HeartRateRecord::class),
            HealthPermission.getReadPermission(RestingHeartRateRecord::class),
            HealthPermission.getReadPermission(HeartRateVariabilityRmssdRecord::class),
            HealthPermission.getReadPermission(SleepSessionRecord::class),
            HealthPermission.getReadPermission(WeightRecord::class),
            HealthPermission.getReadPermission(OxygenSaturationRecord::class),
            HealthPermission.getReadPermission(Vo2MaxRecord::class),
            HealthPermission.getReadPermission(HeightRecord::class),
            HealthPermission.getReadPermission(RespiratoryRateRecord::class),
            HealthPermission.getReadPermission(BloodPressureRecord::class),
            HealthPermission.getReadPermission(BloodGlucoseRecord::class),
            HealthPermission.getReadPermission(BodyFatRecord::class),
            HealthPermission.getReadPermission(LeanBodyMassRecord::class),
            HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class),
            HealthPermission.getReadPermission(BasalMetabolicRateRecord::class),
            // Without this, Health Connect only exposes the 30 days before access was granted.
            HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY,
        )

        fun sdkStatus(context: Context) = HealthConnectClient.getSdkStatus(context, PROVIDER_PACKAGE)

        private fun kindOf(type: Int) = when (type) {
            ExerciseSessionRecord.EXERCISE_TYPE_RUNNING,
            ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL -> WorkoutKind.RUN
            ExerciseSessionRecord.EXERCISE_TYPE_WALKING -> WorkoutKind.WALK
            ExerciseSessionRecord.EXERCISE_TYPE_BIKING,
            ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY -> WorkoutKind.RIDE
            ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL,
            ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_OPEN_WATER -> WorkoutKind.SWIM
            ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING,
            ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING -> WorkoutKind.STRENGTH
            ExerciseSessionRecord.EXERCISE_TYPE_YOGA,
            ExerciseSessionRecord.EXERCISE_TYPE_PILATES -> WorkoutKind.YOGA
            ExerciseSessionRecord.EXERCISE_TYPE_HIKING -> WorkoutKind.HIKE
            ExerciseSessionRecord.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING -> WorkoutKind.HIIT
            else -> WorkoutKind.OTHER
        }
    }
}
