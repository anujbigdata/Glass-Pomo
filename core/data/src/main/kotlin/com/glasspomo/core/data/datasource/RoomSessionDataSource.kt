package com.glasspomo.core.data.datasource

import android.database.sqlite.SQLiteFullException
import com.glasspomo.core.data.mapper.toSessionEntity
import com.glasspomo.core.data.mapper.toStopwatchSession
import com.glasspomo.core.database.SessionDao
import com.glasspomo.core.domain.datasource.SessionLocalDataSource
import com.glasspomo.core.domain.model.StopwatchSession
import com.glasspomo.core.domain.util.DataError
import com.glasspomo.core.domain.util.EmptyResult
import com.glasspomo.core.domain.util.Result
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.coroutines.coroutineContext

class RoomSessionDataSource(
    private val sessionDao: SessionDao,
) : SessionLocalDataSource {

    override fun observeSessionsInRange(
        startEpochMs: Long,
        endEpochMs: Long,
    ): Flow<List<StopwatchSession>> =
        sessionDao.observeInRange(startEpochMs, endEpochMs).map { entities ->
            entities.map { it.toStopwatchSession() }
        }

    override fun observeAllSessions(): Flow<List<StopwatchSession>> =
        sessionDao.observeAll().map { entities ->
            entities.map { it.toStopwatchSession() }
        }

    override suspend fun insertSession(session: StopwatchSession): Result<Long, DataError.Local> {
        return try {
            Result.Success(sessionDao.insert(session.toSessionEntity()))
        } catch (e: SQLiteFullException) {
            Result.Error(DataError.Local.DISK_FULL)
        } catch (e: Exception) {
            coroutineContext.ensureActive()
            Result.Error(DataError.Local.UNKNOWN)
        }
    }

    override suspend fun getAllSessions(): Result<List<StopwatchSession>, DataError.Local> {
        return try {
            Result.Success(sessionDao.loadAll().map { it.toStopwatchSession() })
        } catch (e: Exception) {
            coroutineContext.ensureActive()
            Result.Error(DataError.Local.UNKNOWN)
        }
    }

    override suspend fun deleteSession(id: Long): EmptyResult<DataError.Local> {
        return try {
            sessionDao.deleteById(id)
            Result.Success(Unit)
        } catch (e: Exception) {
            coroutineContext.ensureActive()
            Result.Error(DataError.Local.UNKNOWN)
        }
    }

    override suspend fun updateSession(session: StopwatchSession): EmptyResult<DataError.Local> {
        return try {
            sessionDao.update(session.toSessionEntity())
            Result.Success(Unit)
        } catch (e: SQLiteFullException) {
            Result.Error(DataError.Local.DISK_FULL)
        } catch (e: Exception) {
            coroutineContext.ensureActive()
            Result.Error(DataError.Local.UNKNOWN)
        }
    }

    override suspend fun replaceAllSessions(sessions: List<StopwatchSession>): EmptyResult<DataError.Local> {
        return try {
            sessionDao.replaceAll(
                sessions.map { session ->
                    session.copy(id = 0L).toSessionEntity()
                }
            )
            Result.Success(Unit)
        } catch (e: SQLiteFullException) {
            Result.Error(DataError.Local.DISK_FULL)
        } catch (e: Exception) {
            coroutineContext.ensureActive()
            Result.Error(DataError.Local.UNKNOWN)
        }
    }
}
