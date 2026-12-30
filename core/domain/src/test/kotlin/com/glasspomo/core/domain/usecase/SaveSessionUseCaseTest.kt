package com.glasspomo.core.domain.usecase

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNull
import com.glasspomo.core.domain.TimeSource
import com.glasspomo.core.domain.datasource.SessionLocalDataSource
import com.glasspomo.core.domain.model.StopwatchSession
import com.glasspomo.core.domain.util.DataError
import com.glasspomo.core.domain.util.EmptyResult
import com.glasspomo.core.domain.util.Result
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class SaveSessionUseCaseTest {

    @Test
    fun `runs shorter than 1000ms are discarded without calling data source`() = runTest {
        val repo = FakeSessionDataSource()
        val useCase = SaveSessionUseCase(repo, FakeTimeSource(wall = 10_000L))

        val result = useCase(startedAtEpochMs = 5_000L, durationMs = 999L)

        assertThat(result).isEqualTo(Result.Success(null))
        assertThat(repo.inserted.size).isEqualTo(0)
    }

    @Test
    fun `runs of at least 1000ms are persisted and return row id`() = runTest {
        val repo = FakeSessionDataSource()
        val useCase = SaveSessionUseCase(repo, FakeTimeSource(wall = 10_000L))

        val result = useCase(startedAtEpochMs = 5_000L, durationMs = 1_000L)

        assertThat(result).isEqualTo(Result.Success(1L))
        assertThat(repo.inserted.single().endedAtEpochMs).isEqualTo(6_000L)
    }

    @Test
    fun `missing startedAt falls back to injected TimeSource`() = runTest {
        val repo = FakeSessionDataSource()
        val useCase = SaveSessionUseCase(repo, FakeTimeSource(wall = 50_000L))

        useCase(startedAtEpochMs = 0L, durationMs = 5_000L)

        assertThat(repo.inserted.single().startedAtEpochMs).isEqualTo(45_000L)
    }

    @Test
    fun `storage failure propagates typed DataError`() = runTest {
        val repo = FakeSessionDataSource().apply { insertError = DataError.Local.DISK_FULL }
        val useCase = SaveSessionUseCase(repo, FakeTimeSource(wall = 10_000L))

        val result = useCase(startedAtEpochMs = 1_000L, durationMs = 2_000L)

        assertThat(result).isInstanceOf(Result.Error::class)
        assertThat((result as Result.Error).error).isEqualTo(DataError.Local.DISK_FULL)
    }

    private class FakeTimeSource(private val wall: Long) : TimeSource {
        override fun elapsedRealtime(): Long = 0L
        override fun currentTimeMillis(): Long = wall
    }

    private class FakeSessionDataSource : SessionLocalDataSource {
        val inserted = mutableListOf<StopwatchSession>()
        var insertError: DataError.Local? = null
        private var nextId = 1L

        override fun observeSessionsInRange(startEpochMs: Long, endEpochMs: Long): Flow<List<StopwatchSession>> =
            MutableStateFlow(emptyList())

        override fun observeAllSessions(): Flow<List<StopwatchSession>> = MutableStateFlow(emptyList())

        override suspend fun insertSession(session: StopwatchSession): Result<Long, DataError.Local> {
            insertError?.let { return Result.Error(it) }
            val saved = session.copy(id = nextId++)
            inserted += saved
            return Result.Success(saved.id)
        }

        override suspend fun getAllSessions(): Result<List<StopwatchSession>, DataError.Local> =
            Result.Success(inserted.toList())

        override suspend fun replaceAllSessions(sessions: List<StopwatchSession>): EmptyResult<DataError.Local> =
            Result.Success(Unit)

        override suspend fun deleteSession(id: Long): EmptyResult<DataError.Local> =
            Result.Success(Unit)

        override suspend fun updateSession(session: StopwatchSession): EmptyResult<DataError.Local> =
            Result.Success(Unit)
    }
}
