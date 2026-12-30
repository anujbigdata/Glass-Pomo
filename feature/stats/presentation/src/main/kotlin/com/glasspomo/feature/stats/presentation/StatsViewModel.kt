package com.glasspomo.feature.stats.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.glasspomo.core.domain.datasource.SessionLocalDataSource
import com.glasspomo.core.domain.model.StatsPeriod
import com.glasspomo.core.domain.model.StopwatchSession
import com.glasspomo.core.domain.usecase.ObserveStatsUseCase
import com.glasspomo.core.domain.usecase.StatsCalculator
import com.glasspomo.core.domain.util.onFailure
import com.glasspomo.core.domain.util.onSuccess
import com.glasspomo.core.presentation.toUiText
import com.glasspomo.feature.stats.domain.usecase.SessionBackupUseCase
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class StatsViewModel(
    private val observeStats: ObserveStatsUseCase,
    private val sessionDataSource: SessionLocalDataSource,
    private val sessionBackup: SessionBackupUseCase,
    private val defaultDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val uiZone: ZoneId? = null,
) : ViewModel() {

    private data class Query(val period: StatsPeriod, val anchor: LocalDate)
    private data class Selection(
        val period: StatsPeriod,
        val anchor: LocalDate,
        val selectedBucketIndex: Int? = null,
    ) {
        val query: Query get() = Query(period, anchor)
    }

    private data class Ephemeral(
        val editingSessionId: Long? = null,
        val editDurationMs: Long = 0L,
        val undo: StatsUndo? = null,
    )

    private val selection = MutableStateFlow(
        Selection(
            period = DEFAULT_PERIOD,
            anchor = StatsCalculator.normalizeAnchor(DEFAULT_PERIOD, observeStats.today()),
        )
    )

    private val ephemeral = MutableStateFlow(Ephemeral())
    private var undoDismissJob: Job? = null
    private var mutationInFlight = false

    private val _events = Channel<StatsEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private val snapshots = selection
        .map { it.query }
        .distinctUntilChanged()
        .flatMapLatest { query ->
            observeStats(query.period, query.anchor)
                .map { snapshot -> query to snapshot.toUi(uiZone ?: ZoneId.systemDefault()) }
                .flowOn(defaultDispatcher)
                .catch { /* keep previous snapshot on transient DB error */ }
        }

    val state: StateFlow<StatsState> = combine(
        snapshots,
        selection,
        ephemeral,
    ) { (snapshotQuery, snapshotUi), sel, extra ->
        if (snapshotQuery != sel.query) return@combine null
        StatsState(
            period = sel.period,
            anchor = sel.anchor,
            snapshot = snapshotUi,
            selectedBucketIndex = sel.selectedBucketIndex?.takeIf { it in snapshotUi.buckets.indices },
            editingSessionId = extra.editingSessionId,
            editDurationMs = extra.editDurationMs,
            undo = extra.undo,
        )
    }
        .filterNotNull()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = StatsState(
                period = selection.value.period,
                anchor = selection.value.anchor,
            ),
        )

    fun onAction(action: StatsAction) {
        when (action) {
            is StatsAction.OnSelectPeriod -> selectPeriod(action.period)
            StatsAction.OnPreviousClick -> moveAnchor(-1)
            StatsAction.OnNextClick -> moveAnchor(+1)
            StatsAction.OnJumpToNowClick -> jumpToNow()
            is StatsAction.OnSelectBucket -> toggleBucket(action.index)
            is StatsAction.OnExportToUri -> exportToUri(action.uriString)
            is StatsAction.OnImportFromUri -> importFromUri(action.uriString)
            is StatsAction.OnSessionLongPress -> openSessionEditor(action.id)
            StatsAction.OnDismissSessionEditor -> dismissSessionEditor()
            is StatsAction.OnEditDurationDelta -> editDurationDelta(action.deltaMs)
            StatsAction.OnSaveSessionEdit -> saveSessionEdit()
            StatsAction.OnDeleteEditingSession -> deleteEditingSession()
            StatsAction.OnUndoLastAction -> undoLastAction()
            StatsAction.OnDismissUndo -> dismissUndo()
            StatsAction.OnClearAllHistory -> clearAllHistory()
        }
    }

    private fun selectPeriod(period: StatsPeriod) {
        val anchor = StatsCalculator.normalizeAnchor(period, observeStats.today())
        selection.value = Selection(period = period, anchor = anchor, selectedBucketIndex = null)
        dismissSessionEditor()
    }

    private fun moveAnchor(direction: Int) {
        val current = selection.value
        if (current.period == StatsPeriod.ALL_TIME) return
        if (direction > 0 && state.value.snapshot?.canGoNext != true) return
        val nextAnchor = StatsCalculator.normalizeAnchor(
            current.period,
            StatsCalculator.step(current.period, current.anchor, direction),
        )
        if (nextAnchor == current.anchor) return
        selection.value = Selection(period = current.period, anchor = nextAnchor, selectedBucketIndex = null)
        dismissSessionEditor()
    }

    private fun jumpToNow() {
        val current = selection.value
        if (current.period == StatsPeriod.ALL_TIME) return
        val anchor = StatsCalculator.normalizeAnchor(current.period, observeStats.today())
        selection.value = Selection(period = current.period, anchor = anchor, selectedBucketIndex = null)
        dismissSessionEditor()
    }

    private fun toggleBucket(index: Int) {
        val snapshot = state.value.snapshot ?: return
        if (index !in snapshot.buckets.indices) return
        selection.update { current ->
            current.copy(selectedBucketIndex = if (current.selectedBucketIndex == index) null else index)
        }
    }

    // ---------------------------------------------------------------- session edit / delete / undo

    private fun openSessionEditor(id: Long) {
        val session = state.value.snapshot?.sessions?.firstOrNull { it.id == id } ?: return
        ephemeral.update {
            it.copy(editingSessionId = id, editDurationMs = session.durationMs.coerceAtLeast(MIN_DURATION_MS))
        }
    }

    private fun dismissSessionEditor() {
        ephemeral.update { it.copy(editingSessionId = null, editDurationMs = 0L) }
    }

    private fun editDurationDelta(deltaMs: Long) {
        ephemeral.update { current ->
            if (current.editingSessionId == null) return@update current
            current.copy(
                editDurationMs = (current.editDurationMs + deltaMs).coerceAtLeast(MIN_DURATION_MS),
            )
        }
    }

    private fun saveSessionEdit() {
        if (mutationInFlight) return
        val current = ephemeral.value
        val session = current.editingSessionId
            ?.let { id -> state.value.snapshot?.sessions?.firstOrNull { it.id == id } }
            ?: return
        val newDuration = current.editDurationMs.coerceAtLeast(MIN_DURATION_MS)
        if (newDuration == session.durationMs) {
            dismissSessionEditor()
            return
        }
        val previous = session.toDomain()
        val updated = previous.copy(
            durationMs = newDuration,
            endedAtEpochMs = previous.startedAtEpochMs + newDuration,
        )
        mutationInFlight = true
        viewModelScope.launch {
            try {
                sessionDataSource.updateSession(updated)
                    .onSuccess {
                        ephemeral.update {
                            it.copy(editingSessionId = null, editDurationMs = 0L, undo = StatsUndo.SessionEdited(previous))
                        }
                        scheduleUndoDismiss()
                    }
                    .onFailure { error ->
                        _events.send(StatsEvent.ShowError(error.toUiText()))
                    }
            } finally {
                mutationInFlight = false
            }
        }
    }

    private fun deleteEditingSession() {
        if (mutationInFlight) return
        val current = ephemeral.value
        val session = current.editingSessionId
            ?.let { id -> state.value.snapshot?.sessions?.firstOrNull { it.id == id } }
            ?: return
        val previous = session.toDomain()
        mutationInFlight = true
        viewModelScope.launch {
            try {
                sessionDataSource.deleteSession(previous.id)
                    .onSuccess {
                        ephemeral.update {
                            it.copy(editingSessionId = null, editDurationMs = 0L, undo = StatsUndo.SessionDeleted(previous))
                        }
                        scheduleUndoDismiss()
                    }
                    .onFailure { error ->
                        _events.send(StatsEvent.ShowError(error.toUiText()))
                    }
            } finally {
                mutationInFlight = false
            }
        }
    }

    private fun clearAllHistory() {
        if (mutationInFlight) return
        mutationInFlight = true
        viewModelScope.launch {
            try {
                sessionDataSource.getAllSessions()
                    .onSuccess { removed ->
                        if (removed.isEmpty()) {
                            undoDismissJob?.cancel()
                            ephemeral.update { it.copy(undo = null) }
                        } else {
                            sessionDataSource.replaceAllSessions(emptyList())
                                .onSuccess {
                                    ephemeral.update { it.copy(undo = StatsUndo.HistoryCleared(removed)) }
                                    scheduleUndoDismiss()
                                }
                                .onFailure { error ->
                                    _events.send(StatsEvent.ShowError(error.toUiText()))
                                }
                        }
                    }
                    .onFailure { error ->
                        _events.send(StatsEvent.ShowError(error.toUiText()))
                    }
            } finally {
                mutationInFlight = false
            }
        }
    }

    private fun undoLastAction() {
        if (mutationInFlight) return
        val undo = ephemeral.value.undo ?: return
        undoDismissJob?.cancel()
        ephemeral.update { it.copy(undo = null) }
        mutationInFlight = true
        viewModelScope.launch {
            try {
                when (undo) {
                    is StatsUndo.SessionDeleted ->
                        sessionDataSource.insertSession(undo.session)
                            .onFailure { error -> _events.send(StatsEvent.ShowError(error.toUiText())) }
                    is StatsUndo.SessionEdited ->
                        sessionDataSource.updateSession(undo.previous)
                            .onFailure { error -> _events.send(StatsEvent.ShowError(error.toUiText())) }
                    is StatsUndo.HistoryCleared ->
                        sessionDataSource.replaceAllSessions(undo.sessions)
                            .onFailure { error -> _events.send(StatsEvent.ShowError(error.toUiText())) }
                }
            } finally {
                mutationInFlight = false
            }
        }
    }

    private fun dismissUndo() {
        undoDismissJob?.cancel()
        ephemeral.update { it.copy(undo = null) }
    }

    private fun scheduleUndoDismiss() {
        undoDismissJob?.cancel()
        undoDismissJob = viewModelScope.launch {
            delay(UNDO_VISIBLE_MS)
            ephemeral.update { it.copy(undo = null) }
        }
    }

    private fun SessionUi.toDomain(): StopwatchSession = StopwatchSession(
        id = id,
        startedAtEpochMs = startedAtEpochMs,
        endedAtEpochMs = endedAtEpochMs.takeIf { it >= startedAtEpochMs } ?: (startedAtEpochMs + durationMs),
        durationMs = durationMs,
    )

    private fun exportToUri(uriString: String) {
        viewModelScope.launch {
            sessionBackup.exportToUri(uriString)
                .onSuccess { count ->
                    _events.send(StatsEvent.Exported(count))
                }
                .onFailure { error ->
                    _events.send(StatsEvent.ShowError(error.toUiText()))
                }
        }
    }

    private fun importFromUri(uriString: String) {
        viewModelScope.launch {
            sessionBackup.importFromUri(uriString)
                .onSuccess { count ->
                    dismissUndo()
                    _events.send(StatsEvent.Imported(count))
                }
                .onFailure { error ->
                    _events.send(StatsEvent.ShowError(error.toUiText()))
                }
        }
    }

    companion object {
        private val DEFAULT_PERIOD = StatsPeriod.WEEKLY
        private const val MIN_DURATION_MS = 1_000L
        private const val UNDO_VISIBLE_MS = 5_000L
    }
}
