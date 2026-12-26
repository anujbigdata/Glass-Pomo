package com.amarpomo.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class ActiveStopwatchTest {

    @Test
    fun idle_isZeroAtAnyClock() {
        assertEquals(0L, ActiveStopwatch.Idle.elapsedMs(123_456L))
    }

    @Test
    fun start_setsRunningFromMonotonicClock() {
        val started = ActiveStopwatch.Idle.start(nowElapsedMs = 1_000L, nowEpochMs = 500_000L)
        assertEquals(StopwatchStatus.RUNNING, started.status)
        assertEquals(0L, started.accumulatedMs)
        assertEquals(500_000L, started.startedAtEpochMs)
        assertEquals(1_000L, started.runningSinceElapsedMs)
        assertEquals(0L, started.elapsedMs(1_000L))
        assertEquals(2_500L, started.elapsedMs(3_500L))
    }

    @Test
    fun pause_freezesAccumulatedAndResumeContinues() {
        val started = ActiveStopwatch.Idle.start(1_000L, 500_000L)
        val paused = started.pause(3_500L)
        assertEquals(StopwatchStatus.PAUSED, paused.status)
        assertEquals(2_500L, paused.accumulatedMs)
        assertEquals(0L, paused.runningSinceElapsedMs)
        assertEquals(500_000L, paused.startedAtEpochMs)
        assertEquals(2_500L, paused.elapsedMs(999_999L))

        val resumed = paused.start(10_000L, 600_000L)
        assertEquals(StopwatchStatus.RUNNING, resumed.status)
        assertEquals(2_500L, resumed.accumulatedMs)
        assertEquals(500_000L, resumed.startedAtEpochMs) // first Start of the run is kept
        assertEquals(10_000L, resumed.runningSinceElapsedMs)
        assertEquals(2_500L, resumed.elapsedMs(10_000L))
        assertEquals(4_500L, resumed.elapsedMs(12_000L))
    }

    @Test
    fun startOnRunningAndPauseOnNonRunning_areNoOps() {
        val started = ActiveStopwatch.Idle.start(1_000L, 500_000L)
        assertSame(started, started.start(5_000L, 600_000L))

        val paused = started.pause(3_500L)
        assertSame(paused, paused.pause(9_999L))

        assertSame(ActiveStopwatch.Idle, ActiveStopwatch.Idle.pause(5_000L))
        assertSame(ActiveStopwatch.Idle, ActiveStopwatch.Idle.sanitized(5_000L, 900_000L))
    }

    @Test
    fun sanitize_runningAfterReboot_restoresAsPausedWithoutCountingDowntime() {
        val persisted = ActiveStopwatch(
            status = StopwatchStatus.RUNNING,
            accumulatedMs = 5_000L,
            startedAtEpochMs = 1_000L,
            runningSinceElapsedMs = 90_000L, // before the reboot
        )
        val restored = persisted.sanitized(nowElapsedMs = 1_200L, nowEpochMs = 7_000_000L)
        assertEquals(StopwatchStatus.PAUSED, restored.status)
        assertEquals(5_000L, restored.accumulatedMs)
        assertEquals(0L, restored.runningSinceElapsedMs)
        assertEquals(1_000L, restored.startedAtEpochMs)
        assertEquals(5_000L, restored.elapsedMs(50_000L))
    }

    @Test
    fun sanitize_runningAfterRebootWithNoBankedTime_becomesIdle() {
        val persisted = ActiveStopwatch(
            status = StopwatchStatus.RUNNING,
            accumulatedMs = 0L,
            startedAtEpochMs = 1_000L,
            runningSinceElapsedMs = 90_000L,
        )
        val restored = persisted.sanitized(nowElapsedMs = 10L, nowEpochMs = 7_000_000L)
        assertEquals(ActiveStopwatch.Idle, restored)
    }

    @Test
    fun sanitize_runningWithNonPositiveRunningSince_restoresAsPaused() {
        val persistedRunning = ActiveStopwatch(
            status = StopwatchStatus.RUNNING,
            accumulatedMs = 2_000L,
            startedAtEpochMs = 100L,
            runningSinceElapsedMs = 0L,
        )
        val restored = persistedRunning.sanitized(10_000L, 9_000_000L)
        assertEquals(StopwatchStatus.PAUSED, restored.status)
        assertEquals(2_000L, restored.accumulatedMs)
    }

    @Test
    fun sanitize_liveRunning_keepsCountingFromPersistedAnchor() {
        val persisted = ActiveStopwatch(
            status = StopwatchStatus.RUNNING,
            accumulatedMs = 2_000L,
            startedAtEpochMs = 500L,
            runningSinceElapsedMs = 1_000L,
        )
        val restored = persisted.sanitized(nowElapsedMs = 4_000L, nowEpochMs = 999_999L)
        assertEquals(StopwatchStatus.RUNNING, restored.status)
        assertEquals(1_000L, restored.runningSinceElapsedMs)
        assertEquals(500L, restored.startedAtEpochMs)
        assertEquals(5_000L, restored.elapsedMs(4_000L))
    }

    @Test
    fun sanitize_missingStartedAt_isDerivedFromElapsed() {
        val persisted = ActiveStopwatch(
            status = StopwatchStatus.RUNNING,
            accumulatedMs = 2_000L,
            startedAtEpochMs = 0L,
            runningSinceElapsedMs = 1_000L,
        )
        val restored = persisted.sanitized(nowElapsedMs = 4_000L, nowEpochMs = 100_000L)
        // elapsed = 2000 + (4000 - 1000) = 5000
        assertEquals(95_000L, restored.startedAtEpochMs)

        val paused = ActiveStopwatch(
            status = StopwatchStatus.PAUSED,
            accumulatedMs = 5_000L,
            startedAtEpochMs = 0L,
            runningSinceElapsedMs = 0L,
        ).sanitized(nowElapsedMs = 10L, nowEpochMs = 100_000L)
        assertEquals(95_000L, paused.startedAtEpochMs)
    }

    @Test
    fun sanitize_pausedWithZeroAccumulated_becomesIdle() {
        val paused = ActiveStopwatch(
            status = StopwatchStatus.PAUSED,
            accumulatedMs = 0L,
            startedAtEpochMs = 100L,
            runningSinceElapsedMs = 0L,
        )
        assertEquals(ActiveStopwatch.Idle, paused.sanitized(10L, 1_000L))
    }
}
