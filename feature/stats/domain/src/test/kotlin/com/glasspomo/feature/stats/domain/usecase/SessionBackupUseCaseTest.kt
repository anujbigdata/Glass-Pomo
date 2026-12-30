package com.glasspomo.feature.stats.domain.usecase

import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.doesNotContain
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import com.glasspomo.core.domain.TimeSource
import com.glasspomo.core.domain.datasource.SettingsLocalDataSource
import com.glasspomo.core.domain.datasource.SessionLocalDataSource
import com.glasspomo.core.domain.model.AppSettingsSnapshot
import com.glasspomo.core.domain.model.AppThemeStyle
import com.glasspomo.core.domain.model.GlassPreferences
import com.glasspomo.core.domain.model.StopwatchSession
import com.glasspomo.core.domain.model.ThemeMode
import com.glasspomo.core.domain.util.DataError
import com.glasspomo.core.domain.util.EmptyResult
import com.glasspomo.core.domain.util.Result
import com.glasspomo.feature.stats.domain.datasource.BackupStorageDataSource
import com.glasspomo.feature.stats.domain.error.BackupError
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import java.util.concurrent.CopyOnWriteArrayList

class SessionBackupUseCaseTest {

    @Test
    fun `exportToJson includes every session and round-trips`() = runTest {
        val dataSource = FakeSessionLocalDataSource(
            StopwatchSession(startedAtEpochMs = 100, endedAtEpochMs = 200, durationMs = 100),
            StopwatchSession(startedAtEpochMs = 300, endedAtEpochMs = 400, durationMs = 100),
        )
        val storage = FakeBackupStorageDataSource()
        val timeSource = FakeTimeSource(wall = 999_999L)
        val useCase = SessionBackupUseCase(dataSource, storage, timeSource)

        val result = useCase.exportToJson()
        assertThat(result).isInstanceOf<Result.Success<Pair<String, Int>>>()
        val (json, count) = (result as Result.Success).data
        assertThat(count).isEqualTo(2)
        assertThat(json).contains("\"format\": \"glasspomo-backup\"")
        assertThat(json).contains("\"version\": 2")
        assertThat(json).contains("\"exportedAt\": 999999")
        assertThat(json).contains("\"startedAt\": 100")
        assertThat(json).contains("\"endedAt\": 200")
        assertThat(json).contains("\"durationMs\": 100")
        assertThat(json).contains("\"startedAt\": 300")
        assertThat(json).contains("\"endedAt\": 400")
        assertThat(countOccurrences(json, "\"startedAt\"")).isEqualTo(2)
    }

    @Test
    fun `version two backup restores the profile appearance glass settings and every session`() = runTest {
        val originalSettings = AppSettingsSnapshot(
            themeMode = ThemeMode.LIGHT,
            themeStyle = AppThemeStyle.OBSIDIAN,
            glassPreferences = GlassPreferences(
                liquidGlassEnabled = false,
                betterPerformanceForGlass = true,
                progressiveBlurEnabled = false,
                glassDiffusion = 0.75f,
            ),
            userName = "Anuj Singh",
        )
        val exportUseCase = SessionBackupUseCase(
            sessionDataSource = FakeSessionLocalDataSource(
                StopwatchSession(startedAtEpochMs = 100, endedAtEpochMs = 2100, durationMs = 2000),
                StopwatchSession(startedAtEpochMs = 300, endedAtEpochMs = 5300, durationMs = 5000),
            ),
            backupStorage = FakeBackupStorageDataSource(),
            timeSource = FakeTimeSource(),
            settingsDataSource = FakeSettingsLocalDataSource(originalSettings),
        )
        val json = (exportUseCase.exportToJson() as Result.Success).data.first
        val targetSessions = FakeSessionLocalDataSource(
            StopwatchSession(id = 99, startedAtEpochMs = 9, endedAtEpochMs = 99, durationMs = 90),
        )
        val targetSettings = FakeSettingsLocalDataSource(AppSettingsSnapshot())
        val importUseCase = SessionBackupUseCase(
            sessionDataSource = targetSessions,
            backupStorage = FakeBackupStorageDataSource(),
            timeSource = FakeTimeSource(),
            settingsDataSource = targetSettings,
        )

        assertThat(importUseCase.importFromJson(json)).isEqualTo(Result.Success(2))
        assertThat(targetSessions.sessions.map { it.durationMs }).isEqualTo(listOf(2000L, 5000L))
        assertThat(targetSettings.snapshot.value).isEqualTo(originalSettings)
    }

    @Test
    fun `version one backup without new fields restores defaults`() = runTest {
        val json = """{
            "format":"glasspomo-backup",
            "version":1,
            "exportedAt":0,
            "profileName":"Legacy",
            "themeStyle":"obsidian",
            "themeMode":"dark",
            "glassPreferences":{
                "liquidGlassEnabled":true,
                "betterPerformanceForGlass":false,
                "progressiveBlurEnabled":true
            },
            "sessions":[]
        }"""
        val targetSettings = FakeSettingsLocalDataSource(AppSettingsSnapshot())
        val useCase = SessionBackupUseCase(
            sessionDataSource = FakeSessionLocalDataSource(),
            backupStorage = FakeBackupStorageDataSource(),
            timeSource = FakeTimeSource(),
            settingsDataSource = targetSettings,
        )

        assertThat(useCase.importFromJson(json)).isEqualTo(Result.Success(0))
        assertThat(targetSettings.snapshot.value.glassPreferences.glassDiffusion).isEqualTo(0.5f)
    }

    @Test
    fun `exportToJson with empty sessions produces valid empty array`() = runTest {
        val dataSource = FakeSessionLocalDataSource()
        val useCase = SessionBackupUseCase(dataSource, FakeBackupStorageDataSource(), FakeTimeSource())

        val result = useCase.exportToJson() as Result.Success
        val (json, count) = result.data
        assertThat(count).isEqualTo(0)
        assertThat(json).contains("\"sessions\": []")
        assertThat(json).doesNotContain("\"startedAt\"")
    }

    @Test
    fun `exportToJson maps database failure to PERSIST_FAILED`() = runTest {
        val dataSource = FakeSessionLocalDataSource().apply {
            getAllError = DataError.Local.UNKNOWN
        }
        val useCase = SessionBackupUseCase(dataSource, FakeBackupStorageDataSource(), FakeTimeSource())

        val result = useCase.exportToJson()
        assertThat(result).isEqualTo(Result.Error(BackupError.PERSIST_FAILED))
    }

    @Test
    fun `exportToUri writes serialized json to storage`() = runTest {
        val dataSource = FakeSessionLocalDataSource(
            StopwatchSession(startedAtEpochMs = 100, endedAtEpochMs = 1100, durationMs = 1000),
        )
        val storage = FakeBackupStorageDataSource()
        val useCase = SessionBackupUseCase(dataSource, storage, FakeTimeSource(wall = 5000L))

        val result = useCase.exportToUri("content://backup/test.json")
        assertThat(result).isEqualTo(Result.Success(1))
        val written = storage.files["content://backup/test.json"]
        assertThat(written).isEqualTo((useCase.exportToJson() as Result.Success).data.first)
    }

    @Test
    fun `exportToUri returns storage write error`() = runTest {
        val dataSource = FakeSessionLocalDataSource()
        val storage = FakeBackupStorageDataSource().apply {
            writeError = BackupError.STORAGE_WRITE_FAILED
        }
        val useCase = SessionBackupUseCase(dataSource, storage, FakeTimeSource())

        val result = useCase.exportToUri("content://backup/readonly.json")
        assertThat(result).isEqualTo(Result.Error(BackupError.STORAGE_WRITE_FAILED))
    }

    @Test
    fun `importFromJson replaces all existing sessions`() = runTest {
        val dataSource = FakeSessionLocalDataSource(
            StopwatchSession(id = 1, startedAtEpochMs = 100, endedAtEpochMs = 200, durationMs = 50),
            StopwatchSession(id = 2, startedAtEpochMs = 300, endedAtEpochMs = 400, durationMs = 50),
        )
        val useCase = SessionBackupUseCase(dataSource, FakeBackupStorageDataSource(), FakeTimeSource())

        val json = """{
            "format":"glasspomo-backup",
            "version":1,
            "exportedAt":0,
            "sessions":[
                {"startedAt":1000,"endedAt":2000,"durationMs":1000},
                {"startedAt":3000,"endedAt":4000,"durationMs":500}
            ]
        }"""
        val result = useCase.importFromJson(json)

        assertThat(result).isEqualTo(Result.Success(2))
        assertThat(dataSource.sessions).hasSize(2)
        assertThat(dataSource.sessions[0].startedAtEpochMs).isEqualTo(1000L)
        assertThat(dataSource.sessions[0].endedAtEpochMs).isEqualTo(2000L)
        assertThat(dataSource.sessions[0].durationMs).isEqualTo(1000L)
        assertThat(dataSource.sessions[1].startedAtEpochMs).isEqualTo(3000L)
        assertThat(dataSource.sessions[1].durationMs).isEqualTo(500L)
        assertThat(dataSource.sessions.any { it.durationMs == 50L }).isFalse()
    }

    @Test
    fun `importFromJson with empty sessions array clears existing sessions`() = runTest {
        val dataSource = FakeSessionLocalDataSource(
            StopwatchSession(id = 1, startedAtEpochMs = 100, endedAtEpochMs = 200, durationMs = 100),
        )
        val useCase = SessionBackupUseCase(dataSource, FakeBackupStorageDataSource(), FakeTimeSource())

        val result = useCase.importFromJson("""{"format":"glasspomo-backup","version":1,"exportedAt":0,"sessions":[]}""")
        assertThat(result).isEqualTo(Result.Success(0))
        assertThat(dataSource.sessions).isEmpty()
    }

    @Test
    fun `importFromJson accepts prior app backup formats`() = runTest {
        val useCase = SessionBackupUseCase(
            FakeSessionLocalDataSource(),
            FakeBackupStorageDataSource(),
            FakeTimeSource(),
        )
        val legacyFormats = listOf("open" + "pomo-backup", "amar" + "pomo-backup")

        legacyFormats.forEach { legacyFormat ->
            val json = """{"format":"$legacyFormat","version":2,"exportedAt":0,"sessions":[]}"""
            assertThat(useCase.importFromJson(json)).isEqualTo(Result.Success(0))
        }
    }

    @Test
    fun `importFromJson with wrong format returns INVALID_FORMAT`() = runTest {
        val useCase = SessionBackupUseCase(FakeSessionLocalDataSource(), FakeBackupStorageDataSource(), FakeTimeSource())
        val result = useCase.importFromJson("""{"format":"other","version":1,"exportedAt":0,"sessions":[]}""")
        assertThat(result).isEqualTo(Result.Error(BackupError.INVALID_FORMAT))
    }

    @Test
    fun `importFromJson with unsupported version returns UNSUPPORTED_VERSION`() = runTest {
        val useCase = SessionBackupUseCase(FakeSessionLocalDataSource(), FakeBackupStorageDataSource(), FakeTimeSource())
        val result = useCase.importFromJson("""{"format":"glasspomo-backup","version":99,"exportedAt":0,"sessions":[]}""")
        assertThat(result).isEqualTo(Result.Error(BackupError.UNSUPPORTED_VERSION))
    }

    @Test
    fun `importFromJson with blank or malformed json or missing fields returns MALFORMED_DATA`() = runTest {
        val useCase = SessionBackupUseCase(FakeSessionLocalDataSource(), FakeBackupStorageDataSource(), FakeTimeSource())

        assertThat(useCase.importFromJson("")).isEqualTo(Result.Error(BackupError.MALFORMED_DATA))
        assertThat(useCase.importFromJson("   ")).isEqualTo(Result.Error(BackupError.MALFORMED_DATA))
        assertThat(useCase.importFromJson("{ not valid json }")).isEqualTo(Result.Error(BackupError.MALFORMED_DATA))
        assertThat(
            useCase.importFromJson("""{"format":"glasspomo-backup","version":1,"exportedAt":0}"""),
        ).isEqualTo(Result.Error(BackupError.MALFORMED_DATA))
    }

    @Test
    fun `importFromJson rejects negative timestamps negative duration and inverted bounds`() = runTest {
        val useCase = SessionBackupUseCase(FakeSessionLocalDataSource(), FakeBackupStorageDataSource(), FakeTimeSource())

        val negativeStart = """{"format":"glasspomo-backup","version":1,"exportedAt":0,"sessions":[{"startedAt":-1,"endedAt":100,"durationMs":100}]}"""
        val negativeDuration = """{"format":"glasspomo-backup","version":1,"exportedAt":0,"sessions":[{"startedAt":100,"endedAt":200,"durationMs":-5}]}"""
        val invertedRange = """{"format":"glasspomo-backup","version":1,"exportedAt":0,"sessions":[{"startedAt":200,"endedAt":100,"durationMs":100}]}"""

        assertThat(useCase.importFromJson(negativeStart)).isEqualTo(Result.Error(BackupError.MALFORMED_DATA))
        assertThat(useCase.importFromJson(negativeDuration)).isEqualTo(Result.Error(BackupError.MALFORMED_DATA))
        assertThat(useCase.importFromJson(invertedRange)).isEqualTo(Result.Error(BackupError.MALFORMED_DATA))
    }

    @Test
    fun `importFromJson maps replaceAllSessions error to PERSIST_FAILED`() = runTest {
        val dataSource = FakeSessionLocalDataSource().apply {
            replaceError = DataError.Local.DISK_FULL
        }
        val useCase = SessionBackupUseCase(dataSource, FakeBackupStorageDataSource(), FakeTimeSource())

        val result = useCase.importFromJson("""{"format":"glasspomo-backup","version":1,"exportedAt":0,"sessions":[]}""")
        assertThat(result).isEqualTo(Result.Error(BackupError.PERSIST_FAILED))
    }

    @Test
    fun `importFromUri reads storage and propagates read errors`() = runTest {
        val dataSource = FakeSessionLocalDataSource()
        val storage = FakeBackupStorageDataSource().apply {
            files["content://backup/in.json"] = """{
                "format":"glasspomo-backup",
                "version":1,
                "exportedAt":10,
                "sessions":[{"startedAt":1000,"endedAt":3000,"durationMs":2000}]
            }"""
        }
        val useCase = SessionBackupUseCase(dataSource, storage, FakeTimeSource())

        val ok = useCase.importFromUri("content://backup/in.json")
        assertThat(ok).isEqualTo(Result.Success(1))
        assertThat(dataSource.sessions).hasSize(1)

        storage.readError = BackupError.STORAGE_READ_FAILED
        val fail = useCase.importFromUri("content://backup/in.json")
        assertThat(fail).isEqualTo(Result.Error(BackupError.STORAGE_READ_FAILED))
        assertThat(dataSource.sessions).hasSize(1)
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

    private class FakeTimeSource(private val wall: Long = 0L) : TimeSource {
        override fun elapsedRealtime(): Long = 0L
        override fun currentTimeMillis(): Long = wall
    }

    private class FakeSettingsLocalDataSource(initial: AppSettingsSnapshot) : SettingsLocalDataSource {
        val snapshot = MutableStateFlow(initial)
        override val themeMode = snapshot.map { it.themeMode }
        override val themeStyle = snapshot.map { it.themeStyle }
        override val glassPreferences = snapshot.map { it.glassPreferences }
        override val userName = snapshot.map { it.userName }

        override suspend fun setThemeMode(mode: ThemeMode): EmptyResult<DataError.Local> = update {
            it.copy(themeMode = mode)
        }

        override suspend fun setThemeStyle(style: AppThemeStyle): EmptyResult<DataError.Local> = update {
            it.copy(themeStyle = style)
        }

        override suspend fun setLiquidGlassEnabled(enabled: Boolean): EmptyResult<DataError.Local> = update {
            it.copy(glassPreferences = it.glassPreferences.copy(liquidGlassEnabled = enabled))
        }

        override suspend fun setBetterPerformanceForGlass(enabled: Boolean): EmptyResult<DataError.Local> = update {
            it.copy(glassPreferences = it.glassPreferences.copy(betterPerformanceForGlass = enabled))
        }

        override suspend fun setProgressiveBlurEnabled(enabled: Boolean): EmptyResult<DataError.Local> = update {
            it.copy(glassPreferences = it.glassPreferences.copy(progressiveBlurEnabled = enabled))
        }

        override suspend fun setGlassDiffusion(diffusion: Float): EmptyResult<DataError.Local> = update {
            it.copy(glassPreferences = it.glassPreferences.copy(glassDiffusion = diffusion))
        }

        override suspend fun setUserName(name: String): EmptyResult<DataError.Local> = update {
            it.copy(userName = name.trim().takeIf(String::isNotEmpty))
        }

        override suspend fun restoreBackupSettings(
            snapshot: AppSettingsSnapshot,
        ): EmptyResult<DataError.Local> {
            this.snapshot.value = snapshot
            return Result.Success(Unit)
        }

        private fun update(transform: (AppSettingsSnapshot) -> AppSettingsSnapshot): EmptyResult<DataError.Local> {
            snapshot.value = transform(snapshot.value)
            return Result.Success(Unit)
        }
    }

    private class FakeBackupStorageDataSource : BackupStorageDataSource {
        val files = mutableMapOf<String, String>()
        var writeError: BackupError? = null
        var readError: BackupError? = null

        override suspend fun writeText(uriString: String, content: String): EmptyResult<BackupError> {
            writeError?.let { return Result.Error(it) }
            files[uriString] = content
            return Result.Success(Unit)
        }

        override suspend fun readText(uriString: String): Result<String, BackupError> {
            readError?.let { return Result.Error(it) }
            val text = files[uriString] ?: return Result.Error(BackupError.STORAGE_READ_FAILED)
            return Result.Success(text)
        }
    }

    private class FakeSessionLocalDataSource(
        vararg initial: StopwatchSession,
    ) : SessionLocalDataSource {
        val sessions = CopyOnWriteArrayList(initial.asList().toMutableList())
        var getAllError: DataError.Local? = null
        var replaceError: DataError.Local? = null

        override fun observeSessionsInRange(startEpochMs: Long, endEpochMs: Long): Flow<List<StopwatchSession>> =
            MutableStateFlow(sessions.filter { it.startedAtEpochMs in startEpochMs until endEpochMs })

        override fun observeAllSessions(): Flow<List<StopwatchSession>> =
            MutableStateFlow(sessions.toList())

        override suspend fun insertSession(session: StopwatchSession): Result<Long, DataError.Local> {
            sessions += session
            return Result.Success(session.id)
        }

        override suspend fun getAllSessions(): Result<List<StopwatchSession>, DataError.Local> {
            getAllError?.let { return Result.Error(it) }
            return Result.Success(sessions.toList())
        }

        override suspend fun replaceAllSessions(sessions: List<StopwatchSession>): EmptyResult<DataError.Local> {
            replaceError?.let { return Result.Error(it) }
            this.sessions.clear()
            this.sessions.addAll(sessions)
            return Result.Success(Unit)
        }

        override suspend fun deleteSession(id: Long): EmptyResult<DataError.Local> {
            sessions.removeIf { it.id == id }
            return Result.Success(Unit)
        }

        override suspend fun updateSession(session: StopwatchSession): EmptyResult<DataError.Local> {
            val index = sessions.indexOfFirst { it.id == session.id }
            if (index >= 0) {
                sessions[index] = session
            }
            return Result.Success(Unit)
        }
    }
}
