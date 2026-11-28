package com.shail.pulse

import android.app.Application
import android.os.SystemClock
import androidx.health.connect.client.HealthConnectClient
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.shail.pulse.data.DayDetail
import com.shail.pulse.data.Goals
import com.shail.pulse.data.HealthRepository
import com.shail.pulse.data.History
import com.shail.pulse.data.ImportRange
import com.shail.pulse.data.Profile
import com.shail.pulse.data.SampleData
import com.shail.pulse.data.Scores
import com.shail.pulse.data.Settings
import com.shail.pulse.data.SyncStore
import com.shail.pulse.data.mergedWith
import com.shail.pulse.data.plusTypes
import com.shail.pulse.data.withOlder
import com.shail.pulse.data.trimmedTo
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface UiState {
    data object Loading : UiState
    data class Unavailable(val updateRequired: Boolean) : UiState
    data object NeedsPermission : UiState
    /** The first sync failed before anything could be shown. Polling keeps retrying. */
    data object Failed : UiState
    data class Ready(val history: History, val refreshing: Boolean = false) : UiState
}

class HealthViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = HealthRepository(app)
    private val store = SyncStore(app)
    val settings = Settings(app)

    private val _state = MutableStateFlow<UiState>(UiState.Loading)
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val _selectedDate = MutableStateFlow(LocalDate.now())
    val selectedDate: StateFlow<LocalDate> = _selectedDate.asStateFlow()

    private val _dayDetail = MutableStateFlow<DayDetail?>(null)
    val dayDetail: StateFlow<DayDetail?> = _dayDetail.asStateFlow()

    val goals: StateFlow<Goals> = settings.goals
    val profile: StateFlow<Profile> = settings.profile

    private val _scoringProfile = MutableStateFlow(settings.profile.value)
    /** The profile scores are built with: in sample mode without real details, the sample person's. */
    val scoringProfile: StateFlow<Profile> = _scoringProfile.asStateFlow()

    private val _missingPermissions = MutableStateFlow<Set<String>>(emptySet())
    val missingPermissions: StateFlow<Set<String>> = _missingPermissions.asStateFlow()

    /** When Pulse last finished reading Health Connect, and whether a sync is running right now. */
    private val _sync = MutableStateFlow(SyncStatus(store.syncedAt, syncing = false))
    val sync: StateFlow<SyncStatus> = _sync.asStateFlow()

    private val _pending = MutableStateFlow<Set<String>>(emptySet())
    /** Slow data types still being read in the background; their cards show placeholders meanwhile. */
    val pending: StateFlow<Set<String>> = _pending.asStateFlow()

    private var raw: History? = null
    private var loadJob: Job? = null
    private var detailJob: Job? = null
    private var pollJob: Job? = null

    init {
        viewModelScope.launch {
            settings.goals.collect { g -> raw?.let { publish(it, g) } }
        }
        viewModelScope.launch {
            settings.profile.drop(1).collect { raw?.let { publish(it, goals.value) } }
        }
    }

    /** Called on every resume: sync now, then keep polling cheaply while the app is in the foreground. */
    fun onResume() {
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            while (true) {
                val last = _sync.value.syncedAt
                val stale = last == null || Duration.between(last, Instant.now()) > Duration.ofMinutes(1)
                if (_state.value !is UiState.Ready || stale) refresh()
                delay(POLL_MS)
            }
        }
    }

    fun onPause() {
        pollJob?.cancel()
    }

    /**
     * [user] is true for pull-to-refresh, which shows the big spinner. [force] skips the change log
     * and re-reads the whole import range (used after permissions or the import range change).
     */
    fun refresh(user: Boolean = false, force: Boolean = false) {
        // A sync already running will pick up everything; restarting it would throw its work away.
        // The header's sync chip is already spinning, so the pull-to-refresh spinner isn't held open.
        if (loadJob?.isActive == true && !force) return
        val start = settings.import.value.start(LocalDate.now())
        if (settings.sampleMode) {
            _missingPermissions.value = emptySet()
            run(user) { SampleData.history(start).also { show(it) } }
            return
        }
        when (HealthRepository.sdkStatus(getApplication())) {
            HealthConnectClient.SDK_AVAILABLE -> Unit
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> {
                _state.value = UiState.Unavailable(updateRequired = true); return
            }
            else -> {
                _state.value = UiState.Unavailable(updateRequired = false); return
            }
        }
        run(user) {
            val granted = repo.grantedPermissions()
            _missingPermissions.value = repo.permissions - granted
            android.util.Log.i("Pulse", "Health Connect access: ${granted.intersect(repo.permissions).size} of ${repo.permissions.size} types")
            if (granted.intersect(repo.permissions).isEmpty()) {
                _state.value = UiState.NeedsPermission
                return@run
            }
            // Just connected: swap onboarding for the loading screen while the first read runs.
            if (_state.value == UiState.NeedsPermission) _state.value = UiState.Loading
            // Paint the cached copy straight away; the sync below then only fills in what changed.
            // Any cache is usable: extra older days are trimmed, missing ones are read below.
            if (raw == null) store.read()?.takeIf { !it.isSample }?.let { show(it.trimmedTo(start)) }

            val today = LocalDate.now()
            val t0 = SystemClock.elapsedRealtime()
            val allowed = granted.intersect(repo.permissions)
            val cached = raw?.takeIf { !it.isSample && !force }
            val token = store.changesToken
            if (cached == null || token == null) {
                fullLoad(start, allowed)
            } else {
                // The full history is read once. From then on only new or edited data is read: the change
                // log says which days changed, newly allowed types are fetched on their own, and a grown
                // import range only reads the extra older days.
                val newToken = repo.changesToken() ?: token
                var h: History = cached
                when (val change = repo.changesSince(token)) {
                    is HealthRepository.Changes.None ->
                        // Nothing changed, but a new day may have started since the last read.
                        if (h.last.isBefore(today)) h = h.mergedWith(repo.loadSince(h.last))
                    is HealthRepository.Changes.Since -> h = h.mergedWith(repo.loadSince(minOf(change.first, h.last)))
                    // The log only lives ~30 days; re-read from just before the last successful sync.
                    HealthRepository.Changes.Expired -> {
                        val lastSync = store.syncedAt?.atZone(java.time.ZoneId.systemDefault())?.toLocalDate() ?: start
                        h = h.mergedWith(repo.loadSince(maxOf(start, minOf(lastSync.minusDays(1), h.last))))
                    }
                }
                // Newly allowed (or not yet finished) types: one at a time, each shown as soon as it's in.
                val added = allowed - store.syncedTypes
                val quickTypes = added - HealthRepository.SLOW_TYPES
                if (quickTypes.isNotEmpty()) h = h.plusTypes(repo.loadSince(h.first, only = quickTypes))
                val slowAdded = added.intersect(HealthRepository.SLOW_TYPES)
                _pending.value = slowAdded
                try {
                    for (type in slowAdded) {
                        show(h)
                        h = h.plusTypes(repo.loadSince(h.first, only = setOf(type)))
                        _pending.value = _pending.value - type
                    }
                } finally {
                    _pending.value = emptySet()
                }
                if (h.first.isAfter(start)) h = h.withOlder(repo.loadSince(start, until = h.first.minusDays(1)))
                h = h.trimmedTo(start)
                if (h !== cached) {
                    show(h)
                    store.write(h)
                }
                store.changesToken = newToken
                store.syncedTypes = allowed
                android.util.Log.i("Pulse", "Synced in ${SystemClock.elapsedRealtime() - t0} ms")
            }
            if (_selectedDate.value == today) loadDetail(today, force = true)
        }
    }

    /**
     * The one-time full read, in stages so the screen is never stuck waiting on the slow parts:
     *  1. the last week (minus heart rate averages), enough for today's scores, shown in a few seconds;
     *  2. the rest of the import range, merged in behind it;
     *  3. the slow reads, average heart rate and total energy (~20 s each for a year), filled in last.
     * The cache is saved after stage 2 with those types marked as not yet read, so if the app closes
     * before stage 3 finishes the next sync picks them up on its own.
     */
    private suspend fun fullLoad(start: LocalDate, allowed: Set<String>) {
        val t0 = SystemClock.elapsedRealtime()
        // Take the token first so anything written while we read is caught next time.
        val newToken = repo.changesToken()
        val slow = HealthRepository.SLOW_TYPES.intersect(allowed)
        val today = LocalDate.now()
        val recentFrom = maxOf(start, today.minusDays(RECENT_DAYS - 1))
        var h = repo.loadSince(recentFrom, skip = slow)
        show(h)
        android.util.Log.i("Pulse", "First screen after ${SystemClock.elapsedRealtime() - t0} ms")
        if (start.isBefore(recentFrom)) {
            h = h.withOlder(repo.loadSince(start, until = recentFrom.minusDays(1), skip = slow))
            show(h)
        }
        store.write(h)
        store.changesToken = newToken
        store.syncedTypes = allowed - slow
        android.util.Log.i("Pulse", "History from $start ready after ${SystemClock.elapsedRealtime() - t0} ms")
        // One at a time, each shown as soon as it's in, rather than waiting for the slowest.
        var done = allowed - slow
        _pending.value = slow
        try {
            for (type in slow) {
                h = h.plusTypes(repo.loadSince(start, only = setOf(type)))
                _pending.value = _pending.value - type
                show(h)
                store.write(h)
                done = done + type
                store.syncedTypes = done
            }
        } finally {
            _pending.value = emptySet()
        }
        android.util.Log.i("Pulse", "Full history from $start loaded in ${SystemClock.elapsedRealtime() - t0} ms")
    }

    /** Bumped for every sync, so a cancelled sync's cleanup can't clear the flags of the one replacing it. */
    private var generation = 0

    private fun run(user: Boolean, block: suspend () -> Unit) {
        loadJob?.cancel()
        val gen = ++generation
        loadJob = viewModelScope.launch {
            val current = _state.value
            if (user && current is UiState.Ready) _state.value = current.copy(refreshing = true)
            _sync.value = _sync.value.copy(syncing = true)
            try {
                block()
                val now = Instant.now()
                store.syncedAt = now
                _sync.value = SyncStatus(now, syncing = false)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                // A Health Connect hiccup must never crash the app; the next poll tries again.
                android.util.Log.w("Pulse", "Sync failed", e)
                if (_state.value == UiState.Loading) _state.value = UiState.Failed
            } finally {
                if (gen == generation) {
                    _sync.value = _sync.value.copy(syncing = false)
                    (_state.value as? UiState.Ready)?.let { if (it.refreshing) _state.value = it.copy(refreshing = false) }
                }
            }
        }
    }

    private suspend fun show(history: History) {
        val previous = raw
        raw = history
        val sel = _selectedDate.value
        // Follow "today" across midnight if the user was looking at the latest day.
        val followLatest = previous != null && sel == previous.last && history.last.isAfter(sel)
        val moved = followLatest || sel.isAfter(history.last) || sel.isBefore(history.first)
        if (moved) _selectedDate.value = history.last
        publish(history, goals.value)
        if (previous == null || moved) loadDetail(_selectedDate.value)
    }

    private suspend fun publish(h: History, g: Goals) {
        val p = settings.profile.value.let { if (h.isSample && !it.complete) SampleData.profile else it }
        _scoringProfile.value = p
        val scored = withContext(Dispatchers.Default) { Scores.apply(h, g, p) }
        // Only a pull-to-refresh shows the big spinner; background syncs just spin the sync chip.
        _state.value = UiState.Ready(scored, refreshing = (_state.value as? UiState.Ready)?.refreshing == true)
    }

    fun selectDate(date: LocalDate) {
        val h = raw ?: return
        val d = date.coerceIn(h.first, h.last)
        if (d == _selectedDate.value) return
        _selectedDate.value = d
        loadDetail(d)
    }

    private fun loadDetail(date: LocalDate, force: Boolean = false) {
        detailJob?.cancel()
        if (_dayDetail.value?.date != date) _dayDetail.value = null
        else if (!force && _dayDetail.value != null) return
        detailJob = viewModelScope.launch {
            _dayDetail.value = if (raw?.isSample == true) SampleData.dayDetail(date) else repo.loadDayDetail(date)
        }
    }

    fun updateGoals(transform: (Goals) -> Goals) = settings.update(transform)

    fun updateProfile(transform: (Profile) -> Profile) = settings.updateProfile(transform)

    val import: StateFlow<ImportRange> = settings.import

    /**
     * A shorter range just trims what's loaded. A longer one keeps the current data on screen while it
     * re-reads from the new start, with the pull-to-refresh spinner showing progress.
     */
    fun setImportRange(r: ImportRange) {
        if (r == settings.import.value) return
        settings.updateImport(r)
        val start = r.start(LocalDate.now())
        val h = raw
        // Before Health Connect is connected (onboarding) there is nothing loaded yet.
        if (h == null || _state.value !is UiState.Ready) {
            store.clear()
            return
        }
        if (!h.first.isAfter(start)) {
            loadJob?.cancel()
            viewModelScope.launch {
                val trimmed = h.trimmedTo(start)
                show(trimmed)
                if (!trimmed.isSample) store.write(trimmed)
            }
        } else {
            // Only the extra older days are read; everything already loaded stays.
            refresh(user = true)
        }
    }

    /** Pulse was just connected for the first time, so there's nothing "new" to announce. */
    fun onFirstConnect() {
        if (_state.value == UiState.NeedsPermission) settings.markNewTypesSeen()
    }

    val labsInMmol: StateFlow<Boolean> = settings.labsInMmol

    /** Health Connect permissions Pulse requests on this device. */
    val permissions: Set<String> get() = repo.permissions

    fun setSampleMode(enabled: Boolean) {
        settings.sampleMode = enabled
        raw = null
        _state.value = UiState.Loading
        _selectedDate.value = LocalDate.now()
        refresh(force = true)
    }

    private companion object {
        const val POLL_MS = 2 * 60_000L
        /** Days read first on a fresh install, before the rest of the history. */
        const val RECENT_DAYS = 7L
    }
}

data class SyncStatus(val syncedAt: Instant?, val syncing: Boolean)
