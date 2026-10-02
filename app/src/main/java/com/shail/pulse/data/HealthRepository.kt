package com.shail.pulse.data

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.aggregate.AggregateMetric
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.changes.DeletionChange
import androidx.health.connect.client.changes.UpsertionChange
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeightRecord
import androidx.health.connect.client.records.Vo2MaxRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ChangesTokenRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.Period
import java.time.ZoneId
import kotlin.reflect.KClass

class HealthRepository(context: Context) {

    private val client by lazy { HealthConnectClient.getOrCreate(context) }
    private val zone: ZoneId get() = ZoneId.systemDefault()

    suspend fun grantedPermissions(): Set<String> =
        client.permissionController.getGrantedPermissions()

    /** Loads [days] of daily history ending today. Scores are filled in later by [Scores]. */
    suspend fun loadHistory(days: Long = 365): History = loadSince(LocalDate.now(zone).minusDays(days - 1))

    /** Loads daily history from [first] through today. */
    suspend fun loadSince(first: LocalDate): History = coroutineScope {
        val granted = grantedPermissions()
        fun has(type: KClass<out Record>) = HealthPermission.getReadPermission(type) in granted

        val today = LocalDate.now(zone)
        val from = first.atStartOfDay(zone).toInstant()
        val now = Instant.now()
        val range = TimeRangeFilter.between(from, now)

        val steps = async {
            if (has(StepsRecord::class)) safe { daily(StepsRecord.COUNT_TOTAL, first, today) { it.toDouble() } } else null
        }
        val distance = async {
            if (has(DistanceRecord::class)) safe { daily(DistanceRecord.DISTANCE_TOTAL, first, today) { it.inKilometers } } else null
        }
        val kcal = async {
            if (has(ActiveCaloriesBurnedRecord::class)) safe {
                daily(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL, first, today) { it.inKilocalories }
            } else null
        }
        val exercise = async {
            if (has(ExerciseSessionRecord::class)) safe {
                daily(ExerciseSessionRecord.EXERCISE_DURATION_TOTAL, first, today) { it.toMinutes().toDouble() }
            } else null
        }
        val avgHr = async {
            if (has(HeartRateRecord::class)) safe { daily(HeartRateRecord.BPM_AVG, first, today) { it.toDouble() } } else null
        }
        val resting = async {
            if (has(RestingHeartRateRecord::class)) safe {
                readAll(RestingHeartRateRecord::class, range)
                    .groupBy { it.time.atZone(zone).toLocalDate() }
                    .mapValues { (_, v) -> v.map { it.beatsPerMinute }.average() }
            } else null
        }
        val hrv = async {
            if (has(HeartRateVariabilityRmssdRecord::class)) safe {
                readAll(HeartRateVariabilityRmssdRecord::class, range)
                    .groupBy { it.time.atZone(zone).toLocalDate() }
                    .mapValues { (_, v) -> v.map { it.heartRateVariabilityMillis }.average() }
            } else null
        }
        val weight = async {
            if (has(WeightRecord::class)) safe {
                readAll(WeightRecord::class, range)
                    .sortedBy { it.time }
                    .associate { it.time.atZone(zone).toLocalDate() to it.weight.inKilograms }
            } else null
        }
        val nights = async {
            if (has(SleepSessionRecord::class)) safe {
                // Start a day early so the first night (which began the evening before) is complete.
                readAll(SleepSessionRecord::class, TimeRangeFilter.between(from.minus(Duration.ofDays(1)), now))
                    .groupBy { it.endTime.atZone(zone).toLocalDate() }
                    .mapValues { (date, sessions) -> toNight(date, sessions.maxBy { Duration.between(it.startTime, it.endTime) }) }
            } else null
        }
        val workouts = async {
            if (has(ExerciseSessionRecord::class)) safe {
                readAll(ExerciseSessionRecord::class, range)
                    .sortedByDescending { it.startTime }
                    .map {
                        val kind = kindOf(it.exerciseType)
                        Workout(it.title ?: kind.label, kind, it.startTime, it.endTime)
                    }
            } else null
        }
        val spo2 = async {
            if (has(OxygenSaturationRecord::class)) safe {
                readAll(OxygenSaturationRecord::class, TimeRangeFilter.between(now.minus(Duration.ofDays(14)), now))
                    .maxByOrNull { it.time }?.percentage?.value
            } else null
        }
        val vo2 = async {
            if (has(Vo2MaxRecord::class)) safe {
                readAll(Vo2MaxRecord::class, range)
                    .groupBy { it.time.atZone(zone).toLocalDate() }
                    .mapValues { (_, v) -> v.map { it.vo2MillilitersPerMinuteKilogram }.average() }
            } else null
        }
        val height = async {
            if (has(HeightRecord::class)) safe {
                // Height rarely changes, so look back further than the history window.
                readAll(HeightRecord::class, TimeRangeFilter.between(now.minus(Duration.ofDays(3 * 365)), now))
                    .maxByOrNull { it.time }?.height?.inMeters?.times(100)
            } else null
        }
        val through = async { if (has(HeartRateRecord::class)) safe { latestReading() } else null }

        val nightMap = nights.await().orEmpty()
        val series = buildMap {
            steps.await()?.let { put(Metric.STEPS, it) }
            distance.await()?.let { put(Metric.DISTANCE, it) }
            kcal.await()?.let { put(Metric.ACTIVE_KCAL, it) }
            exercise.await()?.let { put(Metric.EXERCISE, it) }
            avgHr.await()?.let { put(Metric.AVG_HR, it) }
            resting.await()?.let { put(Metric.RESTING_HR, it) }
            hrv.await()?.let { put(Metric.HRV, it) }
            weight.await()?.let { put(Metric.WEIGHT, it) }
            vo2.await()?.let { put(Metric.VO2_MAX, it) }
            if (nightMap.isNotEmpty()) put(Metric.SLEEP, nightMap.mapValues { it.value.asleepMin / 60.0 })
        }

        History(
            first = first,
            last = today,
            series = series,
            nights = nightMap,
            workouts = workouts.await().orEmpty(),
            spo2Latest = spo2.await(),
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
        val types = RECORD_TYPES.filter { HealthPermission.getReadPermission(it) in granted }.toSet()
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

    private suspend fun <T : Any> daily(
        metric: AggregateMetric<T>,
        first: LocalDate,
        last: LocalDate,
        map: (T) -> Double,
    ): Map<LocalDate, Double> {
        val out = mutableMapOf<LocalDate, Double>()
        var chunkStart = first
        while (!chunkStart.isAfter(last)) {
            val chunkEnd = minOf(chunkStart.plusDays(59), last)
            client.aggregateGroupByPeriod(
                AggregateGroupByPeriodRequest(
                    metrics = setOf(metric),
                    timeRangeFilter = TimeRangeFilter.between(
                        chunkStart.atStartOfDay(), chunkEnd.plusDays(1).atStartOfDay(),
                    ),
                    timeRangeSlicer = Period.ofDays(1),
                )
            ).forEach { g -> g.result[metric]?.let { out[g.startTime.toLocalDate()] = map(it) } }
            chunkStart = chunkEnd.plusDays(1)
        }
        return out
    }

    private fun toNight(date: LocalDate, s: SleepSessionRecord): SleepNight {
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
            wakeDate = date,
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

    private suspend fun <T : Record> readAll(type: KClass<T>, range: TimeRangeFilter): List<T> {
        val out = mutableListOf<T>()
        var token: String? = null
        do {
            val response = client.readRecords(ReadRecordsRequest(type, range, pageToken = token))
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
        )

        val PERMISSIONS = setOf(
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
