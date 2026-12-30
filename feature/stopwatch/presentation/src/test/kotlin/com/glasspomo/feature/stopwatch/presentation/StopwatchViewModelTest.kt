package com.glasspomo.feature.stopwatch.presentation

import androidx.lifecycle.ViewModelStore
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isTrue
import com.glasspomo.core.domain.TimeSource
import com.glasspomo.core.domain.datasource.SessionLocalDataSource
import com.glasspomo.core.domain.model.StopwatchSession
import com.glasspomo.core.domain.usecase.ObserveStatsUseCase
import com.glasspomo.core.domain.usecase.SaveSessionUseCase
import com.glasspomo.core.domain.util.DataError
import com.glasspomo.core.domain.util.EmptyResult
import com.glasspomo.core.domain.util.Result
import com.glasspomo.core.presentation.R as CorePresR
import com.glasspomo.core.presentation.UiText
import com.glasspomo.feature.stopwatch.domain.datasource.ActiveStopwatchLocalDataSource
import com.glasspomo.feature.stopwatch.domain.model.ActiveStopwatch
import com.glasspomo.feature.stopwatch.domain.model.StopwatchStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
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
    private val wallStart: Long =
        LocalDateTime.of(2026, 12, 26, 10, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
    private val clock: Clock = Clock.fixed(Instant.ofEpochMilli(wallStart + 60_000L), utc)

    private lateinit var time: FakeTimeSource
    private lateinit var dataSource: FakeActiveStopwatchDataSource
    private lateinit var sessions: FakeSessionLocalDataSource
    private val viewModels = ViewModelStore()
    private var viewModelCount = 0

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        time = FakeTimeSource(elapsed = 1_000L, wall = wallStart)
        dataSource = FakeActiveStopwatchDataSource()
        sessions = FakeSessionLocalDataSource()
    }

    @AfterEach
    fun tearDown() {
        viewModels.clear()
        Dispatchers.resetMain()
    }

    private fun stopwatchTest(body: suspend TestScope.() -> Unit) = runTest(timeout = 20.seconds) {
        try {
            body()
        } finally {
            // Cancel the perpetual 30 s Today refresh loop & 16 ms ticker inside runTest.
            viewModels.clear()
        }
    }

    private fun createViewModel(): StopwatchViewModel {
        val viewModel = StopwatchViewModel(
            dataSource = dataSource,
            sessionDataSource = sessions,
            timeSource = time,
            saveSession = SaveSessionUseCase(sessions, time),
            observeStats = ObserveStatsUseCase(sessions, utc, clock),
            defaultDispatcher = dispatcher,
        )
        viewModels.put("vm-${viewModelCount++}", viewModel)
        return viewModel
    }

    // ---------------------------------------------------------------- restore & display

    @Test
    fun `restore idle stopwatch loads cleanly and formats 6-digit zeros`() = stopwatchTest {
        val vm = createViewModel()
        runCurrent()

        val state = vm.state.value
        assertThat(state.isLoaded).isTrue()
        assertThat(state.status).isEqualTo(StopwatchStatus.IDLE)
        assertThat(state.elapsedMs).isEqualTo(0L)
        assertThat(state.formattedElapsed).isEqualTo("00:00:00")
        assertThat(dataSource.saved).isEmpty()

        advanceTimeBy(1_000L)
        runCurrent()
        assertThat(vm.state.value.elapsedMs).isEqualTo(0L)
    }

    @Test
    fun `restore error falls back gracefully to idle loaded state`() = stopwatchTest {
        dataSource.loadError = DataError.Local.UNKNOWN
        val vm = createViewModel()
        runCurrent()

        assertThat(vm.state.value.isLoaded).isTrue()
        assertThat(vm.state.value.status).isEqualTo(StopwatchStatus.IDLE)
        assertThat(vm.state.value.elapsedMs).isEqualTo(0L)
    }

    @Test
    fun `restore running stopwatch resumes from persisted anchor and ticks`() = stopwatchTest {
        dataSource.initial = ActiveStopwatch(
            status = StopwatchStatus.RUNNING,
            accumulatedMs = 2_000L,
            startedAtEpochMs = wallStart - 2_000L,
            runningSinceElapsedMs = 9_000L,
        )
        time.elapsed = 12_000L

        val vm = createViewModel()
        runCurrent()

        val loaded = vm.state.value
        assertThat(loaded.isLoaded).isTrue()
        assertThat(loaded.status).isEqualTo(StopwatchStatus.RUNNING)
        assertThat(loaded.elapsedMs).isEqualTo(5_000L)
        assertThat(loaded.formattedElapsed).isEqualTo("00:00:05")

        time.elapsed = 13_000L
        advanceTimeBy(1_000L)
        runCurrent()
        assertThat(vm.state.value.elapsedMs).isEqualTo(6_000L)
        assertThat(vm.state.value.formattedElapsed).isEqualTo("00:00:06")
        assertThat(dataSource.saved).isEmpty()
    }

    @Test
    fun `restore rebooted running state is sanitized to paused without ticking`() = stopwatchTest {
        dataSource.initial = ActiveStopwatch(
            status = StopwatchStatus.RUNNING,
            accumulatedMs = 5_000L,
            startedAtEpochMs = wallStart,
            runningSinceElapsedMs = 90_000L,
        )
        time.elapsed = 1_000L

        val vm = createViewModel()
        runCurrent()

        assertThat(vm.state.value.isLoaded).isTrue()
        assertThat(vm.state.value.status).isEqualTo(StopwatchStatus.PAUSED)
        assertThat(vm.state.value.elapsedMs).isEqualTo(5_000L)

        time.elapsed = 60_000L
        advanceTimeBy(1_000L)
        runCurrent()
        assertThat(vm.state.value.elapsedMs).isEqualTo(5_000L)
        assertThat(dataSource.saved).isEmpty()
    }

    // ---------------------------------------------------------------- start / end / reset

    @Test
    fun `start begins running from idle and repeat start taps are ignored`() = stopwatchTest {
        val vm = createViewModel()
        runCurrent()

        vm.onAction(StopwatchAction.OnStartClick)
        runCurrent()
        assertThat(vm.state.value.status).isEqualTo(StopwatchStatus.RUNNING)
        assertThat(vm.state.value.elapsedMs).isEqualTo(0L)
        val start = ActiveStopwatch(
            status = StopwatchStatus.RUNNING,
            accumulatedMs = 0L,
            startedAtEpochMs = wallStart,
            runningSinceElapsedMs = 1_000L,
        )
        assertThat(dataSource.saved).isEqualTo(listOf(start))

        time.elapsed = 5_000L
        vm.onAction(StopwatchAction.OnStartClick)
        advanceTimeBy(1_000L)
        runCurrent()
        assertThat(vm.state.value.status).isEqualTo(StopwatchStatus.RUNNING)
        assertThat(vm.state.value.elapsedMs).isEqualTo(4_000L)
        assertThat(dataSource.saved).isEqualTo(listOf(start))
    }

    @Test
    fun `actions dispatched before restore finishes are ignored`() = stopwatchTest {
        val vm = createViewModel()
        assertThat(vm.state.value.isLoaded).isFalse()

        vm.onAction(StopwatchAction.OnStartClick)
        runCurrent()

        assertThat(vm.state.value.isLoaded).isTrue()
        assertThat(vm.state.value.status).isEqualTo(StopwatchStatus.IDLE)
        assertThat(dataSource.saved).isEmpty()

        vm.onAction(StopwatchAction.OnStartClick)
        runCurrent()
        assertThat(vm.state.value.status).isEqualTo(StopwatchStatus.RUNNING)
    }

    @Test
    fun `end saves qualifying run emits SessionSaved and updates today summary`() = stopwatchTest {
        val vm = createViewModel()
        runCurrent()

        vm.events.test {
            time.elapsed = 1_000L
            vm.onAction(StopwatchAction.OnStartClick)
            runCurrent()

            time.elapsed = 13_345L
            vm.onAction(StopwatchAction.OnEndClick)
            runCurrent()

            assertThat(awaitItem()).isEqualTo(StopwatchEvent.SessionSaved("12s"))
            cancelAndIgnoreRemainingEvents()
        }

        val state = vm.state.value
        assertThat(state.status).isEqualTo(StopwatchStatus.IDLE)
        assertThat(state.elapsedMs).isEqualTo(0L)
        assertThat(state.todayTotalMs).isEqualTo(12_345L)
        assertThat(state.todaySessionCount).isEqualTo(1)
        assertThat(dataSource.saved.last()).isEqualTo(ActiveStopwatch.Idle)

        val saved = sessions.inserted.single()
        assertThat(saved.startedAtEpochMs).isEqualTo(wallStart)
        assertThat(saved.endedAtEpochMs).isEqualTo(wallStart + 12_345L)
        assertThat(saved.durationMs).isEqualTo(12_345L)
    }

    @Test
    fun `end discards run shorter than one second without saving or emitting`() = stopwatchTest {
        val vm = createViewModel()
        runCurrent()

        vm.events.test {
            time.elapsed = 5_000L
            vm.onAction(StopwatchAction.OnStartClick)
            runCurrent()

            time.elapsed = 5_999L
            vm.onAction(StopwatchAction.OnEndClick)
            runCurrent()

            expectNoEvents()
        }

        assertThat(vm.state.value.status).isEqualTo(StopwatchStatus.IDLE)
        assertThat(sessions.inserted).isEmpty()
        assertThat(vm.state.value.todaySessionCount).isEqualTo(0)
    }

    @Test
    fun `end saves exact one-second run`() = stopwatchTest {
        val vm = createViewModel()
        runCurrent()

        vm.events.test {
            time.elapsed = 5_000L
            vm.onAction(StopwatchAction.OnStartClick)
            runCurrent()

            time.elapsed = 6_000L
            vm.onAction(StopwatchAction.OnEndClick)
            runCurrent()

            assertThat(awaitItem()).isEqualTo(StopwatchEvent.SessionSaved("1s"))
            cancelAndIgnoreRemainingEvents()
        }
        assertThat(sessions.inserted.single().durationMs).isEqualTo(1_000L)
    }

    @Test
    fun `end failure keeps stopwatch paused instead of losing elapsed time and emits ShowError`() = stopwatchTest {
        sessions.insertError = DataError.Local.DISK_FULL
        val vm = createViewModel()
        runCurrent()

        vm.events.test {
            time.elapsed = 5_000L
            vm.onAction(StopwatchAction.OnStartClick)
            runCurrent()

            time.elapsed = 7_000L
            vm.onAction(StopwatchAction.OnEndClick)
            runCurrent()

            val event = awaitItem()
            assertThat(event).isInstanceOf<StopwatchEvent.ShowError>()
            val msg = (event as StopwatchEvent.ShowError).message as UiText.StringResource
            assertThat(msg.id).isEqualTo(CorePresR.string.error_local_disk_full)
            cancelAndIgnoreRemainingEvents()
        }

        assertThat(vm.state.value.status).isEqualTo(StopwatchStatus.PAUSED)
        assertThat(vm.state.value.elapsedMs).isEqualTo(2_000L)
        assertThat(dataSource.saved.last().status).isEqualTo(StopwatchStatus.PAUSED)
        assertThat(dataSource.saved.last().accumulatedMs).isEqualTo(2_000L)
    }

    @Test
    fun `pausing ui visibility stops ticker and resuming catches up elapsed time`() = stopwatchTest {
        val vm = createViewModel()
        runCurrent()

        time.elapsed = 1_000L
        vm.onAction(StopwatchAction.OnStartClick)
        runCurrent()

        vm.setUiVisible(false)
        time.elapsed = 15_000L
        advanceTimeBy(5_000L)
        runCurrent()
        assertThat(vm.state.value.elapsedMs).isEqualTo(0L)

        vm.setUiVisible(true)
        assertThat(vm.state.value.elapsedMs).isEqualTo(14_000L)
        assertThat(vm.state.value.formattedElapsed).isEqualTo("00:00:14")
    }

    @Test
    fun `end and reset when idle are no-ops`() = stopwatchTest {
        val vm = createViewModel()
        runCurrent()

        vm.onAction(StopwatchAction.OnEndClick)
        vm.onAction(StopwatchAction.OnResetClick)
        runCurrent()

        assertThat(vm.state.value.status).isEqualTo(StopwatchStatus.IDLE)
        assertThat(dataSource.saved).isEmpty()
        assertThat(sessions.insertCalls).isEqualTo(0)
    }

    @Test
    fun `externally paused stopwatch mirrors state and resumes with original start time`() = stopwatchTest {
        val vm = createViewModel()
        runCurrent()

        vm.events.test {
            time.elapsed = 1_000L
            vm.onAction(StopwatchAction.OnStartClick)
            runCurrent()

            // Pause arrives from the home-screen widget, not from this ViewModel.
            time.elapsed = 4_000L
            dataSource.publishExternal(
                ActiveStopwatch(
                    status = StopwatchStatus.PAUSED,
                    accumulatedMs = 3_000L,
                    startedAtEpochMs = wallStart,
                    runningSinceElapsedMs = 0L,
                ),
            )
            runCurrent()
            assertThat(vm.state.value.status).isEqualTo(StopwatchStatus.PAUSED)
            assertThat(vm.state.value.elapsedMs).isEqualTo(3_000L)

            // While paused time does not advance.
            time.elapsed = 8_000L
            advanceTimeBy(1_000L)
            runCurrent()
            assertThat(vm.state.value.elapsedMs).isEqualTo(3_000L)

            // The primary button resumes a paused stopwatch.
            time.wall = wallStart + 120_000L
            time.elapsed = 9_000L
            vm.onAction(StopwatchAction.OnStartClick)
            runCurrent()
            assertThat(vm.state.value.status).isEqualTo(StopwatchStatus.RUNNING)
            val resume = ActiveStopwatch(
                status = StopwatchStatus.RUNNING,
                accumulatedMs = 3_000L,
                startedAtEpochMs = wallStart,
                runningSinceElapsedMs = 9_000L,
            )
            assertThat(dataSource.saved.last()).isEqualTo(resume)

            time.elapsed = 11_500L
            vm.onAction(StopwatchAction.OnEndClick)
            runCurrent()

            assertThat(awaitItem()).isEqualTo(StopwatchEvent.SessionSaved("6s"))
            cancelAndIgnoreRemainingEvents()
        }

        val saved = sessions.inserted.single()
        assertThat(saved.startedAtEpochMs).isEqualTo(wallStart)
        assertThat(saved.durationMs).isEqualTo(5_500L)
        assertThat(saved.endedAtEpochMs).isEqualTo(wallStart + 5_500L)
    }

    @Test
    fun `reset clears running stopwatch without saving or emitting`() = stopwatchTest {
        val vm = createViewModel()
        runCurrent()

        vm.events.test {
            time.elapsed = 1_000L
            vm.onAction(StopwatchAction.OnStartClick)
            runCurrent()

            time.elapsed = 13_345L
            vm.onAction(StopwatchAction.OnResetClick)
            runCurrent()

            expectNoEvents()
        }

        assertThat(vm.state.value.status).isEqualTo(StopwatchStatus.IDLE)
        assertThat(vm.state.value.elapsedMs).isEqualTo(0L)
        assertThat(dataSource.saved.last()).isEqualTo(ActiveStopwatch.Idle)
        assertThat(sessions.inserted).isEmpty()
    }

    // ---------------------------------------------------------------- fakes

    private class FakeTimeSource(var elapsed: Long, var wall: Long) : TimeSource {
        override fun elapsedRealtime(): Long = elapsed
        override fun currentTimeMillis(): Long = wall
    }

    private class FakeActiveStopwatchDataSource(
        var initial: ActiveStopwatch = ActiveStopwatch.Idle,
    ) : ActiveStopwatchLocalDataSource {
        val saved = mutableListOf<ActiveStopwatch>()
        private val activeFlow = MutableStateFlow(initial)
        var loadError: DataError.Local? = null

        override val activeStopwatch: Flow<ActiveStopwatch> = activeFlow

        override suspend fun load(nowElapsedMs: Long, nowEpochMs: Long): Result<ActiveStopwatch, DataError.Local> {
            loadError?.let { return Result.Error(it) }
            val sanitized = initial.sanitized(nowElapsedMs, nowEpochMs)
            initial = sanitized
            activeFlow.value = sanitized
            return Result.Success(sanitized)
        }

        override suspend fun save(stopwatch: ActiveStopwatch): EmptyResult<DataError.Local> {
            saved += stopwatch
            initial = stopwatch
            activeFlow.value = stopwatch
            return Result.Success(Unit)
        }

        override suspend fun update(
            nowElapsedMs: Long,
            nowEpochMs: Long,
            transform: (current: ActiveStopwatch) -> ActiveStopwatch,
        ): Result<ActiveStopwatch, DataError.Local> {
            val next = transform(initial.sanitized(nowElapsedMs, nowEpochMs))
            save(next)
            return Result.Success(next)
        }

        fun publishExternal(stopwatch: ActiveStopwatch) {
            initial = stopwatch
            activeFlow.value = stopwatch
        }
    }

    private class FakeSessionLocalDataSource : SessionLocalDataSource {
        val inserted = mutableListOf<StopwatchSession>()
        var insertCalls: Int = 0
            private set
        var insertError: DataError.Local? = null
        private val sessions = MutableStateFlow<List<StopwatchSession>>(emptyList())
        private var nextId = 1L

        override fun observeSessionsInRange(startEpochMs: Long, endEpochMs: Long): Flow<List<StopwatchSession>> =
            sessions.map { rows -> rows.filter { it.startedAtEpochMs in startEpochMs until endEpochMs } }

        override fun observeAllSessions(): Flow<List<StopwatchSession>> = sessions

        override suspend fun insertSession(session: StopwatchSession): Result<Long, DataError.Local> {
            insertCalls += 1
            insertError?.let { return Result.Error(it) }
            val stored = session.copy(id = nextId++)
            inserted += stored
            sessions.value = (sessions.value + stored).sortedByDescending { it.startedAtEpochMs }
            return Result.Success(stored.id)
        }

        override suspend fun getAllSessions(): Result<List<StopwatchSession>, DataError.Local> =
            Result.Success(sessions.value)

        override suspend fun replaceAllSessions(sessions: List<StopwatchSession>): EmptyResult<DataError.Local> {
            this.sessions.value = sessions.sortedByDescending { it.startedAtEpochMs }
            return Result.Success(Unit)
        }

        override suspend fun deleteSession(id: Long): EmptyResult<DataError.Local> {
            sessions.value = sessions.value.filterNot { it.id == id }
            return Result.Success(Unit)
        }

        override suspend fun updateSession(session: StopwatchSession): EmptyResult<DataError.Local> {
            sessions.value = sessions.value
                .map { if (it.id == session.id) session else it }
                .sortedByDescending { it.startedAtEpochMs }
            return Result.Success(Unit)
        }
    }
}
