package com.shail.pulse.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Keeps the last loaded (unscored) history on disk plus the Health Connect changes token, so the app
 * opens instantly with cached data and later syncs only re-read the days that actually changed.
 */
class SyncStore(context: Context) {
    private val file = File(context.filesDir, "history.bin")
    private val prefs = context.getSharedPreferences("pulse_sync", Context.MODE_PRIVATE)

    var changesToken: String?
        get() = prefs.getString("token", null)
        set(v) = prefs.edit().putString("token", v).apply()

    /** Day of the last full year reload; we do one per day to pick up anything the change log missed. */
    var fullLoadDay: LocalDate?
        get() = prefs.getString("full_day", null)?.let(LocalDate::parse)
        set(v) = prefs.edit().putString("full_day", v?.toString()).apply()

    var syncedAt: Instant?
        get() = prefs.getLong("synced_at", 0L).takeIf { it > 0 }?.let(Instant::ofEpochMilli)
        set(v) = prefs.edit().putLong("synced_at", v?.toEpochMilli() ?: 0L).apply()

    suspend fun read(): History? = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext null
        runCatching { ObjectInputStream(file.inputStream().buffered()).use { it.readObject() as History } }
            .onFailure { file.delete() }
            .getOrNull()
    }

    suspend fun write(h: History) = withContext(Dispatchers.IO) {
        val tmp = File(file.parentFile, "history.tmp")
        runCatching {
            ObjectOutputStream(tmp.outputStream().buffered()).use { it.writeObject(h) }
            tmp.renameTo(file)
        }.onFailure { android.util.Log.w("Pulse", "Could not cache history", it) }
    }

    fun clear() {
        file.delete()
        prefs.edit().clear().apply()
    }
}

/** Replaces every day from [recent].first onwards with the freshly read [recent] window. */
fun History.mergedWith(recent: History): History {
    val cut = recent.first
    val zone = ZoneId.systemDefault()
    fun <V> keep(m: Map<LocalDate, V>) = m.filterKeys { it.isBefore(cut) }
    val metrics = series.keys + recent.series.keys
    return copy(
        last = recent.last,
        series = metrics.associateWith { m -> keep(series[m].orEmpty()) + recent.series[m].orEmpty() },
        nights = keep(nights) + recent.nights,
        workouts = (recent.workouts + workouts.filter { it.start.atZone(zone).toLocalDate().isBefore(cut) })
            .sortedByDescending { it.start },
        rest = emptyMap(),
        spo2Latest = recent.spo2Latest ?: spo2Latest,
        dataThrough = recent.dataThrough ?: dataThrough,
        heightCm = recent.heightCm ?: heightCm,
        healthAge = emptyMap(),
    )
}
