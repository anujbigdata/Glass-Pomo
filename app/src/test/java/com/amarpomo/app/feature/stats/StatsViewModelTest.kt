package com.amarpomo.app.feature.stats

import androidx.lifecycle.ViewModelStore
import com.amarpomo.app.domain.model.StatsPeriod
import com.amarpomo.app.domain.model.StopwatchSession
import com.amarpomo.app.domain.repository.SessionRepository
import com.amarpomo.app.domain.usecase.ObserveStatsUseCase
import com.amarpomo.app.domain.usecase.SessionBackupUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.time.Duration.Companion.seconds

/**
 * Stats screen reducer tests. "Now" is Saturday 2026-12-26 12:00 UTC, so the current
 * ISO week is Mon Dec 21 – Sun Dec 27. Fixture sessions:
 *
 *  - Tue Dec 22 10:00, 10 min  (current week)
 *  - Thu Dec 24 09:00, 30 min  (current week, weekly best)
 *  - Sat Dec 26 08:00, 15 min  (current week + today)
 *  - Sun Dec 20 21:00, 20 min  (previous week)
 *  - Thu Dec 10 11:00,  5 min  (week of Dec 7)
 */
@OptIn(ExperimentalCoroutinesApi::class)
class StatsViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val utc: ZoneId = ZoneOffset.UTC
    private val clock: Clock = Clock.fixed(
        LocalDateTime.of(2026, 12, 26, 12, 0).toInstant(ZoneOffset.UTC),
        utc,
    )

    private lateinit var sessions: FakeSessionRepository
    private val viewModels = ViewModelStore()
    private var viewModelCount = 0

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        sessions = FakeSessionRepository(
            listOf(
                session(1L, "2026-12-22T10:00", MINUTE * 10),
                session(2L, "2026-12-24T09:00", MINUTE * 30),
                session(3L, "2026-12-26T08:00", MINUTE * 15),
                session(4L, "2026-12-20T21:00", MINUTE * 20),
                session(5L, "2026-12-10T11:00", MINUTE * 5),
            ),
        )
    }

    @After
    fun tearDown() {
        viewModels.clear()
        Dispatchers.resetMain()
    }

    private fun statsTest(body: suspend TestScope.() -> Unit) = runTest(timeout = 20.seconds) {
        try {
            body()
        } finally {
            viewModels.clear()
        }
    }

    private fun session(id: Long, startLocal: String, durationMs: Long): StopwatchSession {
        val start = LocalDateTime.parse(startLocal).toInstant(ZoneOffset.UTC).toEpochMilli()
        return StopwatchSession(
            id = id,
            startedAtEpochMs = start,
            endedAtEpochMs = start + durationMs,
            durationMs = durationMs,
        )
    }

    private fun countOccurrences(text: String, token: String): Int {
        var count = 0
        var index = 0
        while (true) {
            index = text.indexOf(token, index)
            if (index < 0) break
            count++
            index += token.length
        }
        return count
    }

    private fun TestScope.createViewModel(): StatsViewModel {
        val viewModel = StatsViewModel(
            observeStats = ObserveStatsUseCase(sessions, utc, clock),
            sessionBackup = SessionBackupUseCase(sessions),
        )
        viewModels.put("vm-${viewModelCount++}", viewModel)
        advanceUntilIdle()
        return viewModel
    }

    // ---------------------------------------------------------------- initial state

    @Test
    fun initialState_observesTheCurrentIsoWeek() = statsTest {
        val vm = createViewModel()
        val state = vm.state.value

        assertEquals(StatsPeriod.WEEKLY, state.period)
        assertEquals(LocalDate.of(2026, 12, 21), state.anchor) // Monday of the current week
        assertNull(state.selectedBucketIndex)

        val snapshot = requireNotNull(state.snapshot)
        assertEquals(StatsPeriod.WEEKLY, snapshot.period)
        assertEquals(7, snapshot.buckets.size)
        assertEquals(55 * MINUTE, snapshot.totalMs) // 10 + 30 + 15 min
        assertEquals(3, snapshot.sessionCount)
        assertEquals("Dec 21 – 27, 2026", snapshot.rangeTitle)
        assertTrue(snapshot.isCurrentPeriod)
        assertFalse(snapshot.canGoNext)
        // Newest first, and sessions from other weeks are excluded.
        assertEquals(listOf(3L, 2L, 1L), snapshot.sessions.map { it.id })
        // Thursday (30 min) is the best bucket; bucket 1 is Tuesday.
        assertEquals(3, snapshot.bestBucketIndex)
        assertEquals(MINUTE * 10, snapshot.buckets[1].totalMs)
        assertEquals("Tue, Dec 22", snapshot.buckets[1].title)
    }

    // ---------------------------------------------------------------- period switching

    @Test
    fun selectPeriod_reanchorsToToday_andClearsBucketSelection() = statsTest {
        val vm = createViewModel()

        vm.onIntent(StatsIntent.SelectBucket(1))
        advanceUntilIdle()
        assertEquals(1, vm.state.value.selectedBucketIndex)

        vm.onIntent(StatsIntent.SelectPeriod(StatsPeriod.DAILY))
        advanceUntilIdle()

        val state = vm.state.value
        assertEquals(StatsPeriod.DAILY, state.period)
        assertEquals(LocalDate.of(2026, 12, 26), state.anchor)
        assertNull(state.selectedBucketIndex)

        val snapshot = requireNotNull(state.snapshot)
        assertEquals(StatsPeriod.DAILY, snapshot.period)
        assertEquals(24, snapshot.buckets.size)
        assertEquals(15 * MINUTE, snapshot.totalMs) // only today's 08:00 session
        assertEquals(1, snapshot.sessionCount)
        assertEquals("Today", snapshot.rangeTitle)
        assertEquals(8, snapshot.buckets.indexOfFirst { it.totalMs > 0L })
        assertTrue(snapshot.isCurrentPeriod)
    }

    @Test
    fun selectingTheSamePeriodAgain_returnsToTheCurrentRangeAndDropsSelection() = statsTest {
        val vm = createViewModel()
        vm.onIntent(StatsIntent.Previous)
        advanceUntilIdle()
        vm.onIntent(StatsIntent.SelectBucket(6))
        advanceUntilIdle()
        assertEquals(LocalDate.of(2026, 12, 14), vm.state.value.anchor)
        assertEquals(6, vm.state.value.selectedBucketIndex)

        vm.onIntent(StatsIntent.SelectPeriod(StatsPeriod.WEEKLY))
        advanceUntilIdle()

        assertEquals(LocalDate.of(2026, 12, 21), vm.state.value.anchor)
        assertNull(vm.state.value.selectedBucketIndex)
        assertEquals(55 * MINUTE, vm.state.value.snapshot?.totalMs)
    }

    // ---------------------------------------------------------------- navigation

    @Test
    fun previousAndNext_stepWeekByWeek_andNextStopsAtTheCurrentWeek() = statsTest {
        val vm = createViewModel()

        vm.onIntent(StatsIntent.Previous)
        advanceUntilIdle()
        var state = vm.state.value
        assertEquals(LocalDate.of(2026, 12, 14), state.anchor)
        var snapshot = requireNotNull(state.snapshot)
        assertEquals(20 * MINUTE, snapshot.totalMs) // Sun Dec 20 only
        assertEquals(listOf(4L), snapshot.sessions.map { it.id })
        assertTrue(snapshot.canGoNext)
        assertFalse(snapshot.isCurrentPeriod)

        vm.onIntent(StatsIntent.Previous)
        advanceUntilIdle()
        state = vm.state.value
        assertEquals(LocalDate.of(2026, 12, 7), state.anchor)
        snapshot = requireNotNull(state.snapshot)
        assertEquals(5 * MINUTE, snapshot.totalMs) // Thu Dec 10
        assertTrue(snapshot.canGoNext)

        vm.onIntent(StatsIntent.Next)
        advanceUntilIdle()
        assertEquals(LocalDate.of(2026, 12, 14), vm.state.value.anchor)

        vm.onIntent(StatsIntent.Next)
        advanceUntilIdle()
        state = vm.state.value
        assertEquals(LocalDate.of(2026, 12, 21), state.anchor)
        snapshot = requireNotNull(state.snapshot)
        assertTrue(snapshot.isCurrentPeriod)
        assertFalse(snapshot.canGoNext)

        // Next on the current week is a no-op: it must never navigate into the future.
        vm.onIntent(StatsIntent.Next)
        advanceUntilIdle()
        assertEquals(LocalDate.of(2026, 12, 21), vm.state.value.anchor)
        assertEquals(55 * MINUTE, vm.state.value.snapshot?.totalMs)
    }

    @Test
    fun navigation_clearsTheSelectedBucket() = statsTest {
        val vm = createViewModel()
        vm.onIntent(StatsIntent.SelectBucket(3))
        advanceUntilIdle()
        assertEquals(3, vm.state.value.selectedBucketIndex)

        vm.onIntent(StatsIntent.Previous)
        advanceUntilIdle()
        assertNull(vm.state.value.selectedBucketIndex)
    }

    @Test
    fun jumpToNow_returnsToTheCurrentPeriod_andClearsSelection() = statsTest {
        val vm = createViewModel()
        vm.onIntent(StatsIntent.Previous)
        advanceUntilIdle()
        vm.onIntent(StatsIntent.Previous)
        advanceUntilIdle()
        vm.onIntent(StatsIntent.SelectBucket(6))
        advanceUntilIdle()
        assertEquals(LocalDate.of(2026, 12, 7), vm.state.value.anchor)
        assertEquals(6, vm.state.value.selectedBucketIndex)

        vm.onIntent(StatsIntent.JumpToNow)
        advanceUntilIdle()

        val state = vm.state.value
        assertEquals(LocalDate.of(2026, 12, 21), state.anchor)
        assertNull(state.selectedBucketIndex)
        assertTrue(requireNotNull(state.snapshot).isCurrentPeriod)
    }

    @Test
    fun jumpToNow_whenAlreadyCurrent_clearsSelectionWithoutMovingAnchor() = statsTest {
        val vm = createViewModel()
        vm.onIntent(StatsIntent.SelectBucket(3))
        advanceUntilIdle()

        vm.onIntent(StatsIntent.JumpToNow)
        advanceUntilIdle()

        // The query is identical, so no re-subscription happens; the explicit anchor/selection
        // update still clears the inspected bucket.
        assertEquals(LocalDate.of(2026, 12, 21), vm.state.value.anchor)
        assertNull(vm.state.value.selectedBucketIndex)
        assertEquals(55 * MINUTE, vm.state.value.snapshot?.totalMs)
    }

    // ---------------------------------------------------------------- bucket selection

    @Test
    fun selectBucket_togglesTheSameIndex_andIgnoresOutOfRangeIndices() = statsTest {
        val vm = createViewModel()

        vm.onIntent(StatsIntent.SelectBucket(3))
        advanceUntilIdle()
        assertEquals(3, vm.state.value.selectedBucketIndex)
        assertEquals("Thu, Dec 24", vm.state.value.selectedBucket?.title)
        assertEquals(30 * MINUTE, vm.state.value.selectedBucket?.totalMs)

        vm.onIntent(StatsIntent.SelectBucket(3))
        advanceUntilIdle()
        assertNull(vm.state.value.selectedBucketIndex)

        vm.onIntent(StatsIntent.SelectBucket(-1))
        advanceUntilIdle()
        assertNull(vm.state.value.selectedBucketIndex)

        vm.onIntent(StatsIntent.SelectBucket(7)) // valid indices are 0..6
        advanceUntilIdle()
        assertNull(vm.state.value.selectedBucketIndex)
    }

    // ---------------------------------------------------------------- all-time

    @Test
    fun allTime_showsMonthlyBucketsAndEverySession_andIgnoresNavigation() = statsTest {
        val vm = createViewModel()

        vm.onIntent(StatsIntent.SelectPeriod(StatsPeriod.ALL_TIME))
        advanceUntilIdle()
        var state = vm.state.value
        assertEquals(StatsPeriod.ALL_TIME, state.period)
        assertEquals(LocalDate.of(2026, 12, 26), state.anchor)

        var snapshot = requireNotNull(state.snapshot)
        assertEquals(StatsPeriod.ALL_TIME, snapshot.period)
        assertEquals(80 * MINUTE, snapshot.totalMs) // 10 + 30 + 15 + 20 + 5
        assertEquals(5, snapshot.sessionCount)
        assertEquals(listOf(3L, 2L, 1L, 4L, 5L), snapshot.sessions.map { it.id })
        // All fixture sessions fall in December 2026 → a single monthly bucket.
        assertEquals(1, snapshot.buckets.size)
        assertEquals("Dec", snapshot.buckets.single().label)
        assertEquals("December 2026", snapshot.buckets.single().title)
        assertEquals(80 * MINUTE, snapshot.buckets.single().totalMs)
        assertEquals("Since Dec 2026", snapshot.rangeSubtitle)
        assertTrue(snapshot.isCurrentPeriod)
        assertFalse(snapshot.canGoNext)

        // Navigation intents do nothing in All-time.
        vm.onIntent(StatsIntent.Previous)
        vm.onIntent(StatsIntent.Next)
        vm.onIntent(StatsIntent.JumpToNow)
        advanceUntilIdle()
        state = vm.state.value
        assertEquals(StatsPeriod.ALL_TIME, state.period)
        assertEquals(LocalDate.of(2026, 12, 26), state.anchor)
        snapshot = requireNotNull(state.snapshot)
        assertEquals(80 * MINUTE, snapshot.totalMs)

        // Bucket selection still works on the single monthly bucket.
        vm.onIntent(StatsIntent.SelectBucket(0))
        advanceUntilIdle()
        assertEquals(0, vm.state.value.selectedBucketIndex)
        assertEquals("December 2026", vm.state.value.selectedBucket?.title)
    }

    @Test
    fun emptyRange_hasZeroTotalsAndNoBestBucket_butBucketsRemainSelectable() = statsTest {
        sessions.replaceWith(emptyList())
        val vm = createViewModel()

        val snapshot = requireNotNull(vm.state.value.snapshot)
        assertEquals(0L, snapshot.totalMs)
        assertEquals(0, snapshot.sessionCount)
        assertNull(snapshot.bestBucketIndex)
        assertTrue(snapshot.buckets.all { it.totalMs == 0L })

        vm.onIntent(StatsIntent.SelectBucket(0))
        advanceUntilIdle()
        // Selecting an existing (empty) bucket is allowed; it just shows "No sessions".
        assertEquals(0, vm.state.value.selectedBucketIndex)
        assertEquals(0L, vm.state.value.selectedBucket?.totalMs)

        vm.onIntent(StatsIntent.SelectBucket(99))
        advanceUntilIdle()
        assertEquals(0, vm.state.value.selectedBucketIndex)
    }

    @Test
    fun repositoryUpdatesFlowIntoTheCurrentSnapshotWithoutResettingPeriodOrAnchor() = statsTest {
        val vm = createViewModel()
        vm.onIntent(StatsIntent.Previous)
        advanceUntilIdle()
        assertEquals(20 * MINUTE, vm.state.value.snapshot?.totalMs)

        // A new session lands in the viewed week (Sat Dec 19) — the snapshot updates live.
        val added = session(6L, "2026-12-19T15:00", MINUTE * 7)
        sessions.add(added)
        advanceUntilIdle()

        val state = vm.state.value
        assertEquals(StatsPeriod.WEEKLY, state.period)
        assertEquals(LocalDate.of(2026, 12, 14), state.anchor)
        val snapshot = requireNotNull(state.snapshot)
        assertEquals(27 * MINUTE, snapshot.totalMs)
        assertEquals(2, snapshot.sessionCount)
        assertEquals(listOf(4L, 6L), snapshot.sessions.map { it.id })
    }

    // ---------------------------------------------------------------- backup

    @Test
    fun exportData_emitsExportReadyContainingAllSessions() = statsTest {
        val vm = createViewModel()
        val effects = mutableListOf<StatsEffect>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.effects.collect { it?.let { effects += it } }
        }

        vm.onIntent(StatsIntent.ExportData)
        advanceUntilIdle()

        val exportReady = effects.filterIsInstance<StatsEffect.ExportReady>().singleOrNull()
        assertNotNull(exportReady)
        val json = requireNotNull(exportReady).json
        assertTrue(json.contains("amarpomo-backup"))
        assertTrue(json.contains("\"version\""))
        assertTrue(json.contains("\"sessions\""))
        // All 5 fixture sessions are present.
        assertEquals(5, countOccurrences(json, "\"durationMs\""))
    }

    @Test
    fun importData_replacesAllSessionsAndEmitsImported() = statsTest {
        val vm = createViewModel()
        val effects = mutableListOf<StatsEffect>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.effects.collect { it?.let { effects += it } }
        }

        val t1 = LocalDateTime.of(2026, 12, 22, 10, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        val t2 = LocalDateTime.of(2026, 12, 24, 9, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        val backupJson = """{
            "format":"amarpomo-backup",
            "version":1,
            "exportedAt":0,
            "sessions":[
                {"startedAt":$t1,"endedAt":${t1 + 1000},"durationMs":1000},
                {"startedAt":$t2,"endedAt":${t2 + 1000},"durationMs":1000}
            ]
        }"""
        vm.onIntent(StatsIntent.ImportData(backupJson))
        advanceUntilIdle()

        val imported = effects.filterIsInstance<StatsEffect.Imported>().singleOrNull()
        assertNotNull(imported)
        assertEquals(2, requireNotNull(imported).sessionCount)

        // The snapshot now reflects the imported (replaced) sessions.
        val snapshot = requireNotNull(vm.state.value.snapshot)
        assertEquals(2, snapshot.sessionCount)
        assertEquals(2000L, snapshot.totalMs)
    }

    @Test
    fun importData_invalidFormat_emitsFailure() = statsTest {
        val vm = createViewModel()
        val effects = mutableListOf<StatsEffect>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.effects.collect { it?.let { effects += it } }
        }

        vm.onIntent(StatsIntent.ImportData("{ not valid json }"))
        advanceUntilIdle()

        val failure = effects.filterIsInstance<StatsEffect.Failure>().singleOrNull()
        assertNotNull(failure)
    }

    // ---------------------------------------------------------------- fakes

    private class FakeSessionRepository(initial: List<StopwatchSession>) : SessionRepository {
        private val rows = MutableStateFlow(initial.sortedByDescending { it.startedAtEpochMs })

        fun replaceWith(list: List<StopwatchSession>) {
            rows.value = list.sortedByDescending { it.startedAtEpochMs }
        }

        fun add(session: StopwatchSession) {
            rows.value = (rows.value + session).sortedByDescending { it.startedAtEpochMs }
        }

        override fun observeSessionsInRange(
            startEpochMs: Long,
            endEpochMs: Long,
        ): Flow<List<StopwatchSession>> = rows.map { list ->
            list.filter { it.startedAtEpochMs in startEpochMs until endEpochMs }
        }

        override fun observeAllSessions(): Flow<List<StopwatchSession>> = rows.map { list -> list }

        override suspend fun addSession(session: StopwatchSession): Long = error("not used")

        override suspend fun exportSessions(): List<StopwatchSession> = rows.value

        override suspend fun replaceAllSessions(sessions: List<StopwatchSession>) {
            rows.value = sessions.sortedByDescending { it.startedAtEpochMs }
        }
    }

    private companion object {
        const val MINUTE = 60_000L
    }
}
