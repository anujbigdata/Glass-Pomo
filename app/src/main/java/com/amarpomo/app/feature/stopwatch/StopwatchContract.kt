package com.amarpomo.app.feature.stopwatch

import com.amarpomo.app.domain.model.StopwatchStatus

/** Immutable UI state for the stopwatch screen. */
data class StopwatchUiState(
    val isLoaded: Boolean = false,
    val status: StopwatchStatus = StopwatchStatus.IDLE,
    val elapsedMs: Long = 0L,
    val todayTotalMs: Long = 0L,
    val todaySessionCount: Int = 0,
) {
    val isIdle: Boolean get() = status == StopwatchStatus.IDLE
    val isRunning: Boolean get() = status == StopwatchStatus.RUNNING
    val isPaused: Boolean get() = status == StopwatchStatus.PAUSED
}

sealed interface StopwatchIntent {
    /** Start → Pause → Resume, depending on the current status. */
    data object Toggle : StopwatchIntent

    /** Ends the run, persists it (if ≥ 1 s), and clears the stopwatch. */
    data object Reset : StopwatchIntent
}

sealed interface StopwatchEffect {
    /** A finished run was written to the session database. */
    data class SessionSaved(val durationMs: Long) : StopwatchEffect
}
