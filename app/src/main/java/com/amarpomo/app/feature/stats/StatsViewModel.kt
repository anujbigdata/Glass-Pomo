package com.amarpomo.app.feature.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.amarpomo.app.AppContainer
import com.amarpomo.app.domain.model.StatsPeriod
import com.amarpomo.app.domain.usecase.ObserveStatsUseCase
import com.amarpomo.app.domain.usecase.SessionBackupUseCase
import com.amarpomo.app.domain.usecase.StatsCalculator
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Drives the stats screen: selected period + normalized anchor date, the observed
 * [com.amarpomo.app.domain.model.StatsSnapshot] for that range, the currently
 * inspected chart bucket, and backup import/export.
 */
class StatsViewModel(
    private val observeStats: ObserveStatsUseCase,
    private val sessionBackup: SessionBackupUseCase,
) : ViewModel() {

    private data class Query(val period: StatsPeriod, val anchor: LocalDate)

    private val initialQuery = Query(
        period = DEFAULT_PERIOD,
        anchor = StatsCalculator.normalizeAnchor(DEFAULT_PERIOD, observeStats.today()),
    )

    private val _state = MutableStateFlow(
        StatsUiState(period = initialQuery.period, anchor = initialQuery.anchor)
    )
    val state: StateFlow<StatsUiState> = _state.asStateFlow()

    private val _effects = MutableStateFlow<StatsEffect?>(null)
    val effects: StateFlow<StatsEffect?> = _effects.asStateFlow()

    private var currentQuery = initialQuery
    private var observeJob: Job? = null

    init {
        startObserving(initialQuery)
    }

    fun onIntent(intent: StatsIntent) {
        when (intent) {
            is StatsIntent.SelectPeriod -> selectPeriod(intent.period)
            StatsIntent.Previous -> moveAnchor(-1)
            StatsIntent.Next -> moveAnchor(+1)
            StatsIntent.JumpToNow -> jumpToNow()
            is StatsIntent.SelectBucket -> toggleBucket(intent.index)
            StatsIntent.ExportData -> exportData()
            is StatsIntent.ImportData -> importData(intent.json)
        }
    }

    private fun selectPeriod(period: StatsPeriod) {
        val anchor = StatsCalculator.normalizeAnchor(period, observeStats.today())
        _state.update {
            it.copy(period = period, anchor = anchor, selectedBucketIndex = null)
        }
        applyQuery(Query(period, anchor))
    }

    private fun moveAnchor(direction: Int) {
        val current = currentQuery
        if (current.period == StatsPeriod.ALL_TIME) return
        if (direction > 0 && _state.value.snapshot?.canGoNext != true) return
        val anchor = StatsCalculator.normalizeAnchor(
            current.period,
            StatsCalculator.step(current.period, current.anchor, direction),
        )
        if (anchor == current.anchor) return
        _state.update { it.copy(anchor = anchor, selectedBucketIndex = null) }
        applyQuery(current.copy(anchor = anchor))
    }

    private fun jumpToNow() {
        val current = currentQuery
        if (current.period == StatsPeriod.ALL_TIME) return
        val anchor = StatsCalculator.normalizeAnchor(current.period, observeStats.today())
        _state.update { it.copy(anchor = anchor, selectedBucketIndex = null) }
        applyQuery(current.copy(anchor = anchor))
    }

    private fun toggleBucket(index: Int) {
        val snapshot = _state.value.snapshot ?: return
        if (index !in snapshot.buckets.indices) return
        _state.update {
            it.copy(selectedBucketIndex = if (it.selectedBucketIndex == index) null else index)
        }
    }

    private fun exportData() {
        viewModelScope.launch {
            try {
                val json = sessionBackup.exportJson()
                _effects.update { StatsEffect.ExportReady(json) }
            } catch (e: Exception) {
                _effects.update { StatsEffect.Failure("Export failed: ${e.message}") }
            }
        }
    }

    private fun importData(json: String) {
        viewModelScope.launch {
            try {
                val sessionCount = sessionBackup.importJson(json)
                _effects.update { StatsEffect.Imported(sessionCount) }
            } catch (e: Exception) {
                _effects.update { StatsEffect.Failure("Import failed: ${e.message}") }
            }
        }
    }

    private fun applyQuery(next: Query) {
        if (next == currentQuery) return
        currentQuery = next
        startObserving(next)
    }

    private fun startObserving(query: Query) {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            observeStats(query.period, query.anchor)
                .catch { /* keep the last good snapshot */ }
                .collect { snapshot ->
                    _state.update { current ->
                        if (current.period != query.period || current.anchor != query.anchor) {
                            current
                        } else {
                            current.copy(
                                snapshot = snapshot,
                                selectedBucketIndex = current.selectedBucketIndex
                                    ?.takeIf { it in snapshot.buckets.indices },
                            )
                        }
                    }
                }
        }
    }

    companion object {
        private val DEFAULT_PERIOD = StatsPeriod.WEEKLY

        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                StatsViewModel(
                    observeStats = container.observeStats,
                    sessionBackup = container.sessionBackup,
                )
            }
        }
    }
}
