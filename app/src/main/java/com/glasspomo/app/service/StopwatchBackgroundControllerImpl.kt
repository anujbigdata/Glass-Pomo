package com.glasspomo.app.service

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.glasspomo.app.widget.StopwatchWidgetProvider
import com.glasspomo.core.domain.TimeSource
import com.glasspomo.feature.stopwatch.domain.background.StopwatchBackgroundController
import com.glasspomo.feature.stopwatch.domain.model.ActiveStopwatch
import com.glasspomo.feature.stopwatch.domain.model.StopwatchStatus

class StopwatchBackgroundControllerImpl(
    private val context: Context,
    private val timeSource: TimeSource,
) : StopwatchBackgroundController {

    override fun sync(stopwatch: ActiveStopwatch) {
        StopwatchLiveState.active = stopwatch
        StopwatchLiveState.hasState = true

        val elapsed = stopwatch.elapsedMs(timeSource.elapsedRealtime())
        StopwatchWidgetProvider.updateAll(context, stopwatch, elapsed)

        if (stopwatch.status == StopwatchStatus.RUNNING) {
            try {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, StopwatchService::class.java),
                )
            } catch (_: Exception) {
                // Android 12+ may refuse a foreground start from the background. The stopwatch
                // state is already persisted, so the timer keeps correct time and the app or
                // widget retries the service on the next successful start.
            }
        } else {
            context.stopService(Intent(context, StopwatchService::class.java))
        }
    }
}
