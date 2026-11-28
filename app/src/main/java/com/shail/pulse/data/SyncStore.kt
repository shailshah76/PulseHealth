package com.shail.pulse.data

import android.content.Context
import java.io.File
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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

    /** Permissions the cached history was read with. Newly allowed types are fetched on their own. */
    var syncedTypes: Set<String>
        get() = prefs.getStringSet("types", null).orEmpty()
        set(v) = prefs.edit().putStringSet("types", v).apply()

    var syncedAt: Instant?
        get() = prefs.getLong("synced_at", 0L).takeIf { it > 0 }?.let(Instant::ofEpochMilli)
        set(v) = prefs.edit().putLong("synced_at", v?.toEpochMilli() ?: 0L).apply()

    /**
     * Java serialisation fills fields a newer class added with null, even non-null Kotlin ones, which
     * would crash later. So the file starts with [CACHE_VERSION] and an older cache is simply dropped.
     */
    suspend fun read(): History? = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext null
        runCatching {
            ObjectInputStream(file.inputStream().buffered()).use {
                if (it.readInt() != CACHE_VERSION) null else it.readObject() as History
            }
        }.getOrNull().also { if (it == null) { file.delete(); changesToken = null } }
    }

    suspend fun write(h: History) = withContext(Dispatchers.IO) {
        val tmp = File(file.parentFile, "history.tmp")
        runCatching {
            ObjectOutputStream(tmp.outputStream().buffered()).use { it.writeInt(CACHE_VERSION); it.writeObject(h) }
            if (!tmp.renameTo(file)) error("rename failed")
        }.onFailure { android.util.Log.w("Pulse", "Could not cache history", it) }
    }

    fun clear() {
        file.delete()
        prefs.edit().remove("token").remove("types").remove("full_day").apply()
    }

    private companion object {
        /** Bump whenever [History] or anything it holds changes shape. */
        const val CACHE_VERSION = 3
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
        series = metrics.associateWith { m -> keep(series[m].orEmpty()) + recent.series[m].orEmpty() }
            .filterValues { it.isNotEmpty() },
        nights = keep(nights) + recent.nights,
        workouts = (recent.workouts + workouts.filter { it.start.atZone(zone).toLocalDate().isBefore(cut) })
            .sortedByDescending { it.start },
        rest = emptyMap(),
        glucose = keep(glucose) + recent.glucose,
        dataThrough = recent.dataThrough ?: dataThrough,
        heightCm = recent.heightCm ?: heightCm,
        healthAge = emptyMap(),
    )
}

/** Drops everything before [start], for presets whose window slides forward each day. */
fun History.trimmedTo(start: LocalDate): History {
    if (!first.isBefore(start)) return this
    val zone = ZoneId.systemDefault()
    fun <V> keep(m: Map<LocalDate, V>) = m.filterKeys { !it.isBefore(start) }
    return copy(
        first = start,
        series = series.mapValues { keep(it.value) }.filterValues { it.isNotEmpty() },
        nights = keep(nights),
        workouts = workouts.filter { !it.start.atZone(zone).toLocalDate().isBefore(start) },
        rest = keep(rest),
        healthAge = keep(healthAge),
        glucose = keep(glucose),
    )
}

/** Adds data types that weren't read before (the user just allowed them), over the same days. */
fun History.plusTypes(added: History): History = copy(
    series = series + added.series,
    nights = nights + added.nights,
    workouts = (workouts + added.workouts).distinctBy { it.start to it.end }.sortedByDescending { it.start },
    glucose = glucose + added.glucose,
    dataThrough = added.dataThrough ?: dataThrough,
    heightCm = added.heightCm ?: heightCm,
    rest = emptyMap(),
    healthAge = emptyMap(),
)

/** Prepends [older] days (the import range grew further back). Newer data in this history wins. */
fun History.withOlder(older: History): History {
    val keys = series.keys + older.series.keys
    return copy(
        first = minOf(first, older.first),
        series = keys.associateWith { m -> older.series[m].orEmpty() + series[m].orEmpty() }.filterValues { it.isNotEmpty() },
        nights = older.nights + nights,
        workouts = (workouts + older.workouts).distinctBy { it.start to it.end }.sortedByDescending { it.start },
        glucose = older.glucose + glucose,
        heightCm = heightCm ?: older.heightCm,
        rest = emptyMap(),
        healthAge = emptyMap(),
    )
}
