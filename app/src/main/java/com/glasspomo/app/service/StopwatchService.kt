package com.glasspomo.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.glasspomo.app.MainActivity
import com.glasspomo.app.R
import com.glasspomo.app.widget.StopwatchWidgetProvider
import com.glasspomo.app.widget.WidgetInterTextRenderer
import com.glasspomo.core.domain.TimeSource
import com.glasspomo.core.domain.util.Result
import com.glasspomo.core.presentation.formatStopwatch
import com.glasspomo.feature.stopwatch.domain.datasource.ActiveStopwatchLocalDataSource
import com.glasspomo.feature.stopwatch.domain.model.ActiveStopwatch
import com.glasspomo.feature.stopwatch.domain.model.StopwatchStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/**
 * Keeps a running stopwatch alive in the background with a live ongoing notification and
 * keeps the home screen widget current.
 */
class StopwatchService : Service(), KoinComponent {

    private val timeSource: TimeSource by inject()
    private val dataSource: ActiveStopwatchLocalDataSource by inject()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var loopJob: Job? = null
    private lateinit var notificationManager: NotificationManager
    private val openAppPendingIntent: PendingIntent by lazy {
        PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(NotificationManager::class.java)
        createChannels()
        WidgetInterTextRenderer.triggerPrefetchIfNeeded(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val initialElapsed = StopwatchLiveState.active?.elapsedMs(timeSource.elapsedRealtime()) ?: 0L
        if (!startForegroundCompat(ongoingNotification(initialElapsed))) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (loopJob?.isActive != true) {
            loopJob = scope.launch { runLoop() }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        loopJob = null
        scope.cancel()
        stopForegroundCompat()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private suspend fun runLoop() {
        var lastNotifiedSecond = -1L
        var lastWidgetSecond = -1L
        while (currentCoroutineContext().isActive) {
            if (!StopwatchLiveState.hasState) {
                val loaded = when (
                    val result = dataSource.load(
                        nowElapsedMs = timeSource.elapsedRealtime(),
                        nowEpochMs = timeSource.currentTimeMillis(),
                    )
                ) {
                    is Result.Success -> result.data
                    is Result.Error -> ActiveStopwatch.Idle
                }
                StopwatchLiveState.active = loaded
                StopwatchLiveState.hasState = true
            }

            val active = StopwatchLiveState.active ?: ActiveStopwatch.Idle
            if (active.status != StopwatchStatus.RUNNING) {
                val elapsed = active.elapsedMs(timeSource.elapsedRealtime())
                StopwatchWidgetProvider.updateAll(this, active, elapsed)
                stopForegroundCompat()
                stopSelf()
                return
            }

            val elapsed = active.elapsedMs(timeSource.elapsedRealtime())
            val second = elapsed / 1_000L
            if (second != lastNotifiedSecond) {
                lastNotifiedSecond = second
                notificationManager.notify(NOTIF_RUNNING_ID, ongoingNotification(elapsed))
            }
            if (second != lastWidgetSecond) {
                lastWidgetSecond = second
                StopwatchWidgetProvider.updateAll(this, active, elapsed)
            }

            val delayMs = (1_000L - (elapsed % 1_000L)).coerceIn(MIN_TICK_MS, 1_000L)
            delay(delayMs)
        }
    }

    private fun createChannels() {
        val running = NotificationChannel(
            CHANNEL_RUNNING,
            getString(R.string.notif_channel_running),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.notif_running_title)
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
        }
        notificationManager.createNotificationChannel(running)
    }

    private fun ongoingNotification(elapsedMs: Long): Notification {
        return NotificationCompat.Builder(this, CHANNEL_RUNNING)
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setContentTitle(getString(R.string.notif_running_title))
            .setContentText(formatStopwatch(elapsedMs))
            .setContentIntent(openAppPendingIntent)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    private fun startForegroundCompat(notification: Notification): Boolean {
        return try {
            ServiceCompat.startForeground(
                this,
                NOTIF_RUNNING_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
            true
        } catch (_: Exception) {
            // If the system refuses the foreground start, the state is already persisted;
            // stop quietly and let the UI or widget retry later.
            false
        }
    }

    private fun stopForegroundCompat() {
        try {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        } catch (_: Exception) {
            // Ignore: the service may already be stopping.
        }
    }

    companion object {
        private const val CHANNEL_RUNNING = "stopwatch_running"
        private const val NOTIF_RUNNING_ID = 1001
        private const val MIN_TICK_MS = 50L
    }
}
