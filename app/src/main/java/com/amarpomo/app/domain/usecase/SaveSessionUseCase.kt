package com.amarpomo.app.domain.usecase

import com.amarpomo.app.domain.model.StopwatchSession
import com.amarpomo.app.domain.repository.SessionRepository

/**
 * Persists a finished stopwatch run. Runs shorter than [MIN_SESSION_DURATION_MS] are
 * discarded silently (returns `null`). Returns the new row id when saved.
 */
class SaveSessionUseCase(
    private val sessionRepository: SessionRepository,
) {
    suspend operator fun invoke(startedAtEpochMs: Long, durationMs: Long): Long? {
        if (durationMs < MIN_SESSION_DURATION_MS) return null
        val safeStart = if (startedAtEpochMs > 0L) {
            startedAtEpochMs
        } else {
            (System.currentTimeMillis() - durationMs).coerceAtLeast(0L)
        }
        val session = StopwatchSession(
            startedAtEpochMs = safeStart,
            endedAtEpochMs = safeStart + durationMs,
            durationMs = durationMs,
        )
        return sessionRepository.addSession(session)
    }

    companion object {
        const val MIN_SESSION_DURATION_MS = 1_000L
    }
}
