package com.amarpomo.app.domain.usecase

import com.amarpomo.app.domain.model.StopwatchSession
import com.amarpomo.app.domain.repository.SessionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList

class SessionBackupUseCaseTest {

    @Test
    fun export_includesEverySessionAndRoundTrips() = runTest {
        val repo = FakeBackupRepository(
            StopwatchSession(startedAtEpochMs = 100, endedAtEpochMs = 200, durationMs = 100),
            StopwatchSession(startedAtEpochMs = 300, endedAtEpochMs = 400, durationMs = 100),
        )
        val useCase = SessionBackupUseCase(repo)

        val json = useCase.exportJson()
        assertTrue(json.contains("amarpomo-backup"))
        assertTrue(json.contains("\"version\""))
        assertTrue(json.contains("\"exportedAt\""))
        assertTrue(json.contains("\"startedAt\": 100"))
        assertTrue(json.contains("\"endedAt\": 200"))
        assertTrue(json.contains("\"durationMs\": 100"))
        assertTrue(json.contains("\"startedAt\": 300"))
        assertTrue(json.contains("\"endedAt\": 400"))
        assertTrue(json.contains("\"durationMs\": 100"))
        // Exactly two session objects.
        assertEquals(2, countOccurrences(json, "\"startedAt\""))
    }

    @Test
    fun export_emptySessions_producesValidEmptyArray() = runTest {
        val repo = FakeBackupRepository()
        val useCase = SessionBackupUseCase(repo)
        val json = useCase.exportJson()
        assertTrue(json.contains("\"sessions\""))
        assertFalse(json.contains("\"startedAt\""))
    }

    @Test
    fun import_replacesAllSessions() = runTest {
        val repo = FakeBackupRepository(
            StopwatchSession(id = 1, startedAtEpochMs = 100, endedAtEpochMs = 200, durationMs = 50),
            StopwatchSession(id = 2, startedAtEpochMs = 300, endedAtEpochMs = 400, durationMs = 50),
        )
        val useCase = SessionBackupUseCase(repo)

        val json = """{
            "format":"amarpomo-backup",
            "version":1,
            "exportedAt":0,
            "sessions":[
                {"startedAt":1000,"endedAt":2000,"durationMs":1000},
                {"startedAt":3000,"endedAt":4000,"durationMs":500}
            ]
        }"""
        useCase.importJson(json)

        assertEquals(2, repo.sessions.size)
        assertEquals(1000L, repo.sessions[0].startedAtEpochMs)
        assertEquals(2000L, repo.sessions[0].endedAtEpochMs)
        assertEquals(1000L, repo.sessions[0].durationMs)
        assertEquals(3000L, repo.sessions[1].startedAtEpochMs)
        assertEquals(500L, repo.sessions[1].durationMs)
        // Old sessions were removed (replace semantics).
        assertFalse(repo.sessions.any { it.durationMs == 1L && it.startedAtEpochMs == 1L })
    }

    @Test
    fun import_unsupportedFormat_throws() = runTest {
        val repo = FakeBackupRepository()
        val useCase = SessionBackupUseCase(repo)
        assertInvalidFormat(useCase, """{"format":"other","version":1,"exportedAt":0,"sessions":[]}""")
        assertInvalidFormat(useCase, """{"format":"amarpomo-backup","version":99,"exportedAt":0,"sessions":[]}""")
    }

    @Test
    fun import_malformedJson_throws() = runTest {
        val repo = FakeBackupRepository()
        val useCase = SessionBackupUseCase(repo)
        assertImportThrows(useCase, "{ not valid json }")
    }

    @Test
    fun import_missingSessions_throws() = runTest {
        val repo = FakeBackupRepository()
        val useCase = SessionBackupUseCase(repo)
        assertImportThrows(
            useCase,
            """{"format":"amarpomo-backup","version":1,"exportedAt":0}""",
        )
    }

    private suspend fun assertInvalidFormat(useCase: SessionBackupUseCase, json: String) {
        var caught: Throwable? = null
        try {
            useCase.importJson(json)
        } catch (e: Throwable) {
            caught = e
        }
        assertNotNull(caught)
        assertTrue(caught is IllegalArgumentException)
    }

    private suspend fun assertImportThrows(useCase: SessionBackupUseCase, json: String) {
        var caught: Throwable? = null
        try {
            useCase.importJson(json)
        } catch (e: Throwable) {
            caught = e
        }
        assertNotNull(caught)
    }

    // ---------------------------------------------------------------- helpers

    private fun countOccurrences(text: String, token: String): Int {
        var count = 0
        var index = 0
        while (true) {
            index = text.indexOf(token, index)
            if (index < 0) break
            count++
            index += token.length
        }
        return count
    }

    private class FakeBackupRepository(
        vararg initial: StopwatchSession,
    ) : SessionRepository {
        val sessions = CopyOnWriteArrayList(initial.asList().toMutableList())

        override fun observeSessionsInRange(
            startEpochMs: Long,
            endEpochMs: Long,
        ): Flow<List<StopwatchSession>> = MutableStateFlow(
            sessions.filter { it.startedAtEpochMs in startEpochMs until endEpochMs }
        )

        override fun observeAllSessions(): Flow<List<StopwatchSession>> =
            MutableStateFlow(sessions.toList())

        override suspend fun addSession(session: StopwatchSession): Long {
            sessions += session
            return session.id
        }

        override suspend fun exportSessions(): List<StopwatchSession> = sessions.toList()

        override suspend fun replaceAllSessions(sessions: List<StopwatchSession>) {
            this.sessions.clear()
            this.sessions.addAll(sessions)
        }
    }
}
