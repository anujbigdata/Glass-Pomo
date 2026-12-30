package com.glasspomo.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews
import com.glasspomo.app.MainActivity
import com.glasspomo.app.R
import com.glasspomo.app.service.StopwatchLiveState
import com.glasspomo.core.domain.TimeSource
import com.glasspomo.core.domain.util.Result
import com.glasspomo.core.presentation.formatStopwatch
import com.glasspomo.feature.stopwatch.domain.background.StopwatchBackgroundController
import com.glasspomo.feature.stopwatch.domain.datasource.ActiveStopwatchLocalDataSource
import com.glasspomo.feature.stopwatch.domain.model.ActiveStopwatch
import com.glasspomo.feature.stopwatch.domain.model.StopwatchStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/**
 * Home screen widget: shows the live stopwatch time and lets the user start or pause
 * without opening the app.
 */
class StopwatchWidgetProvider : AppWidgetProvider(), KoinComponent {

    private val timeSource: TimeSource by inject()
    private val dataSource: ActiveStopwatchLocalDataSource by inject()
    private val background: StopwatchBackgroundController by inject()

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        runAsync {
            WidgetInterTextRenderer.ensureLoaded(context)
            val nowElapsed = timeSource.elapsedRealtime()
            val active = loadActive(nowElapsed, timeSource.currentTimeMillis())
            StopwatchLiveState.active = active
            StopwatchLiveState.hasState = true
            appWidgetManager.updateAppWidget(
                appWidgetIds,
                buildViews(context, active, active.elapsedMs(nowElapsed)),
            )
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_TOGGLE) {
            runAsync { toggle(context) }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        onUpdate(context, appWidgetManager, intArrayOf(appWidgetId))
    }

    private fun runAsync(block: suspend () -> Unit) {
        val pending = goAsync()
        scope.launch {
            try {
                withTimeoutOrNull(BROADCAST_TIMEOUT_MS) {
                    block()
                }
            } finally {
                pending.finish()
            }
        }
    }

    private suspend fun toggle(context: Context) {
        WidgetInterTextRenderer.ensureLoaded(context)
        val nowElapsed = timeSource.elapsedRealtime()
        val nowWall = timeSource.currentTimeMillis()
        val next = when (
            val result = dataSource.update(nowElapsed, nowWall) { current ->
                if (current.status == StopwatchStatus.RUNNING) {
                    current.pause(nowElapsed)
                } else {
                    current.start(nowElapsed, nowWall)
                }
            }
        ) {
            is Result.Success -> result.data
            is Result.Error -> return
        }
        background.sync(next)
    }

    private suspend fun loadActive(nowElapsed: Long, nowWall: Long): ActiveStopwatch =
        when (val result = dataSource.load(nowElapsed, nowWall)) {
            is Result.Success -> result.data
            is Result.Error -> ActiveStopwatch.Idle
        }

    companion object {
        private const val ACTION_TOGGLE = "com.glasspomo.app.action.WIDGET_TOGGLE"
        private const val BROADCAST_TIMEOUT_MS = 8_000L

        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun updateAll(
            context: Context,
            active: ActiveStopwatch,
            elapsedMs: Long,
        ) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(
                ComponentName(context, StopwatchWidgetProvider::class.java),
            )
            if (ids.isEmpty()) return
            manager.updateAppWidget(ids, buildViews(context, active, elapsedMs))
        }

        private fun buildViews(
            context: Context,
            active: ActiveStopwatch,
            elapsedMs: Long,
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_stopwatch)
            val running = active.status == StopwatchStatus.RUNNING
            val actionLabelRes = when (active.status) {
                StopwatchStatus.IDLE -> R.string.widget_start
                StopwatchStatus.RUNNING -> R.string.widget_pause
                StopwatchStatus.PAUSED -> R.string.widget_resume
            }
            val timeText = if (active.status == StopwatchStatus.IDLE) "00:00:00" else formatStopwatch(elapsedMs)
            val actionLabel = context.getString(actionLabelRes)

            views.setImageViewBitmap(
                R.id.widget_time_image,
                WidgetInterTextRenderer.renderTimerBitmap(context, timeText),
            )
            views.setContentDescription(R.id.widget_time_image, timeText)
            views.setImageViewBitmap(
                R.id.widget_toggle_label_image,
                WidgetInterTextRenderer.renderButtonLabelBitmap(context, actionLabel),
            )
            views.setContentDescription(R.id.widget_toggle, actionLabel)
            views.setImageViewResource(
                R.id.widget_toggle_icon,
                if (running) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
            )
            views.setInt(
                R.id.widget_toggle,
                "setBackgroundResource",
                if (running) R.drawable.widget_button_running else R.drawable.widget_button,
            )
            views.setOnClickPendingIntent(
                R.id.widget_toggle,
                actionPending(context, ACTION_TOGGLE, 1),
            )
            views.setOnClickPendingIntent(R.id.widget_root, openAppPending(context))
            return views
        }

        private fun actionPending(context: Context, action: String, requestCode: Int): PendingIntent {
            val intent = Intent(context, StopwatchWidgetProvider::class.java).setAction(action)
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        private fun openAppPending(context: Context): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            return PendingIntent.getActivity(
                context,
                3,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }
}
