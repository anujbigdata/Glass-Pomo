package com.glasspomo.feature.stats.domain.usecase

import com.glasspomo.core.domain.TimeSource
import com.glasspomo.core.domain.datasource.SessionLocalDataSource
import com.glasspomo.core.domain.datasource.SettingsLocalDataSource
import com.glasspomo.core.domain.model.AppSettingsSnapshot
import com.glasspomo.core.domain.model.AppThemeStyle
import com.glasspomo.core.domain.model.GlassPreferences
import com.glasspomo.core.domain.model.StopwatchSession
import com.glasspomo.core.domain.model.ThemeMode
import com.glasspomo.core.domain.util.Result
import com.glasspomo.feature.stats.domain.datasource.BackupStorageDataSource
import com.glasspomo.feature.stats.domain.error.BackupError
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

@Serializable
private data class BackupPayloadDto(
    val format: String,
    val version: Int,
    val exportedAt: Long,
    val sessions: List<BackupSessionDto>,
    val settings: BackupSettingsDto? = null,
)

@Serializable
private data class BackupSessionDto(
    @SerialName("startedAt") val startedAtEpochMs: Long,
    @SerialName("endedAt") val endedAtEpochMs: Long,
    val durationMs: Long,
)

@Serializable
private data class BackupSettingsDto(
    val themeMode: String,
    val themeStyle: String,
    val liquidGlassEnabled: Boolean,
    val betterPerformanceForGlass: Boolean,
    val progressiveBlurEnabled: Boolean,
    val userName: String?,
    val glassDiffusion: Float? = null,
)

/**
 * Versioned JSON backup for stopwatch sessions and preferences.
 *
 * Import replaces the entire session table so an exported file restores exactly the
 * sessions it contains.
 */
class SessionBackupUseCase(
    private val sessionDataSource: SessionLocalDataSource,
    private val backupStorage: BackupStorageDataSource,
    private val timeSource: TimeSource,
    private val settingsDataSource: SettingsLocalDataSource? = null,
    private val defaultDispatcher: CoroutineDispatcher = Dispatchers.Default,
) {

    private val jsonCodec = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    suspend fun exportToJson(): Result<Pair<String, Int>, BackupError> {
        val sessions = when (val result = sessionDataSource.getAllSessions()) {
            is Result.Success -> result.data
            is Result.Error -> return Result.Error(BackupError.PERSIST_FAILED)
        }
        val settingsDto = settingsDataSource?.let { source ->
            combine(
                source.themeMode,
                source.themeStyle,
                source.glassPreferences,
                source.userName,
            ) { themeMode, themeStyle, glassPreferences, userName ->
                BackupSettingsDto(
                    themeMode = themeMode.storageValue,
                    themeStyle = themeStyle.storageValue,
                    liquidGlassEnabled = glassPreferences.liquidGlassEnabled,
                    betterPerformanceForGlass = glassPreferences.betterPerformanceForGlass,
                    progressiveBlurEnabled = glassPreferences.progressiveBlurEnabled,
                    userName = userName,
                    glassDiffusion = glassPreferences.glassDiffusion,
                )
            }.first()
        }
        val payload = BackupPayloadDto(
            format = FORMAT,
            version = VERSION,
            exportedAt = timeSource.currentTimeMillis(),
            sessions = sessions.map { session ->
                BackupSessionDto(
                    startedAtEpochMs = session.startedAtEpochMs,
                    endedAtEpochMs = session.endedAtEpochMs,
                    durationMs = session.durationMs,
                )
            },
            settings = settingsDto,
        )
        val encoded = withContext(defaultDispatcher) {
            jsonCodec.encodeToString(payload)
        }
        return Result.Success(encoded to sessions.size)
    }

    suspend fun exportToUri(uriString: String): Result<Int, BackupError> {
        val (jsonText, count) = when (val encoded = exportToJson()) {
            is Result.Success -> encoded.data
            is Result.Error -> return Result.Error(encoded.error)
        }
        return when (val written = backupStorage.writeText(uriString, jsonText)) {
            is Result.Success -> Result.Success(count)
            is Result.Error -> Result.Error(written.error)
        }
    }

    suspend fun importFromJson(rawJson: String): Result<Int, BackupError> {
        if (rawJson.isBlank()) return Result.Error(BackupError.MALFORMED_DATA)
        val parsed = withContext(defaultDispatcher) {
            val payload = try {
                jsonCodec.decodeFromString<BackupPayloadDto>(rawJson)
            } catch (_: SerializationException) {
                return@withContext Result.Error(BackupError.MALFORMED_DATA)
            } catch (_: IllegalArgumentException) {
                return@withContext Result.Error(BackupError.MALFORMED_DATA)
            }

            if (
                payload.format != FORMAT &&
                payload.format != LEGACY_OPEN_FORMAT &&
                payload.format != LEGACY_AMAR_FORMAT
            ) {
                return@withContext Result.Error(BackupError.INVALID_FORMAT)
            }
            if (payload.version !in SUPPORTED_VERSIONS) {
                return@withContext Result.Error(BackupError.UNSUPPORTED_VERSION)
            }

            val validSessions = ArrayList<StopwatchSession>(payload.sessions.size)
            for (dto in payload.sessions) {
                if (
                    dto.startedAtEpochMs < 0L ||
                    dto.durationMs < 0L ||
                    dto.durationMs > MAX_SESSION_DURATION_MS ||
                    dto.endedAtEpochMs < dto.startedAtEpochMs
                ) {
                    return@withContext Result.Error(BackupError.MALFORMED_DATA)
                }
                validSessions += StopwatchSession(
                    startedAtEpochMs = dto.startedAtEpochMs,
                    endedAtEpochMs = dto.endedAtEpochMs,
                    durationMs = dto.durationMs,
                )
            }
            Result.Success(validSessions to payload.settings)
        }

        val (validSessions, settings) = when (parsed) {
            is Result.Success -> parsed.data
            is Result.Error -> return Result.Error(parsed.error)
        }

        when (sessionDataSource.replaceAllSessions(validSessions)) {
            is Result.Error -> return Result.Error(BackupError.PERSIST_FAILED)
            is Result.Success -> Unit
        }

        if (settings != null && settingsDataSource != null) {
            when (settingsDataSource.restoreBackupSettings(settings.toDomain())) {
                is Result.Success -> Unit
                is Result.Error -> return Result.Error(BackupError.PERSIST_FAILED)
            }
        }
        return Result.Success(validSessions.size)
    }

    suspend fun importFromUri(uriString: String): Result<Int, BackupError> {
        val raw = when (val read = backupStorage.readText(uriString)) {
            is Result.Success -> read.data
            is Result.Error -> return Result.Error(read.error)
        }
        return importFromJson(raw)
    }

    companion object {
        const val FORMAT = "glasspomo-backup"
        private const val LEGACY_OPEN_FORMAT = "open" + "pomo-backup"
        private const val LEGACY_AMAR_FORMAT = "amar" + "pomo-backup"
        const val VERSION = 2
        private val SUPPORTED_VERSIONS = 1..VERSION
        private const val MAX_SESSION_DURATION_MS = 100L * 365L * 86_400_000L
    }
}

private fun BackupSettingsDto.toDomain(): AppSettingsSnapshot = AppSettingsSnapshot(
    themeMode = ThemeMode.fromStorage(themeMode),
    themeStyle = AppThemeStyle.fromStorage(themeStyle),
    glassPreferences = GlassPreferences(
        liquidGlassEnabled = liquidGlassEnabled,
        betterPerformanceForGlass = betterPerformanceForGlass,
        progressiveBlurEnabled = progressiveBlurEnabled,
        glassDiffusion = (glassDiffusion ?: GlassPreferences.DEFAULT_GLASS_DIFFUSION).coerceIn(0f, 1f),
    ),
    userName = userName?.trim()?.takeIf(String::isNotEmpty),
)
