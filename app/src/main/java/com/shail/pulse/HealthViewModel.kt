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
import com.shail.pulse.data.SampleData
import com.shail.pulse.data.Scores
import com.shail.pulse.data.Profile
import com.shail.pulse.data.Settings
import com.shail.pulse.data.SyncStore
import com.shail.pulse.data.mergedWith
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

sealed interface UiState {
    data object Loading : UiState
    data class Unavailable(val updateRequired: Boolean) : UiState
    data object NeedsPermission : UiState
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

    private val _missingPermissions = MutableStateFlow<Set<String>>(emptySet())
    val missingPermissions: StateFlow<Set<String>> = _missingPermissions.asStateFlow()

    /** When Pulse last finished reading Health Connect, and whether a sync is running right now. */
    private val _sync = MutableStateFlow(SyncStatus(store.syncedAt, syncing = false))
    val sync: StateFlow<SyncStatus> = _sync.asStateFlow()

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
     * and re-reads the whole year (used after permissions change).
     */
    fun refresh(user: Boolean = false, force: Boolean = false) {
        if (loadJob?.isActive == true && !user && !force) return
        if (settings.sampleMode) {
            _missingPermissions.value = emptySet()
            run(user) { SampleData.history().also { show(it) } }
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
            val granted = runCatching { repo.grantedPermissions() }
                .onFailure { android.util.Log.w("Pulse", "Could not read granted permissions", it) }
                .getOrDefault(emptySet())
            _missingPermissions.value = HealthRepository.PERMISSIONS - granted
            if (granted.intersect(HealthRepository.PERMISSIONS).isEmpty()) {
                _state.value = UiState.NeedsPermission
                return@run
            }
            // Paint the cached copy straight away; the sync below then only fills in what changed.
            if (raw == null) store.read()?.takeIf { !it.isSample }?.let { show(it) }

            val today = LocalDate.now()
            val token = store.changesToken
            val cached = raw
            val canIncrement = !force && cached != null && token != null && store.fullLoadDay == today
            val change = if (canIncrement) repo.changesSince(token!!) else HealthRepository.Changes.Expired
            val t0 = SystemClock.elapsedRealtime()
            when (change) {
                is HealthRepository.Changes.None -> {
                    store.changesToken = change.token
                    android.util.Log.i("Pulse", "No changes since last sync")
                }
                is HealthRepository.Changes.Since -> {
                    val merged = cached!!.mergedWith(repo.loadSince(change.first))
                    show(merged)
                    store.write(merged)
                    store.changesToken = change.token
                    android.util.Log.i("Pulse", "Synced from ${change.first} in ${SystemClock.elapsedRealtime() - t0} ms")
                }
                HealthRepository.Changes.Expired -> {
                    // Take the token first so anything written while we read is caught next time.
                    val newToken = repo.changesToken()
                    if (cached == null) show(repo.loadHistory(days = 40))
                    val full = repo.loadHistory()
                    show(full)
                    store.write(full)
                    store.changesToken = newToken
                    store.fullLoadDay = today
                    android.util.Log.i("Pulse", "Full history loaded in ${SystemClock.elapsedRealtime() - t0} ms")
                }
            }
            if (_selectedDate.value == today) loadDetail(today, force = true)
        }
    }

    private fun run(user: Boolean, block: suspend () -> Unit) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val current = _state.value
            if (user && current is UiState.Ready) _state.value = current.copy(refreshing = true)
            _sync.value = _sync.value.copy(syncing = true)
            try {
                block()
                val now = Instant.now()
                store.syncedAt = now
                _sync.value = SyncStatus(now, syncing = false)
            } finally {
                _sync.value = _sync.value.copy(syncing = false)
                (_state.value as? UiState.Ready)?.let { if (it.refreshing) _state.value = it.copy(refreshing = false) }
            }
        }
    }

    private suspend fun show(history: History) {
        val first = raw == null
        raw = history
        if (_selectedDate.value.isAfter(history.last) || _selectedDate.value.isBefore(history.first)) {
            _selectedDate.value = history.last
        }
        publish(history, goals.value)
        if (first) loadDetail(_selectedDate.value)
    }

    private suspend fun publish(h: History, g: Goals) {
        val p = settings.profile.value.let { if (h.isSample && !it.complete) SampleData.profile else it }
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

    fun setSampleMode(enabled: Boolean) {
        settings.sampleMode = enabled
        raw = null
        _state.value = UiState.Loading
        _selectedDate.value = LocalDate.now()
        refresh(force = true)
    }

    private companion object {
        const val POLL_MS = 2 * 60_000L
    }
}

data class SyncStatus(val syncedAt: Instant?, val syncing: Boolean)
