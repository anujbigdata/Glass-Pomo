package com.glasspomo.feature.stopwatch.domain.background

import com.glasspomo.feature.stopwatch.domain.model.ActiveStopwatch

/**
 * Lets the presentation layer keep the running timer alive in the background
 * (foreground service, live notification, widget).
 */
interface StopwatchBackgroundController {
    fun sync(stopwatch: ActiveStopwatch)

    companion object {
        val NoOp: StopwatchBackgroundController = object : StopwatchBackgroundController {
            override fun sync(stopwatch: ActiveStopwatch) = Unit
        }
    }
}
