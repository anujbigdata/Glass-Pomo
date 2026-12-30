package com.glasspomo.feature.stopwatch.presentation

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import com.glasspomo.core.presentation.UiText
import com.glasspomo.core.presentation.formatDuration
import com.glasspomo.core.presentation.formatStopwatch
import com.glasspomo.feature.stopwatch.domain.model.StopwatchStatus

@Immutable
data class StopwatchSessionItem(
    val id: Long,
    val formattedDuration: String,
    val formattedTimeRange: String,
    val formattedDate: String,
)

@Stable
data class StopwatchState(
    val isLoaded: Boolean = false,
    val status: StopwatchStatus = StopwatchStatus.IDLE,
    val elapsedMs: Long = 0L,
    val todayTotalMs: Long = 0L,
    val todaySessionCount: Int = 0,
    val sessions: List<StopwatchSessionItem> = emptyList(),
    val isSessionSheetVisible: Boolean = false,
) {
    val isIdle: Boolean get() = status == StopwatchStatus.IDLE
    val isRunning: Boolean get() = status == StopwatchStatus.RUNNING
    val isPaused: Boolean get() = status == StopwatchStatus.PAUSED
    val formattedElapsed: String get() = formatStopwatch(elapsedMs)
    val todayTotalFormatted: String get() = formatDuration(todayTotalMs)
}

sealed interface StopwatchAction {
    /** Starts an idle stopwatch or resumes a paused one. */
    data object OnStartClick : StopwatchAction

    /** Saves the current run (if long enough) and returns to idle. */
    data object OnEndClick : StopwatchAction

    /** Discards the current run without saving. */
    data object OnResetClick : StopwatchAction

    /** Opens the bottom sheet listing every saved session. */
    data object OnSessionsClick : StopwatchAction

    /** Dismisses the sessions bottom sheet. */
    data object OnDismissSessions : StopwatchAction
}

sealed interface StopwatchEvent {
    data class SessionSaved(val durationFormatted: String) : StopwatchEvent
    data class ShowError(val message: UiText) : StopwatchEvent
}
