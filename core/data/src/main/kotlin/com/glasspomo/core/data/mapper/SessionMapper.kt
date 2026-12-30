package com.glasspomo.core.data.mapper

import com.glasspomo.core.database.SessionEntity
import com.glasspomo.core.domain.model.StopwatchSession

fun SessionEntity.toStopwatchSession(): StopwatchSession = StopwatchSession(
    id = id,
    startedAtEpochMs = startedAtEpochMs,
    endedAtEpochMs = endedAtEpochMs,
    durationMs = durationMs,
)

fun StopwatchSession.toSessionEntity(): SessionEntity = SessionEntity(
    id = id,
    startedAtEpochMs = startedAtEpochMs,
    endedAtEpochMs = endedAtEpochMs,
    durationMs = durationMs,
)
