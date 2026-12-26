package com.amarpomo.app.feature.stopwatch

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.amarpomo.app.AppContainer
import com.amarpomo.app.domain.TimeSource
import com.amarpomo.app.domain.model.ActiveStopwatch
import com.amarpomo.app.domain.model.StatsPeriod
import com.amarpomo.app.domain.model.StopwatchStatus
import com.amarpomo.app.domain.repository.ActiveStopwatchStore
import com.amarpomo.app.domain.usecase.ObserveStatsUseCase
import com.amarpomo.app.domain.usecase.SaveSessionUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Authoritative stopwatch holder.
 *
 * Elapsed time is always derived from the monotonic clock inside [ActiveStopwatch]
 * (`accumulated + elapsedRealtime - runningSince`). The 16 ms ticker only publishes
 * display snapshots; it never accumulates time itself. Every state change is persisted
 * to DataStore.
 *
 * Behavior:
 * - Toggle: Start → Pause → Resume.
 * - Reset: clears the stopwatch to Idle, discarding any unsaved run. Never saves, never
 *   emits an effect.
 * - End: finishes the current run, persists it if ≥ 1 s and emits [StopwatchEffect.SessionSaved],
 *   then clears the stopwatch to Idle.
 */
class StopwatchViewModel(
    private val store: ActiveStopwatchStore,
    private val timeSource: TimeSource,
    private val saveSession: SaveSessionUseCase,
    private val observeStats: ObserveStatsUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow(StopwatchUiState())
    val state: StateFlow<StopwatchUiState> = _state.asStateFlow()

    private val _effects = Channel<StopwatchEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private var active: ActiveStopwatch = ActiveStopwatch.Idle
    private var tickerJob: Job? = null

    /** Serializes DataStore writes so rapid Start/Pause/Reset/End intents land in order. */
    private val persistMutex = Mutex()

    init {
        restore()
        observeToday()
    }

    fun onIntent(intent: StopwatchIntent) {
        when (intent) {
            StopwatchIntent.Toggle -> toggle()
            StopwatchIntent.Reset -> reset()
            StopwatchIntent.End -> end()
        }
    }

    private fun restore() {
        viewModelScope.launch {
            val loaded = runCatching {
                store.load(
                    nowElapsedMs = timeSource.elapsedRealtime(),
                    nowEpochMs = timeSource.currentTimeMillis(),
                )
            }.getOrDefault(ActiveStopwatch.Idle)
            active = loaded
            val now = timeSource.elapsedRealtime()
            _state.update {
                it.copy(
                    isLoaded = true,
                    status = loaded.status,
                    elapsedMs = loaded.elapsedMs(now),
                )
            }
            if (loaded.status == StopwatchStatus.RUNNING) {
                startTicker()
            }
        }
    }

    /** Live "Today" summary for the card, re-anchored if the local date changes. */
    private fun observeToday() {
        val todayDates = flow {
            while (true) {
                emit(observeStats.today())
                delay(TODAY_REFRESH_MS)
            }
        }.distinctUntilChanged()

        viewModelScope.launch {
            var statsJob: Job? = null
            todayDates.collect { date ->
                statsJob?.cancel()
                statsJob = launch {
                    observeStats(StatsPeriod.DAILY, date)
                        .catch { /* keep the last good summary */ }
                        .collect { snapshot ->
                            _state.update {
                                it.copy(
                                    todayTotalMs = snapshot.totalMs,
                                    todaySessionCount = snapshot.sessionCount,
                                )
                            }
                        }
                }
            }
        }
    }

    private fun toggle() {
        if (!_state.value.isLoaded) return
        val now = timeSource.elapsedRealtime()
        when (active.status) {
            StopwatchStatus.IDLE, StopwatchStatus.PAUSED -> {
                active = active.start(now, timeSource.currentTimeMillis())
                startTicker()
            }
            StopwatchStatus.RUNNING -> {
                active = active.pause(now)
                stopTicker()
            }
        }
        persist(active)
        publish(now)
    }

    /** Clears the stopwatch without saving anything and without emitting any effect. */
    private fun reset() {
        if (!_state.value.isLoaded || active.status == StopwatchStatus.IDLE) return
        active = ActiveStopwatch.Idle
        stopTicker()
        _state.update { it.copy(status = StopwatchStatus.IDLE, elapsedMs = 0L) }
        persist(ActiveStopwatch.Idle)
    }

    /** Finishes the run: saves it if ≥ 1 s, emits SessionSaved, then clears to Idle. */
    private fun end() {
        if (!_state.value.isLoaded || active.status == StopwatchStatus.IDLE) return
        val nowElapsed = timeSource.elapsedRealtime()
        val elapsed = active.elapsedMs(nowElapsed)
        val nowWall = timeSource.currentTimeMillis()
        val startedAt = active.startedAtEpochMs.takeIf { it > 0L }
            ?: (nowWall - elapsed).coerceAtLeast(0L)

        active = ActiveStopwatch.Idle
        stopTicker()
        _state.update { it.copy(status = StopwatchStatus.IDLE, elapsedMs = 0L) }
        persist(ActiveStopwatch.Idle)

        if (elapsed < SaveSessionUseCase.MIN_SESSION_DURATION_MS) {
            // Short runs are discarded silently (no session row, no snackbar).
            return
        }
        viewModelScope.launch {
            // NonCancellable so a tab switch / back press cannot lose a finished session.
            withContext(NonCancellable) {
                val savedId = runCatching { saveSession(startedAt, elapsed) }.getOrNull()
                if (savedId != null) {
                    _effects.trySend(StopwatchEffect.SessionSaved(elapsed))
                }
            }
        }
    }

    private fun startTicker() {
        stopTicker()
        tickerJob = viewModelScope.launch {
            while (isActive) {
                val now = timeSource.elapsedRealtime()
                if (active.status == StopwatchStatus.RUNNING) {
                    val elapsed = active.elapsedMs(now)
                    _state.update { it.copy(elapsedMs = elapsed) }
                }
                delay(TICK_MS)
            }
        }
    }

    private fun stopTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }

    private fun publish(nowElapsedMs: Long) {
        _state.update {
            it.copy(
                status = active.status,
                elapsedMs = active.elapsedMs(nowElapsedMs),
            )
        }
    }

    private fun persist(stopwatch: ActiveStopwatch) {
        viewModelScope.launch {
            withContext(NonCancellable) {
                persistMutex.withLock {
                    try {
                        store.save(stopwatch)
                    } catch (_: Exception) {
                        // A failed DataStore write must not crash an otherwise healthy stopwatch.
                    }
                }
            }
        }
    }

    companion object {
        private const val TICK_MS = 16L
        private const val TODAY_REFRESH_MS = 30_000L

        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                StopwatchViewModel(
                    store = container.activeStopwatchStore,
                    timeSource = container.timeSource,
                    saveSession = container.saveSession,
                    observeStats = container.observeStats,
                )
            }
        }
    }
}
