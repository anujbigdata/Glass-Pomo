package com.glasspomo.app.service

import com.glasspomo.feature.stopwatch.domain.model.ActiveStopwatch

/** In-process copy of the live stopwatch so the service and widget can read it without disk. */
object StopwatchLiveState {
    @Volatile
    var active: ActiveStopwatch? = null

    @Volatile
    var hasState: Boolean = false
}
