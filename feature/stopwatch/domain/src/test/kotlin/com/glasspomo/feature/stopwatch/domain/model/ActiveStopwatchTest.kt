package com.glasspomo.feature.stopwatch.domain.model

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isSameInstanceAs
import org.junit.jupiter.api.Test

class ActiveStopwatchTest {

    @Test
    fun `idle is zero at any clock`() {
        assertThat(ActiveStopwatch.Idle.elapsedMs(123_456L)).isEqualTo(0L)
    }

    @Test
    fun `start pause and resume keep original start epoch and accumulate monotonic elapsed`() {
        val started = ActiveStopwatch.Idle.start(nowElapsedMs = 1_000L, nowEpochMs = 500_000L)
        assertThat(started.status).isEqualTo(StopwatchStatus.RUNNING)
        assertThat(started.elapsedMs(3_500L)).isEqualTo(2_500L)

        val paused = started.pause(3_500L)
        assertThat(paused.status).isEqualTo(StopwatchStatus.PAUSED)
        assertThat(paused.accumulatedMs).isEqualTo(2_500L)
        assertThat(paused.elapsedMs(999_999L)).isEqualTo(2_500L)

        val resumed = paused.start(10_000L, 600_000L)
        assertThat(resumed.status).isEqualTo(StopwatchStatus.RUNNING)
        assertThat(resumed.startedAtEpochMs).isEqualTo(500_000L)
        assertThat(resumed.elapsedMs(12_000L)).isEqualTo(4_500L)
    }

    @Test
    fun `redundant transitions are no-ops`() {
        val started = ActiveStopwatch.Idle.start(1_000L, 500_000L)
        assertThat(started.start(5_000L, 600_000L)).isSameInstanceAs(started)

        val paused = started.pause(3_500L)
        assertThat(paused.pause(9_999L)).isSameInstanceAs(paused)
        assertThat(ActiveStopwatch.Idle.pause(5_000L)).isSameInstanceAs(ActiveStopwatch.Idle)
    }

    @Test
    fun `sanitize running after reboot restores as paused without counting downtime`() {
        val persisted = ActiveStopwatch(
            status = StopwatchStatus.RUNNING,
            accumulatedMs = 5_000L,
            startedAtEpochMs = 1_000L,
            runningSinceElapsedMs = 90_000L,
        )
        val restored = persisted.sanitized(nowElapsedMs = 1_200L, nowEpochMs = 7_000_000L)
        assertThat(restored.status).isEqualTo(StopwatchStatus.PAUSED)
        assertThat(restored.accumulatedMs).isEqualTo(5_000L)
        assertThat(restored.elapsedMs(50_000L)).isEqualTo(5_000L)
    }

    @Test
    fun `sanitize running with zero banked time after reboot becomes idle`() {
        val persisted = ActiveStopwatch(
            status = StopwatchStatus.RUNNING,
            accumulatedMs = 0L,
            startedAtEpochMs = 1_000L,
            runningSinceElapsedMs = 90_000L,
        )
        assertThat(persisted.sanitized(nowElapsedMs = 10L, nowEpochMs = 7_000_000L)).isEqualTo(ActiveStopwatch.Idle)
    }
}
