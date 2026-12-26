package com.amarpomo.app.data.repository

import com.amarpomo.app.data.local.SessionDao
import com.amarpomo.app.data.mapper.toDomain
import com.amarpomo.app.data.mapper.toEntity
import com.amarpomo.app.domain.model.StopwatchSession
import com.amarpomo.app.domain.repository.SessionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SessionRepositoryImpl(
    private val sessionDao: SessionDao,
) : SessionRepository {

    override fun observeSessionsInRange(startEpochMs: Long, endEpochMs: Long): Flow<List<StopwatchSession>> =
        sessionDao.observeInRange(startEpochMs, endEpochMs).map { entities ->
            entities.map { it.toDomain() }
        }

    override fun observeAllSessions(): Flow<List<StopwatchSession>> =
        sessionDao.observeAll().map { entities ->
            entities.map { it.toDomain() }
        }

    override suspend fun addSession(session: StopwatchSession): Long =
        sessionDao.insert(session.toEntity())
}
