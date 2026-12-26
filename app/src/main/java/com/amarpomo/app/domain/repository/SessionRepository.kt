package com.amarpomo.app.domain.repository

import com.amarpomo.app.domain.model.StopwatchSession
import kotlinx.coroutines.flow.Flow

interface SessionRepository {
    /** Sessions whose start time lies in `[startEpochMs, endEpochMs)`, newest first. */
    fun observeSessionsInRange(startEpochMs: Long, endEpochMs: Long): Flow<List<StopwatchSession>>

    /** Every saved session, newest first. */
    fun observeAllSessions(): Flow<List<StopwatchSession>>

    suspend fun addSession(session: StopwatchSession): Long

    /** Every session, newest first — used for exporting a backup. */
    suspend fun exportSessions(): List<StopwatchSession>

    /** Replace the entire session table with the given sessions (import/restore). */
    suspend fun replaceAllSessions(sessions: List<StopwatchSession>)
}
