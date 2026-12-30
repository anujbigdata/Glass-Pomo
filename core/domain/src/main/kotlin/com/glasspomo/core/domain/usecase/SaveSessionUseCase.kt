package com.glasspomo.core.domain.usecase

import com.glasspomo.core.domain.TimeSource
import com.glasspomo.core.domain.datasource.SessionLocalDataSource
import com.glasspomo.core.domain.model.StopwatchSession
import com.glasspomo.core.domain.util.DataError
import com.glasspomo.core.domain.util.Result

/**
 * Persists a finished stopwatch run. Runs shorter than [MIN_SESSION_DURATION_MS] are
 * discarded silently (returns `Result.Success(null)`). Returns the new row id when saved.
 */
class SaveSessionUseCase(
    private val sessionDataSource: SessionLocalDataSource,
    private val timeSource: TimeSource,
) {
    suspend operator fun invoke(startedAtEpochMs: Long, durationMs: Long): Result<Long?, DataError.Local> {
        if (durationMs < MIN_SESSION_DURATION_MS) return Result.Success(null)
        val safeStart = if (startedAtEpochMs > 0L) {
            startedAtEpochMs
        } else {
            (timeSource.currentTimeMillis() - durationMs).coerceAtLeast(0L)
        }
        val session = StopwatchSession(
            startedAtEpochMs = safeStart,
            endedAtEpochMs = safeStart + durationMs,
            durationMs = durationMs,
        )
        return when (val result = sessionDataSource.insertSession(session)) {
            is Result.Success -> Result.Success(result.data)
            is Result.Error -> Result.Error(result.error)
        }
    }

    companion object {
        const val MIN_SESSION_DURATION_MS = 1_000L
    }
}
