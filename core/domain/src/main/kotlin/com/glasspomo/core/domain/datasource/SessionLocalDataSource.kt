package com.glasspomo.core.domain.datasource

import com.glasspomo.core.domain.model.StopwatchSession
import com.glasspomo.core.domain.util.DataError
import com.glasspomo.core.domain.util.EmptyResult
import com.glasspomo.core.domain.util.Result
import kotlinx.coroutines.flow.Flow

interface SessionLocalDataSource {
    /** Sessions whose start time lies in `[startEpochMs, endEpochMs)`, newest first. */
    fun observeSessionsInRange(startEpochMs: Long, endEpochMs: Long): Flow<List<StopwatchSession>>

    /** Every saved session, newest first. */
    fun observeAllSessions(): Flow<List<StopwatchSession>>

    suspend fun insertSession(session: StopwatchSession): Result<Long, DataError.Local>

    /** Every session, newest first — used for exporting a backup. */
    suspend fun getAllSessions(): Result<List<StopwatchSession>, DataError.Local>

    /** Replace the entire session table with the given sessions (import/restore). */
    suspend fun replaceAllSessions(sessions: List<StopwatchSession>): EmptyResult<DataError.Local>

    /** Delete one saved session (used by the Stats delete action). */
    suspend fun deleteSession(id: Long): EmptyResult<DataError.Local>

    /** Update one saved session in place (used by the Stats duration edit). */
    suspend fun updateSession(session: StopwatchSession): EmptyResult<DataError.Local>
}
