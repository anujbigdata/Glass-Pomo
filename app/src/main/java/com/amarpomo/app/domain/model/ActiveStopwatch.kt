package com.amarpomo.app.domain.model

enum class StopwatchStatus { IDLE, RUNNING, PAUSED }

/**
 * Durable live-stopwatch state. While [status] is RUNNING, elapsed time is
 * `accumulatedMs + (elapsedRealtime - runningSinceElapsedMs)`; the monotonic clock is
 * only ever compared against itself, so wall-clock changes cannot corrupt timing.
 */
data class ActiveStopwatch(
    val status: StopwatchStatus = StopwatchStatus.IDLE,
    val accumulatedMs: Long = 0L,
    /** Wall-clock time of the first Start in this run (for the saved session). */
    val startedAtEpochMs: Long = 0L,
    /** `SystemClock.elapsedRealtime()` at the last Start/Resume; 0 unless running. */
    val runningSinceElapsedMs: Long = 0L,
) {

    fun elapsedMs(nowElapsedMs: Long): Long = when (status) {
        StopwatchStatus.IDLE -> 0L
        StopwatchStatus.PAUSED -> accumulatedMs
        StopwatchStatus.RUNNING ->
            accumulatedMs + (nowElapsedMs - runningSinceElapsedMs).coerceAtLeast(0L)
    }

    /**
     * Repairs persisted state against the current clocks. If a running stopwatch was
     * found after a reboot (`runningSinceElapsedMs > elapsedRealtime()`), the unknown
     * downtime is never counted: the banked time is restored as paused.
     */
    fun sanitized(nowElapsedMs: Long, nowEpochMs: Long): ActiveStopwatch {
        return when (status) {
            StopwatchStatus.IDLE -> Idle
            StopwatchStatus.PAUSED -> {
                val acc = accumulatedMs.coerceAtLeast(0L)
                if (acc <= 0L) {
                    Idle
                } else {
                    ActiveStopwatch(
                        status = StopwatchStatus.PAUSED,
                        accumulatedMs = acc,
                        startedAtEpochMs = startedAtEpochMs.takeIf { it > 0L }
                            ?: (nowEpochMs - acc).coerceAtLeast(0L),
                        runningSinceElapsedMs = 0L,
                    )
                }
            }
            StopwatchStatus.RUNNING -> {
                val acc = accumulatedMs.coerceAtLeast(0L)
                val clockReset = runningSinceElapsedMs <= 0L || runningSinceElapsedMs > nowElapsedMs
                if (clockReset) {
                    if (acc <= 0L) {
                        Idle
                    } else {
                        ActiveStopwatch(
                            status = StopwatchStatus.PAUSED,
                            accumulatedMs = acc,
                            startedAtEpochMs = startedAtEpochMs.takeIf { it > 0L }
                                ?: (nowEpochMs - acc).coerceAtLeast(0L),
                            runningSinceElapsedMs = 0L,
                        )
                    }
                } else {
                    val elapsed = acc + (nowElapsedMs - runningSinceElapsedMs)
                    ActiveStopwatch(
                        status = StopwatchStatus.RUNNING,
                        accumulatedMs = acc,
                        startedAtEpochMs = startedAtEpochMs.takeIf { it > 0L }
                            ?: (nowEpochMs - elapsed).coerceAtLeast(0L),
                        runningSinceElapsedMs = runningSinceElapsedMs,
                    )
                }
            }
        }
    }

    fun start(nowElapsedMs: Long, nowEpochMs: Long): ActiveStopwatch = when (status) {
        StopwatchStatus.RUNNING -> this
        StopwatchStatus.IDLE, StopwatchStatus.PAUSED -> ActiveStopwatch(
            status = StopwatchStatus.RUNNING,
            accumulatedMs = if (status == StopwatchStatus.PAUSED) accumulatedMs.coerceAtLeast(0L) else 0L,
            startedAtEpochMs = if (status == StopwatchStatus.PAUSED && startedAtEpochMs > 0L) {
                startedAtEpochMs
            } else {
                nowEpochMs
            },
            runningSinceElapsedMs = nowElapsedMs,
        )
    }

    fun pause(nowElapsedMs: Long): ActiveStopwatch {
        if (status != StopwatchStatus.RUNNING) return this
        return ActiveStopwatch(
            status = StopwatchStatus.PAUSED,
            accumulatedMs = elapsedMs(nowElapsedMs).coerceAtLeast(0L),
            startedAtEpochMs = startedAtEpochMs,
            runningSinceElapsedMs = 0L,
        )
    }

    companion object {
        val Idle = ActiveStopwatch()
    }
}
