package com.glasspomo.core.domain.model

data class StopwatchSession(
    val id: Long = 0L,
    val startedAtEpochMs: Long,
    val endedAtEpochMs: Long,
    val durationMs: Long,
)
