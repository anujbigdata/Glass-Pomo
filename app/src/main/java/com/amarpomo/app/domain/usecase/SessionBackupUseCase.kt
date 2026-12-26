package com.amarpomo.app.domain.usecase

import com.amarpomo.app.domain.model.StopwatchSession
import com.amarpomo.app.domain.repository.SessionRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Versioned JSON backup for stopwatch sessions.
 *
 * Format:
 * {
 *   "format": "amarpomo-backup",
 *   "version": 1,
 *   "exportedAt": <epoch-ms>,
 *   "sessions": [
 *     {"startedAt": <epoch-ms>, "endedAt": <epoch-ms>, "durationMs": <ms>}
 *   ]
 * }
 *
 * Import replaces the entire session table so an exported file restores exactly the
 * sessions it contains (merge would leave stale/duplicate rows behind).
 */
class SessionBackupUseCase(
    private val sessionRepository: SessionRepository,
) {

    companion object {
        const val FORMAT = "amarpomo-backup"
        const val VERSION = 1
    }

    suspend fun exportJson(): String {
        val sessions = sessionRepository.exportSessions()
        return JSONObject()
            .put("format", FORMAT)
            .put("version", VERSION)
            .put("exportedAt", System.currentTimeMillis())
            .put("sessions", sessionsToJsonArray(sessions))
            .toString(2)
    }

    suspend fun importJson(json: String): Int {
        val root = JSONObject(json)
        val format = root.optString("format", null)
        val version = root.optInt("version", -1)
        if (format != FORMAT || version != VERSION) {
            throw IllegalArgumentException("Unsupported Amar Pomo backup format ($format v$version)")
        }
        val sessionsArray = root.getJSONArray("sessions")
        val sessions = mutableListOf<StopwatchSession>()
        for (i in 0 until sessionsArray.length()) {
            val item = sessionsArray.getJSONObject(i)
            sessions += StopwatchSession(
                startedAtEpochMs = item.getLong("startedAt"),
                endedAtEpochMs = item.getLong("endedAt"),
                durationMs = item.getLong("durationMs"),
            )
        }
        sessionRepository.replaceAllSessions(sessions)
        return sessions.size
    }

    private fun sessionsToJsonArray(sessions: List<StopwatchSession>): JSONArray {
        val array = JSONArray()
        sessions.forEach { s ->
            array.put(
                JSONObject()
                    .put("startedAt", s.startedAtEpochMs)
                    .put("endedAt", s.endedAtEpochMs)
                    .put("durationMs", s.durationMs)
            )
        }
        return array
    }
}
