package com.glasspomo.feature.stopwatch.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.glasspomo.core.domain.TimeSource
import com.glasspomo.core.domain.datasource.SessionLocalDataSource
import com.glasspomo.core.domain.model.StatsPeriod
import com.glasspomo.core.domain.model.StopwatchSession
import com.glasspomo.core.domain.usecase.ObserveStatsUseCase
import com.glasspomo.core.domain.usecase.SaveSessionUseCase
import com.glasspomo.core.domain.util.DataError
import com.glasspomo.core.domain.util.EmptyResult
import com.glasspomo.core.domain.util.Result
import com.glasspomo.core.domain.util.onFailure
import com.glasspomo.core.domain.util.onSuccess
import com.glasspomo.core.presentation.formatDuration
import com.glasspomo.core.presentation.formatSessionTimeRange
import com.glasspomo.core.presentation.formatShortDate
import com.glasspomo.core.presentation.toUiText
import com.glasspomo.feature.stopwatch.domain.background.StopwatchBackgroundController
import com.glasspomo.feature.stopwatch.domain.datasource.ActiveStopwatchLocalDataSource
import com.glasspomo.feature.stopwatch.domain.model.ActiveStopwatch
import com.glasspomo.feature.stopwatch.domain.model.StopwatchStatus
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class StopwatchViewModel(
    private val dataSource: ActiveStopwatchLocalDataSource,
    private val sessionDataSource: SessionLocalDataSource,
    private val timeSource: TimeSource,
    private val saveSession: SaveSessionUseCase,
    private val observeStats: ObserveStatsUseCase,
    private val background: StopwatchBackgroundController = StopwatchBackgroundController.NoOp,
    private val defaultDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {

    private val _state = MutableStateFlow(StopwatchState())
    val state: StateFlow<StopwatchState> = _state.asStateFlow()

    private val _events = Channel<StopwatchEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private var active: ActiveStopwatch = ActiveStopwatch.Idle
    private var tickerJob: Job? = null
    private var uiVisible: Boolean = true
    private var isEnding: Boolean = false
    private val persistMutex = Mutex()
    private val pendingWrites = MutableStateFlow(0)

    init {
        restore()
        observeToday()
        observeSessions()
    }

    fun onAction(action: StopwatchAction) {
        when (action) {
            StopwatchAction.OnStartClick -> start()
            StopwatchAction.OnResetClick -> reset()
            StopwatchAction.OnEndClick -> end()
            StopwatchAction.OnSessionsClick -> _state.update { it.copy(isSessionSheetVisible = true) }
            StopwatchAction.OnDismissSessions -> _state.update { it.copy(isSessionSheetVisible = false) }
        }
    }

    fun setUiVisible(visible: Boolean) {
        if (uiVisible == visible) return
        uiVisible = visible
        if (!visible) {
            stopTicker()
            return
        }
        if (!_state.value.isLoaded) return
        val nowElapsed = timeSource.elapsedRealtime()
        if (active.status == StopwatchStatus.RUNNING) {
            publish(nowElapsed)
            startTicker()
        }
    }

    private fun restore() {
        viewModelScope.launch {
            val loaded = when (
                val result = dataSource.load(
                    nowElapsedMs = timeSource.elapsedRealtime(),
                    nowEpochMs = timeSource.currentTimeMillis(),
                )
            ) {
                is Result.Success -> result.data
                is Result.Error -> ActiveStopwatch.Idle
            }
            active = loaded
            val now = timeSource.elapsedRealtime()
            _state.update {
                it.copy(
                    isLoaded = true,
                    status = loaded.status,
                    elapsedMs = loaded.elapsedMs(now),
                )
            }
            if (loaded.status == StopwatchStatus.RUNNING && uiVisible) {
                startTicker()
            }
            background.sync(loaded)
            observeExternalUpdates()
        }
    }

    /**
     * Mirrors DataStore changes made outside this ViewModel (e.g. widget actions)
     * without writing back or re-syncing the background service.
     */
    private fun observeExternalUpdates() {
        viewModelScope.launch {
            combine(dataSource.activeStopwatch, pendingWrites) { persisted, pending ->
                persisted to pending
            }
                .filter { (_, pending) -> pending == 0 }
                .collect { (persisted, _) ->
                    val nowElapsed = timeSource.elapsedRealtime()
                    val nowEpoch = timeSource.currentTimeMillis()
                    val sanitized = persisted.sanitized(nowElapsed, nowEpoch)
                    val previousStatus = active.status
                    active = sanitized
                    _state.update {
                        it.copy(
                            status = sanitized.status,
                            elapsedMs = sanitized.elapsedMs(nowElapsed),
                        )
                    }
                    if (sanitized.status == StopwatchStatus.RUNNING && previousStatus != StopwatchStatus.RUNNING) {
                        if (uiVisible) startTicker()
                    } else if (sanitized.status != StopwatchStatus.RUNNING && previousStatus == StopwatchStatus.RUNNING) {
                        stopTicker()
                    }
                }
        }
    }

    private fun observeToday() {
        val todayDates = flow {
            while (true) {
                emit(observeStats.today())
                delay(TODAY_REFRESH_MS)
            }
        }.distinctUntilChanged()

        viewModelScope.launch {
            todayDates
                .flatMapLatest { date ->
                    observeStats(StatsPeriod.DAILY, date)
                        .catch { /* retain previous today summary on transient DB error */ }
                }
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

    private fun observeSessions() {
        viewModelScope.launch {
            sessionDataSource.observeAllSessions()
                .map { sessions ->
                    val zone = ZoneId.systemDefault()
                    val currentYear = Instant.ofEpochMilli(timeSource.currentTimeMillis())
                        .atZone(zone)
                        .year
                    sessions.map { session -> session.toSheetItem(zone, currentYear) }
                }
                .flowOn(defaultDispatcher)
                .catch { /* retain the previous session list on transient DB error */ }
                .collect { items ->
                    _state.update { it.copy(sessions = items) }
                }
        }
    }

    private fun StopwatchSession.toSheetItem(zone: ZoneId, currentYear: Int): StopwatchSessionItem {
        val startYear = Instant.ofEpochMilli(startedAtEpochMs).atZone(zone).year
        return StopwatchSessionItem(
            id = id,
            formattedDuration = formatDuration(durationMs),
            formattedTimeRange = formatSessionTimeRange(startedAtEpochMs, endedAtEpochMs, zone),
            formattedDate = formatShortDate(
                epochMs = startedAtEpochMs,
                includeYear = startYear != currentYear,
                zone = zone,
            ),
        )
    }

    private fun start() {
        if (!_state.value.isLoaded || isEnding || active.status == StopwatchStatus.RUNNING) return
        val now = timeSource.elapsedRealtime()
        active = active.start(now, timeSource.currentTimeMillis())
        if (uiVisible) startTicker()
        val snapshot = active
        launchPersist { dataSource.save(snapshot) }
        publish(now)
        background.sync(snapshot)
    }

    private fun reset() {
        if (!_state.value.isLoaded || isEnding || active.status == StopwatchStatus.IDLE) return
        active = ActiveStopwatch.Idle
        stopTicker()
        _state.update { it.copy(status = StopwatchStatus.IDLE, elapsedMs = 0L) }
        launchPersist { dataSource.save(ActiveStopwatch.Idle) }
        background.sync(ActiveStopwatch.Idle)
    }

    private fun end() {
        if (!_state.value.isLoaded || isEnding || active.status == StopwatchStatus.IDLE) return
        val nowElapsed = timeSource.elapsedRealtime()
        val elapsed = active.elapsedMs(nowElapsed)
        val nowWall = timeSource.currentTimeMillis()
        val startedAt = active.startedAtEpochMs.takeIf { it > 0L }
            ?: (nowWall - elapsed).coerceAtLeast(0L)

        if (elapsed < SaveSessionUseCase.MIN_SESSION_DURATION_MS) {
            active = ActiveStopwatch.Idle
            stopTicker()
            _state.update { it.copy(status = StopwatchStatus.IDLE, elapsedMs = 0L) }
            launchPersist { dataSource.save(ActiveStopwatch.Idle) }
            background.sync(ActiveStopwatch.Idle)
            return
        }

        // Pause immediately while persisting so failure never discards the recorded duration.
        val paused = active.pause(nowElapsed)
        active = paused
        stopTicker()
        publish(nowElapsed)
        isEnding = true
        pendingWrites.update { it + 1 }

        viewModelScope.launch {
            try {
                withContext(NonCancellable) {
                    persistMutex.withLock {
                        saveSession(startedAt, elapsed)
                            .onSuccess { rowId ->
                                active = ActiveStopwatch.Idle
                                _state.update { it.copy(status = StopwatchStatus.IDLE, elapsedMs = 0L) }
                                dataSource.save(ActiveStopwatch.Idle)
                                    .onFailure { error -> _events.send(StopwatchEvent.ShowError(error.toUiText())) }
                                background.sync(ActiveStopwatch.Idle)
                                if (rowId != null) {
                                    _events.send(StopwatchEvent.SessionSaved(formatDuration(elapsed)))
                                }
                            }
                            .onFailure { error ->
                                dataSource.save(paused)
                                background.sync(paused)
                                _events.send(StopwatchEvent.ShowError(error.toUiText()))
                            }
                    }
                }
            } finally {
                pendingWrites.update { (it - 1).coerceAtLeast(0) }
                isEnding = false
            }
        }
    }

    private fun startTicker() {
        stopTicker()
        tickerJob = viewModelScope.launch {
            var lastSecond = _state.value.elapsedMs / 1_000L
            while (isActive && uiVisible && active.status == StopwatchStatus.RUNNING) {
                val elapsed = active.elapsedMs(timeSource.elapsedRealtime())
                val currentSecond = elapsed / 1_000L
                if (currentSecond != lastSecond) {
                    lastSecond = currentSecond
                    _state.update { it.copy(elapsedMs = elapsed) }
                }
                val delayMs = (1_000L - (elapsed % 1_000L)).coerceIn(MIN_TICK_MS, 1_000L)
                delay(delayMs)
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

    private fun launchPersist(block: suspend () -> EmptyResult<DataError.Local>) {
        pendingWrites.update { it + 1 }
        viewModelScope.launch {
            try {
                withContext(NonCancellable) {
                    persistMutex.withLock {
                        block().onFailure { error ->
                            _events.send(StopwatchEvent.ShowError(error.toUiText()))
                        }
                    }
                }
            } finally {
                pendingWrites.update { (it - 1).coerceAtLeast(0) }
            }
        }
    }

    companion object {
        private const val MIN_TICK_MS = 50L
        private const val TODAY_REFRESH_MS = 30_000L
    }
}
