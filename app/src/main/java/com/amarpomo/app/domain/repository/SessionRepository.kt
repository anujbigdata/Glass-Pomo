package com.amarpomo.app.domain.repository

import com.amarpomo.app.domain.model.StopwatchSession
import kotlinx.coroutines.flow.Flow

interface SessionRepository {
    /** Sessions whose start time lies in `[startEpochMs, endEpochMs)`, newest first. */
    fun observeSessionsInRange(startEpochMs: Long, endEpochMs: Long): Flow<List<StopwatchSession>>

    /** Every saved session, newest first. */
    fun observeAllSessions(): Flow<List<StopwatchSession>>

    suspend fun addSession(session: StopwatchSession): Long
}
