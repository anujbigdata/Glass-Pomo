package com.glasspomo.feature.stats.presentation

import androidx.lifecycle.ViewModelStore
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.hasSize
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import com.glasspomo.core.domain.TimeSource
import com.glasspomo.core.domain.datasource.SessionLocalDataSource
import com.glasspomo.core.domain.model.StatsPeriod
import com.glasspomo.core.domain.model.StopwatchSession
import com.glasspomo.core.domain.usecase.ObserveStatsUseCase
import com.glasspomo.core.domain.util.DataError
import com.glasspomo.core.domain.util.EmptyResult
import com.glasspomo.core.domain.util.Result
import com.glasspomo.core.presentation.UiText
import com.glasspomo.feature.stats.domain.datasource.BackupStorageDataSource
import com.glasspomo.feature.stats.domain.error.BackupError
import com.glasspomo.feature.stats.domain.usecase.SessionBackupUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.time.Duration.Companion.seconds

/**
 * Stats ViewModel tests. "Now" is Saturday 2026-12-26 12:00 UTC (ISO week Mon Dec 21 - Sun Dec 27):
 * - Tue Dec 22 10:00, 10 min
 * - Thu Dec 24 09:00, 30 min (weekly best)
 * - Sat Dec 26 08:00, 15 min (today)
 * - Sun Dec 20 21:00, 20 min (previous week)
 * - Thu Dec 10 11:00,  5 min (week of Dec 7)
 */
@OptIn(ExperimentalCoroutinesApi::class)
class StatsViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val utc: ZoneId = ZoneOffset.UTC
    private val nowInstant = LocalDateTime.of(2026, 12, 26, 12, 0).toInstant(ZoneOffset.UTC)
    private val clock: Clock = Clock.fixed(nowInstant, utc)

    private lateinit var sessions: FakeSessionLocalDataSource
    private lateinit var backupStorage: FakeBackupStorageDataSource
    private val viewModels = ViewModelStore()
    private var viewModelCount = 0

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        sessions = FakeSessionLocalDataSource(
            listOf(
                session(1L, "2026-12-22T10:00", MINUTE * 10),
                session(2L, "2026-12-24T09:00", MINUTE * 30),
                session(3L, "2026-12-26T08:00", MINUTE * 15),
                session(4L, "2026-12-20T21:00", MINUTE * 20),
                session(5L, "2026-12-10T11:00", MINUTE * 5),
            ),
        )
        backupStorage = FakeBackupStorageDataSource()
    }

    @AfterEach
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

    private fun createViewModel(): StatsViewModel {
        val viewModel = StatsViewModel(
            observeStats = ObserveStatsUseCase(sessions, utc, clock),
            sessionDataSource = sessions,
            sessionBackup = SessionBackupUseCase(
                sessionDataSource = sessions,
                backupStorage = backupStorage,
                timeSource = FakeTimeSource(nowInstant.toEpochMilli()),
                defaultDispatcher = testDispatcher,
            ),
            defaultDispatcher = testDispatcher,
            uiZone = utc,
        )
        viewModels.put("vm-${viewModelCount++}", viewModel)
        return viewModel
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

    // ---------------------------------------------------------------- initial state & periods

    @Test
    fun `initial state observes the current ISO week`() = statsTest {
        val vm = createViewModel()
        vm.state.test {
            val state = awaitItem()
            assertThat(state.period).isEqualTo(StatsPeriod.WEEKLY)
            assertThat(state.anchor).isEqualTo(LocalDate.of(2026, 12, 21))
            assertThat(state.selectedBucketIndex).isNull()

            val snapshot = state.snapshot
            assertThat(snapshot).isNotNull()
            requireNotNull(snapshot)
            assertThat(snapshot.buckets).hasSize(7)
            assertThat(snapshot.totalFormatted).isEqualTo("55m")
            assertThat(snapshot.sessionCount).isEqualTo(3)
            assertThat(snapshot.rangeTitle).isEqualTo("Dec 21 – 27, 2026")
            assertThat(snapshot.isCurrentPeriod).isTrue()
            assertThat(snapshot.canGoNext).isFalse()
            assertThat(snapshot.sessions.map { it.id }).isEqualTo(listOf(3L, 2L, 1L))
            assertThat(snapshot.bestBucketIndex).isEqualTo(3)
            assertThat(snapshot.buckets[1].totalMs).isEqualTo(MINUTE * 10)
            assertThat(snapshot.buckets[1].title).isEqualTo("Tue, Dec 22")
        }
    }

    @Test
    fun `selecting period reanchors to today and clears bucket selection`() = statsTest {
        val vm = createViewModel()
        vm.state.test {
            awaitItem()

            vm.onAction(StatsAction.OnSelectBucket(1))
            assertThat(awaitItem().selectedBucketIndex).isEqualTo(1)

            vm.onAction(StatsAction.OnSelectPeriod(StatsPeriod.DAILY))
            val daily = awaitItem()
            assertThat(daily.period).isEqualTo(StatsPeriod.DAILY)
            assertThat(daily.anchor).isEqualTo(LocalDate.of(2026, 12, 26))
            assertThat(daily.selectedBucketIndex).isNull()
            val snapshot = requireNotNull(daily.snapshot)
            assertThat(snapshot.buckets).hasSize(24)
            assertThat(snapshot.totalFormatted).isEqualTo("15m")
            assertThat(snapshot.sessionCount).isEqualTo(1)
            assertThat(snapshot.rangeTitle).isEqualTo("Today")
            assertThat(snapshot.buckets.indexOfFirst { it.totalMs > 0L }).isEqualTo(8)
        }
    }

    // ---------------------------------------------------------------- navigation

    @Test
    fun `previous and next navigate week by week and stop at current week`() = statsTest {
        val vm = createViewModel()
        vm.state.test {
            awaitItem()

            vm.onAction(StatsAction.OnPreviousClick)
            val prev1 = awaitItem()
            assertThat(prev1.anchor).isEqualTo(LocalDate.of(2026, 12, 14))
            assertThat(requireNotNull(prev1.snapshot).totalFormatted).isEqualTo("20m")
            assertThat(requireNotNull(prev1.snapshot).canGoNext).isTrue()

            vm.onAction(StatsAction.OnPreviousClick)
            val prev2 = awaitItem()
            assertThat(prev2.anchor).isEqualTo(LocalDate.of(2026, 12, 7))
            assertThat(requireNotNull(prev2.snapshot).totalFormatted).isEqualTo("5m")

            vm.onAction(StatsAction.OnNextClick)
            assertThat(awaitItem().anchor).isEqualTo(LocalDate.of(2026, 12, 14))

            vm.onAction(StatsAction.OnNextClick)
            val current = awaitItem()
            assertThat(current.anchor).isEqualTo(LocalDate.of(2026, 12, 21))
            assertThat(requireNotNull(current.snapshot).canGoNext).isFalse()

            // Further Next is a no-op
            vm.onAction(StatsAction.OnNextClick)
            expectNoEvents()
        }
    }

    @Test
    fun `jump to now returns to current period and clears selection`() = statsTest {
        val vm = createViewModel()
        vm.state.test {
            awaitItem()

            vm.onAction(StatsAction.OnPreviousClick)
            awaitItem()
            vm.onAction(StatsAction.OnSelectBucket(6))
            assertThat(awaitItem().selectedBucketIndex).isEqualTo(6)

            vm.onAction(StatsAction.OnJumpToNowClick)
            val current = awaitItem()
            assertThat(current.anchor).isEqualTo(LocalDate.of(2026, 12, 21))
            assertThat(current.selectedBucketIndex).isNull()
            assertThat(requireNotNull(current.snapshot).isCurrentPeriod).isTrue()
        }
    }

    // ---------------------------------------------------------------- bucket selection & all-time

    @Test
    fun `selectBucket toggles index and ignores out-of-range indices`() = statsTest {
        val vm = createViewModel()
        vm.state.test {
            awaitItem()

            vm.onAction(StatsAction.OnSelectBucket(3))
            val selected = awaitItem()
            assertThat(selected.selectedBucketIndex).isEqualTo(3)
            assertThat(selected.selectedBucket?.title).isEqualTo("Thu, Dec 24")

            vm.onAction(StatsAction.OnSelectBucket(3))
            assertThat(awaitItem().selectedBucketIndex).isNull()

            vm.onAction(StatsAction.OnSelectBucket(-1))
            vm.onAction(StatsAction.OnSelectBucket(7))
            expectNoEvents()
        }
    }

    @Test
    fun `allTime renders monthly buckets across all sessions and ignores navigation`() = statsTest {
        val vm = createViewModel()
        vm.state.test {
            awaitItem()

            vm.onAction(StatsAction.OnSelectPeriod(StatsPeriod.ALL_TIME))
            val allTime = awaitItem()
            val snapshot = requireNotNull(allTime.snapshot)
            assertThat(snapshot.totalFormatted).isEqualTo("1h 20m")
            assertThat(snapshot.sessionCount).isEqualTo(5)
            assertThat(snapshot.buckets).hasSize(1)
            assertThat(snapshot.buckets.single().title).isEqualTo("December 2026")
            assertThat(snapshot.rangeSubtitle).isEqualTo("Since Dec 2026")

            vm.onAction(StatsAction.OnPreviousClick)
            vm.onAction(StatsAction.OnNextClick)
            vm.onAction(StatsAction.OnJumpToNowClick)
            expectNoEvents()
        }
    }

    @Test
    fun `live repository updates refresh current snapshot cleanly`() = statsTest {
        val vm = createViewModel()
        vm.state.test {
            awaitItem()

            vm.onAction(StatsAction.OnPreviousClick)
            assertThat(requireNotNull(awaitItem().snapshot).totalFormatted).isEqualTo("20m")

            sessions.add(session(6L, "2026-12-19T15:00", MINUTE * 7))
            val updated = awaitItem()
            assertThat(updated.anchor).isEqualTo(LocalDate.of(2026, 12, 14))
            assertThat(requireNotNull(updated.snapshot).totalFormatted).isEqualTo("27m")
            assertThat(requireNotNull(updated.snapshot).sessionCount).isEqualTo(2)
        }
    }

    // ---------------------------------------------------------------- backup export / import

    @Test
    fun `exportToUri writes backup file and emits Exported event`() = statsTest {
        val vm = createViewModel()
        vm.events.test {
            vm.onAction(StatsAction.OnExportToUri("content://backup/out.json"))
            assertThat(awaitItem()).isEqualTo(StatsEvent.Exported(5))
            cancelAndIgnoreRemainingEvents()
        }
        assertThat(backupStorage.files["content://backup/out.json"]).isNotNull()
        assertThat(backupStorage.files["content://backup/out.json"]!!).contains("glasspomo-backup")
    }

    @Test
    fun `importFromUri replaces sessions and emits Imported event`() = statsTest {
        val t1 = LocalDateTime.of(2026, 12, 22, 10, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        val t2 = LocalDateTime.of(2026, 12, 24, 9, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        backupStorage.files["content://backup/in.json"] = """{
            "format":"glasspomo-backup",
            "version":1,
            "exportedAt":0,
            "sessions":[
                {"startedAt":$t1,"endedAt":${t1 + 1000},"durationMs":1000},
                {"startedAt":$t2,"endedAt":${t2 + 1000},"durationMs":1000}
            ]
        }"""

        val vm = createViewModel()
        vm.state.test {
            awaitItem()
            vm.events.test {
                vm.onAction(StatsAction.OnImportFromUri("content://backup/in.json"))
                assertThat(awaitItem()).isEqualTo(StatsEvent.Imported(2))
                cancelAndIgnoreRemainingEvents()
            }
            val updated = awaitItem()
            assertThat(requireNotNull(updated.snapshot).sessionCount).isEqualTo(2)
        }
    }

    @Test
    fun `importFromUri error branches emit ShowError with matching string resource`() = statsTest {
        backupStorage.files["content://backup/bad.json"] = "{ invalid"
        val vm = createViewModel()
        vm.events.test {
            vm.onAction(StatsAction.OnImportFromUri("content://backup/bad.json"))
            val malformed = awaitItem()
            assertThat(malformed).isInstanceOf<StatsEvent.ShowError>()
            val msgId = ((malformed as StatsEvent.ShowError).message as UiText.StringResource).id
            assertThat(msgId).isEqualTo(R.string.error_backup_malformed_data)

            backupStorage.writeError = BackupError.STORAGE_WRITE_FAILED
            vm.onAction(StatsAction.OnExportToUri("content://backup/fail.json"))
            val writeFail = awaitItem()
            assertThat(writeFail).isInstanceOf<StatsEvent.ShowError>()
            val writeMsgId = ((writeFail as StatsEvent.ShowError).message as UiText.StringResource).id
            assertThat(writeMsgId).isEqualTo(R.string.error_backup_write_failed)

            backupStorage.readError = BackupError.FILE_TOO_LARGE
            vm.onAction(StatsAction.OnImportFromUri("content://backup/huge.json"))
            val tooLarge = awaitItem()
            assertThat(tooLarge).isInstanceOf<StatsEvent.ShowError>()
            val tooLargeMsgId = ((tooLarge as StatsEvent.ShowError).message as UiText.StringResource).id
            assertThat(tooLargeMsgId).isEqualTo(R.string.error_backup_file_too_large)

            cancelAndIgnoreRemainingEvents()
        }
    }

    // ---------------------------------------------------------------- edit / delete / undo

    @Test
    fun `editing a session updates snapshot and undo restores previous duration`() = statsTest {
        val vm = createViewModel()
        vm.state.test {
            awaitItem()

            vm.onAction(StatsAction.OnSessionLongPress(2L))
            val editing = awaitItem()
            assertThat(editing.editingSessionId).isEqualTo(2L)
            assertThat(editing.editDurationMs).isEqualTo(MINUTE * 30)

            vm.onAction(StatsAction.OnEditDurationDelta(-MINUTE * 5))
            assertThat(awaitItem().editDurationMs).isEqualTo(MINUTE * 25)

            vm.onAction(StatsAction.OnSaveSessionEdit)
            val edited = expectMostRecentItem()
            assertThat(edited.editingSessionId).isNull()
            assertThat(edited.snapshot?.sessions?.first { it.id == 2L }?.durationMs).isEqualTo(MINUTE * 25)
            val undo = edited.undo
            assertThat(undo).isNotNull().isInstanceOf<StatsUndo.SessionEdited>()
            assertThat((undo as StatsUndo.SessionEdited).previous.durationMs).isEqualTo(MINUTE * 30)

            vm.onAction(StatsAction.OnUndoLastAction)
            val restored = expectMostRecentItem()
            assertThat(restored.undo).isNull()
            assertThat(restored.snapshot?.sessions?.first { it.id == 2L }?.durationMs).isEqualTo(MINUTE * 30)
        }
    }

    @Test
    fun `deleting the editing session removes it and undo restores it`() = statsTest {
        val vm = createViewModel()
        vm.state.test {
            awaitItem()

            vm.onAction(StatsAction.OnSessionLongPress(3L))
            awaitItem()
            vm.onAction(StatsAction.OnDeleteEditingSession)

            val deleted = expectMostRecentItem()
            assertThat(deleted.editingSessionId).isNull()
            assertThat(deleted.snapshot?.sessions?.map { it.id }).isEqualTo(listOf(2L, 1L))
            assertThat(deleted.undo).isNotNull().isInstanceOf<StatsUndo.SessionDeleted>()

            vm.onAction(StatsAction.OnUndoLastAction)
            val restored = expectMostRecentItem()
            assertThat(restored.undo).isNull()
            assertThat(restored.snapshot?.sessions?.map { it.id }).isEqualTo(listOf(3L, 2L, 1L))
        }
    }

    @Test
    fun `clearing all history offers undo and restores every session`() = statsTest {
        val vm = createViewModel()
        vm.state.test {
            awaitItem()

            vm.onAction(StatsAction.OnClearAllHistory)

            val cleared = expectMostRecentItem()
            assertThat(cleared.snapshot?.sessionCount).isEqualTo(0)
            val undo = cleared.undo
            assertThat(undo).isNotNull().isInstanceOf<StatsUndo.HistoryCleared>()
            assertThat((undo as StatsUndo.HistoryCleared).sessions).hasSize(5)

            vm.onAction(StatsAction.OnUndoLastAction)
            val restored = expectMostRecentItem()
            assertThat(restored.undo).isNull()
            assertThat(restored.snapshot?.sessionCount).isEqualTo(3)
            assertThat(sessions.all().size).isEqualTo(5)
        }
    }

    // ---------------------------------------------------------------- fakes

    private class FakeTimeSource(private val wall: Long) : TimeSource {
        override fun elapsedRealtime(): Long = 0L
        override fun currentTimeMillis(): Long = wall
    }

    private class FakeBackupStorageDataSource : BackupStorageDataSource {
        val files = mutableMapOf<String, String>()
        var writeError: BackupError? = null
        var readError: BackupError? = null

        override suspend fun writeText(uriString: String, content: String): EmptyResult<BackupError> {
            writeError?.let { return Result.Error(it) }
            files[uriString] = content
            return Result.Success(Unit)
        }

        override suspend fun readText(uriString: String): Result<String, BackupError> {
            readError?.let { return Result.Error(it) }
            val text = files[uriString] ?: return Result.Error(BackupError.STORAGE_READ_FAILED)
            return Result.Success(text)
        }
    }

    private class FakeSessionLocalDataSource(initial: List<StopwatchSession>) : SessionLocalDataSource {
        private val rows = MutableStateFlow(initial.sortedByDescending { it.startedAtEpochMs })

        fun add(session: StopwatchSession) {
            rows.value = (rows.value + session).sortedByDescending { it.startedAtEpochMs }
        }

        fun all(): List<StopwatchSession> = rows.value

        override fun observeSessionsInRange(startEpochMs: Long, endEpochMs: Long): Flow<List<StopwatchSession>> =
            rows.map { list -> list.filter { it.startedAtEpochMs in startEpochMs until endEpochMs } }

        override fun observeAllSessions(): Flow<List<StopwatchSession>> = rows

        override suspend fun insertSession(session: StopwatchSession): Result<Long, DataError.Local> {
            val id = session.id.takeIf { it != 0L } ?: ((rows.value.maxOfOrNull { it.id } ?: 0L) + 1L)
            add(session.copy(id = id))
            return Result.Success(id)
        }

        override suspend fun getAllSessions(): Result<List<StopwatchSession>, DataError.Local> =
            Result.Success(rows.value)

        override suspend fun replaceAllSessions(sessions: List<StopwatchSession>): EmptyResult<DataError.Local> {
            rows.value = sessions.sortedByDescending { it.startedAtEpochMs }
            return Result.Success(Unit)
        }

        override suspend fun deleteSession(id: Long): EmptyResult<DataError.Local> {
            rows.value = rows.value.filterNot { it.id == id }
            return Result.Success(Unit)
        }

        override suspend fun updateSession(session: StopwatchSession): EmptyResult<DataError.Local> {
            rows.value = rows.value
                .map { if (it.id == session.id) session else it }
                .sortedByDescending { it.startedAtEpochMs }
            return Result.Success(Unit)
        }
    }

    private companion object {
        const val MINUTE = 60_000L
    }
}
