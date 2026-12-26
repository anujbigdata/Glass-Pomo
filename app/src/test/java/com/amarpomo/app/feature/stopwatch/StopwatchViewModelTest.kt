package com.amarpomo.app.feature.stopwatch

import androidx.lifecycle.ViewModelStore
import com.amarpomo.app.domain.TimeSource
import com.amarpomo.app.domain.model.ActiveStopwatch
import com.amarpomo.app.domain.model.StopwatchSession
import com.amarpomo.app.domain.model.StopwatchStatus
import com.amarpomo.app.domain.repository.ActiveStopwatchStore
import com.amarpomo.app.domain.repository.SessionRepository
import com.amarpomo.app.domain.usecase.ObserveStatsUseCase
import com.amarpomo.app.domain.usecase.SaveSessionUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class StopwatchViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val utc: ZoneId = ZoneOffset.UTC

    /** 2026-12-26 10:00:00 UTC */
    private val wallStart: Long =
        LocalDateTime.of(2026, 12, 26, 10, 0).toInstant(ZoneOffset.UTC).toEpochMilli()

    /** "Now" for the Today card is 10:01 UTC on the same local day. */
    private val clock: Clock = Clock.fixed(Instant.ofEpochMilli(wallStart + 60_000L), utc)

    private lateinit var time: FakeTimeSource
    private lateinit var store: FakeStopwatchStore
    private lateinit var sessions: FakeSessionRepository
    private val viewModels = ViewModelStore()
    private var viewModelCount = 0

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        time = FakeTimeSource(elapsed = 1_000L, wall = wallStart)
        store = FakeStopwatchStore()
        sessions = FakeSessionRepository()
    }

    @After
    fun tearDown() {
        // Cancels viewModelScope, stopping the 16 ms ticker and the 30 s Today-refresh loop.
        viewModels.clear()
        Dispatchers.resetMain()
    }

    // ---------------------------------------------------------------- helpers

    /**
     * Runs a test with the Main dispatcher installed and clears the [ViewModelStore] as the
     * last step *inside* runTest. The stopwatch ViewModel runs a perpetual 30 s Today-refresh
     * loop (plus a 16 ms ticker while running) in viewModelScope; cancelling it here keeps
     * runTest's end-of-test idle drain from spinning through virtual time forever.
     */
    private fun stopwatchTest(body: suspend TestScope.() -> Unit) = runTest(timeout = 20.seconds) {
        try {
            body()
        } finally {
            viewModels.clear()
        }
    }

    private fun createViewModel(): StopwatchViewModel {
        val viewModel = StopwatchViewModel(
            store = store,
            timeSource = time,
            saveSession = SaveSessionUseCase(sessions),
            observeStats = ObserveStatsUseCase(sessions, utc, clock),
        )
        viewModels.put("vm-${viewModelCount++}", viewModel)
        return viewModel
    }

    private fun TestScope.collectEffects(viewModel: StopwatchViewModel): List<StopwatchEffect> {
        val received = mutableListOf<StopwatchEffect>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.effects.collect { received += it }
        }
        return received
    }

    // ---------------------------------------------------------------- restore

    @Test
    fun restore_idleStopwatch_isLoadedAndStaysAtZero() = stopwatchTest {
        val vm = createViewModel()
        runCurrent()

        val state = vm.state.value
        assertTrue(state.isLoaded)
        assertEquals(StopwatchStatus.IDLE, state.status)
        assertEquals(0L, state.elapsedMs)
        assertTrue(store.saved.isEmpty())

        advanceTimeBy(1_000L)
        runCurrent()
        assertEquals(0L, vm.state.value.elapsedMs)
        assertTrue(store.saved.isEmpty())
    }

    @Test
    fun restore_runningStopwatch_resumesFromPersistedAnchor_andTicksFromMonotonicClock() = stopwatchTest {
        store.initial = ActiveStopwatch(
            status = StopwatchStatus.RUNNING,
            accumulatedMs = 2_000L,
            startedAtEpochMs = wallStart - 2_000L,
            runningSinceElapsedMs = 9_000L,
        )
        time.elapsed = 12_000L

        val vm = createViewModel()
        runCurrent()

        val loaded = vm.state.value
        assertTrue(loaded.isLoaded)
        assertEquals(StopwatchStatus.RUNNING, loaded.status)
        assertEquals(5_000L, loaded.elapsedMs) // 2000 + (12000 - 9000)

        // The ticker only publishes display snapshots: moving the monotonic clock forward
        // is what advances the displayed time, on the next 16 ms frame.
        time.elapsed = 13_000L
        advanceTimeBy(16L)
        runCurrent()
        assertEquals(6_000L, vm.state.value.elapsedMs)

        time.elapsed = 13_250L
        advanceTimeBy(16L)
        runCurrent()
        assertEquals(6_250L, vm.state.value.elapsedMs)
        assertTrue("restoring must never write to the store by itself", store.saved.isEmpty())
    }

    @Test
    fun restore_rebootedRunningState_isSanitizedToPausedWithoutTicking() = stopwatchTest {
        // runningSinceElapsedMs is far ahead of the current monotonic clock: the device rebooted.
        store.initial = ActiveStopwatch(
            status = StopwatchStatus.RUNNING,
            accumulatedMs = 5_000L,
            startedAtEpochMs = wallStart,
            runningSinceElapsedMs = 90_000L,
        )
        time.elapsed = 1_000L

        val vm = createViewModel()
        runCurrent()

        val state = vm.state.value
        assertTrue(state.isLoaded)
        assertEquals(StopwatchStatus.PAUSED, state.status)
        assertEquals(5_000L, state.elapsedMs)

        time.elapsed = 60_000L
        advanceTimeBy(1_000L)
        runCurrent()
        assertEquals(5_000L, vm.state.value.elapsedMs)
        assertTrue(store.saved.isEmpty())
    }

    // ---------------------------------------------------------------- toggle

    @Test
    fun toggle_startPauseResume_persistsEveryTransitionInOrder() = stopwatchTest {
        val vm = createViewModel()
        runCurrent()
        assertEquals(StopwatchStatus.IDLE, vm.state.value.status)

        // Start
        vm.onIntent(StopwatchIntent.Toggle)
        runCurrent()
        assertEquals(StopwatchStatus.RUNNING, vm.state.value.status)
        assertEquals(0L, vm.state.value.elapsedMs)
        val start = ActiveStopwatch(
            status = StopwatchStatus.RUNNING,
            accumulatedMs = 0L,
            startedAtEpochMs = wallStart,
            runningSinceElapsedMs = 1_000L,
        )
        assertEquals(listOf(start), store.saved)

        // Pause after 3.2 s of running
        time.elapsed = 4_200L
        vm.onIntent(StopwatchIntent.Toggle)
        runCurrent()
        assertEquals(StopwatchStatus.PAUSED, vm.state.value.status)
        assertEquals(3_200L, vm.state.value.elapsedMs)
        val pause = ActiveStopwatch(
            status = StopwatchStatus.PAUSED,
            accumulatedMs = 3_200L,
            startedAtEpochMs = wallStart,
            runningSinceElapsedMs = 0L,
        )
        assertEquals(pause, store.saved.last())

        // While paused, monotonic time passing does not move the display.
        time.elapsed = 20_000L
        advanceTimeBy(1_000L)
        runCurrent()
        assertEquals(3_200L, vm.state.value.elapsedMs)
        assertEquals(2, store.saved.size)

        // Resume much later (wall clock moved too): the original run start is kept.
        time.wall = wallStart + 600_000L
        vm.onIntent(StopwatchIntent.Toggle)
        runCurrent()
        assertEquals(StopwatchStatus.RUNNING, vm.state.value.status)
        assertEquals(3_200L, vm.state.value.elapsedMs)
        val resume = ActiveStopwatch(
            status = StopwatchStatus.RUNNING,
            accumulatedMs = 3_200L,
            startedAtEpochMs = wallStart,
            runningSinceElapsedMs = 20_000L,
        )
        assertEquals(resume, store.saved.last())

        time.elapsed = 21_500L
        advanceTimeBy(16L)
        runCurrent()
        assertEquals(4_700L, vm.state.value.elapsedMs)

        assertEquals(listOf(start, pause, resume), store.saved)
    }

    @Test
    fun intentsBeforeRestoreCompletes_areIgnored() = stopwatchTest {
        val vm = createViewModel() // restore() is queued, state not loaded yet

        vm.onIntent(StopwatchIntent.Toggle)
        runCurrent() // Toggle is ignored; restore now finishes

        assertTrue(vm.state.value.isLoaded)
        assertEquals(StopwatchStatus.IDLE, vm.state.value.status)
        assertTrue(store.saved.isEmpty())

        // Once loaded, the same intent works.
        vm.onIntent(StopwatchIntent.Toggle)
        runCurrent()
        assertEquals(StopwatchStatus.RUNNING, vm.state.value.status)
        assertEquals(1, store.saved.size)
    }

    // ---------------------------------------------------------------- end (saves the run)

    @Test
    fun end_savesQualifyingRun_clearsStopwatch_emitsEffect_andUpdatesTodayCard() = stopwatchTest {
        val vm = createViewModel()
        runCurrent()
        val effects = collectEffects(vm)

        time.elapsed = 1_000L
        vm.onIntent(StopwatchIntent.Toggle)
        runCurrent()

        time.elapsed = 1_000L + 12_345L
        vm.onIntent(StopwatchIntent.End)
        runCurrent()

        val state = vm.state.value
        assertEquals(StopwatchStatus.IDLE, state.status)
        assertEquals(0L, state.elapsedMs)
        assertEquals(ActiveStopwatch.Idle, store.saved.last())

        val saved = sessions.inserted.single()
        assertEquals(wallStart, saved.startedAtEpochMs)
        assertEquals(wallStart + 12_345L, saved.endedAtEpochMs)
        assertEquals(12_345L, saved.durationMs)
        assertEquals(listOf<StopwatchEffect>(StopwatchEffect.SessionSaved(12_345L)), effects)

        // The Today card is backed by the Room repository and refreshes from the new row.
        assertEquals(12_345L, state.todayTotalMs)
        assertEquals(1, state.todaySessionCount)
    }

    @Test
    fun end_runShorterThanOneSecond_isDiscardedSilently() = stopwatchTest {
        val vm = createViewModel()
        runCurrent()
        val effects = collectEffects(vm)

        time.elapsed = 5_000L
        vm.onIntent(StopwatchIntent.Toggle)
        runCurrent()

        time.elapsed = 5_999L // 999 ms: below the 1000 ms threshold
        vm.onIntent(StopwatchIntent.End)
        runCurrent()

        assertEquals(StopwatchStatus.IDLE, vm.state.value.status)
        assertEquals(0L, vm.state.value.elapsedMs)
        assertEquals(ActiveStopwatch.Idle, store.saved.last())
        assertTrue("short runs must not create a session", sessions.inserted.isEmpty())
        assertTrue("short runs must not emit a saved effect", effects.isEmpty())
        assertEquals(0L, vm.state.value.todayTotalMs)
        assertEquals(0, vm.state.value.todaySessionCount)
    }

    @Test
    fun end_exactlyOneSecond_isSaved() = stopwatchTest {
        val vm = createViewModel()
        runCurrent()
        val effects = collectEffects(vm)

        time.elapsed = 5_000L
        vm.onIntent(StopwatchIntent.Toggle)
        runCurrent()

        time.elapsed = 6_000L // 1000 ms: the documented inclusive threshold
        vm.onIntent(StopwatchIntent.End)
        runCurrent()

        assertEquals(1_000L, sessions.inserted.single().durationMs)
        assertEquals(listOf<StopwatchEffect>(StopwatchEffect.SessionSaved(1_000L)), effects)
    }

    @Test
    fun end_whenIdle_isANoOp() = stopwatchTest {
        val vm = createViewModel()
        runCurrent()
        val effects = collectEffects(vm)

        vm.onIntent(StopwatchIntent.End)
        runCurrent()

        assertEquals(StopwatchStatus.IDLE, vm.state.value.status)
        assertTrue(store.saved.isEmpty())
        assertTrue(sessions.inserted.isEmpty())
        assertTrue(effects.isEmpty())
        assertEquals(0, sessions.addCalls)
    }

    @Test
    fun end_afterPauseAndResume_savesTotalElapsedWithOriginalStartTime() = stopwatchTest {
        val vm = createViewModel()
        runCurrent()
        val effects = collectEffects(vm)

        // Run 3 s → pause → idle gap → resume for 2.5 s → end.
        time.elapsed = 1_000L
        vm.onIntent(StopwatchIntent.Toggle)
        runCurrent()

        time.elapsed = 4_000L
        vm.onIntent(StopwatchIntent.Toggle)
        runCurrent()

        time.elapsed = 9_000L
        time.wall = wallStart + 120_000L
        vm.onIntent(StopwatchIntent.Toggle)
        runCurrent()

        time.elapsed = 11_500L
        vm.onIntent(StopwatchIntent.End)
        runCurrent()

        val saved = sessions.inserted.single()
        assertEquals(wallStart, saved.startedAtEpochMs)
        assertEquals(5_500L, saved.durationMs)
        assertEquals(wallStart + 5_500L, saved.endedAtEpochMs)
        assertEquals(listOf<StopwatchEffect>(StopwatchEffect.SessionSaved(5_500L)), effects)
        assertEquals(5_500L, vm.state.value.todayTotalMs)
        assertEquals(1, vm.state.value.todaySessionCount)
    }

    @Test
    fun end_stopsTheTicker_soStateDoesNotMoveAfterClearing() = stopwatchTest {
        val vm = createViewModel()
        runCurrent()

        time.elapsed = 1_000L
        vm.onIntent(StopwatchIntent.Toggle)
        runCurrent()
        time.elapsed = 3_000L
        vm.onIntent(StopwatchIntent.End)
        runCurrent()

        time.elapsed = 10_000L
        advanceTimeBy(500L)
        runCurrent()

        assertEquals(StopwatchStatus.IDLE, vm.state.value.status)
        assertEquals(0L, vm.state.value.elapsedMs)
    }

    // ---------------------------------------------------------------- reset (clears only, never saves)

    @Test
    fun reset_clearsStopwatchWithoutSavingOrEmitting() = stopwatchTest {
        val vm = createViewModel()
        runCurrent()
        val effects = collectEffects(vm)

        time.elapsed = 1_000L
        vm.onIntent(StopwatchIntent.Toggle)
        runCurrent()

        time.elapsed = 1_000L + 12_345L
        vm.onIntent(StopwatchIntent.Reset)
        runCurrent()

        val state = vm.state.value
        assertEquals(StopwatchStatus.IDLE, state.status)
        assertEquals(0L, state.elapsedMs)
        assertEquals(ActiveStopwatch.Idle, store.saved.last())

        // Reset must not create a session and must not emit an effect.
        assertTrue("reset must not create a session", sessions.inserted.isEmpty())
        assertTrue("reset must not emit a saved effect", effects.isEmpty())
        assertEquals(0L, state.todayTotalMs)
        assertEquals(0, state.todaySessionCount)
    }

    @Test
    fun reset_whenIdle_isANoOp() = stopwatchTest {
        val vm = createViewModel()
        runCurrent()
        val effects = collectEffects(vm)

        vm.onIntent(StopwatchIntent.Reset)
        runCurrent()

        assertEquals(StopwatchStatus.IDLE, vm.state.value.status)
        assertTrue(store.saved.isEmpty())
        assertTrue(sessions.inserted.isEmpty())
        assertTrue(effects.isEmpty())
        assertEquals(0, sessions.addCalls)
    }

    @Test
    fun reset_afterPauseAndResume_discardsRunWithoutSaving() = stopwatchTest {
        val vm = createViewModel()
        runCurrent()
        val effects = collectEffects(vm)

        // Run 3 s → pause → idle gap → resume for 2.5 s → reset.
        time.elapsed = 1_000L
        vm.onIntent(StopwatchIntent.Toggle)
        runCurrent()

        time.elapsed = 4_000L
        vm.onIntent(StopwatchIntent.Toggle)
        runCurrent()

        time.elapsed = 9_000L
        time.wall = wallStart + 120_000L
        vm.onIntent(StopwatchIntent.Toggle)
        runCurrent()

        time.elapsed = 11_500L
        vm.onIntent(StopwatchIntent.Reset)
        runCurrent()

        assertTrue("reset must not create a session", sessions.inserted.isEmpty())
        assertTrue("reset must not emit a saved effect", effects.isEmpty())
        assertEquals(StopwatchStatus.IDLE, vm.state.value.status)
        assertEquals(0L, vm.state.value.elapsedMs)
    }

    // ---------------------------------------------------------------- fakes

    private class FakeTimeSource(var elapsed: Long, var wall: Long) : TimeSource {
        override fun elapsedRealtime(): Long = elapsed
        override fun currentTimeMillis(): Long = wall
    }

    private class FakeStopwatchStore(
        var initial: ActiveStopwatch = ActiveStopwatch.Idle,
    ) : ActiveStopwatchStore {
        val saved = mutableListOf<ActiveStopwatch>()

        override suspend fun load(nowElapsedMs: Long, nowEpochMs: Long): ActiveStopwatch =
            initial.sanitized(nowElapsedMs, nowEpochMs)

        override suspend fun save(stopwatch: ActiveStopwatch) {
            saved += stopwatch
        }
    }

    private class FakeSessionRepository : SessionRepository {
        val inserted = mutableListOf<StopwatchSession>()
        var addCalls: Int = 0
            private set
        private val sessions = MutableStateFlow<List<StopwatchSession>>(emptyList())
        private var nextId = 1L

        override fun observeSessionsInRange(
            startEpochMs: Long,
            endEpochMs: Long,
        ): Flow<List<StopwatchSession>> = sessions.map { rows ->
            rows.filter { it.startedAtEpochMs in startEpochMs until endEpochMs }
        }

        override fun observeAllSessions(): Flow<List<StopwatchSession>> = sessions.map { rows -> rows }

        override suspend fun addSession(session: StopwatchSession): Long {
            addCalls += 1
            val stored = session.copy(id = nextId++)
            inserted += stored
            sessions.value = (sessions.value + stored).sortedByDescending { it.startedAtEpochMs }
            return stored.id
        }

        override suspend fun exportSessions(): List<StopwatchSession> = sessions.value

        override suspend fun replaceAllSessions(sessions: List<StopwatchSession>) {
            this.sessions.value = sessions.sortedByDescending { it.startedAtEpochMs }
        }
    }
}
