package com.amarpomo.app.domain.repository

import com.amarpomo.app.domain.model.ActiveStopwatch

interface ActiveStopwatchStore {
    /** Loads the persisted stopwatch and sanitizes it against the current clocks. */
    suspend fun load(nowElapsedMs: Long, nowEpochMs: Long): ActiveStopwatch

    suspend fun save(stopwatch: ActiveStopwatch)
}
