package com.glasspomo.feature.stopwatch.domain.datasource

import com.glasspomo.core.domain.util.DataError
import com.glasspomo.core.domain.util.EmptyResult
import com.glasspomo.core.domain.util.Result
import com.glasspomo.feature.stopwatch.domain.model.ActiveStopwatch
import kotlinx.coroutines.flow.Flow

interface ActiveStopwatchLocalDataSource {
    /** Live persisted stopwatch state so UI, service, and widget stay in sync. */
    val activeStopwatch: Flow<ActiveStopwatch>

    suspend fun load(nowElapsedMs: Long, nowEpochMs: Long): Result<ActiveStopwatch, DataError.Local>
    suspend fun save(stopwatch: ActiveStopwatch): EmptyResult<DataError.Local>

    /**
     * Atomically reads, sanitizes, transforms, and persists the stopwatch.
     * Used by widget actions so rapid taps never race.
     */
    suspend fun update(
        nowElapsedMs: Long,
        nowEpochMs: Long,
        transform: (current: ActiveStopwatch) -> ActiveStopwatch,
    ): Result<ActiveStopwatch, DataError.Local>
}
