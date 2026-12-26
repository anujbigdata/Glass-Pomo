package com.amarpomo.app.data.mapper

import com.amarpomo.app.data.local.SessionEntity
import com.amarpomo.app.domain.model.StopwatchSession

fun SessionEntity.toDomain(): StopwatchSession = StopwatchSession(
    id = id,
    startedAtEpochMs = startedAtEpochMs,
    endedAtEpochMs = endedAtEpochMs,
    durationMs = durationMs,
)

fun StopwatchSession.toEntity(): SessionEntity = SessionEntity(
    id = id,
    startedAtEpochMs = startedAtEpochMs,
    endedAtEpochMs = endedAtEpochMs,
    durationMs = durationMs,
)
