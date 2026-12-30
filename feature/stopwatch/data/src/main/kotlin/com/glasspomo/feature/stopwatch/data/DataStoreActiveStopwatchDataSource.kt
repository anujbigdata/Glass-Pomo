package com.glasspomo.feature.stopwatch.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.glasspomo.core.domain.util.DataError
import com.glasspomo.core.domain.util.EmptyResult
import com.glasspomo.core.domain.util.Result
import com.glasspomo.feature.stopwatch.domain.datasource.ActiveStopwatchLocalDataSource
import com.glasspomo.feature.stopwatch.domain.model.ActiveStopwatch
import com.glasspomo.feature.stopwatch.domain.model.StopwatchStatus
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException
import kotlin.coroutines.coroutineContext

class DataStoreActiveStopwatchDataSource(
    private val dataStore: DataStore<Preferences>,
) : ActiveStopwatchLocalDataSource {

    private val safeData: Flow<Preferences> = dataStore.data.catch { throwable ->
        if (throwable is IOException) emit(emptyPreferences()) else throw throwable
    }

    override val activeStopwatch: Flow<ActiveStopwatch> = safeData
        .map { prefs -> prefs.toActiveStopwatch() }
        .distinctUntilChanged()

    override suspend fun load(
        nowElapsedMs: Long,
        nowEpochMs: Long,
    ): Result<ActiveStopwatch, DataError.Local> {
        return try {
            val prefs = safeData.first()
            val persisted = prefs.toActiveStopwatch()
            val sanitized = persisted.sanitized(nowElapsedMs, nowEpochMs)
            if (sanitized == persisted) {
                return Result.Success(sanitized)
            }
            var outcome = sanitized
            dataStore.edit { mutablePrefs ->
                val latest = mutablePrefs.toActiveStopwatch()
                val reSanitized = latest.sanitized(nowElapsedMs, nowEpochMs)
                if (reSanitized != latest) {
                    mutablePrefs.writeStopwatch(reSanitized)
                }
                outcome = reSanitized
            }
            Result.Success(outcome)
        } catch (e: IOException) {
            Result.Error(DataError.Local.DISK_FULL)
        } catch (e: Exception) {
            coroutineContext.ensureActive()
            Result.Error(DataError.Local.UNKNOWN)
        }
    }

    override suspend fun save(stopwatch: ActiveStopwatch): EmptyResult<DataError.Local> =
        editPrefs { prefs -> prefs.writeStopwatch(stopwatch) }

    override suspend fun update(
        nowElapsedMs: Long,
        nowEpochMs: Long,
        transform: (current: ActiveStopwatch) -> ActiveStopwatch,
    ): Result<ActiveStopwatch, DataError.Local> {
        return try {
            var outcome: ActiveStopwatch? = null
            dataStore.edit { prefs ->
                val current = prefs.toActiveStopwatch().sanitized(nowElapsedMs, nowEpochMs)
                val next = transform(current)
                prefs.writeStopwatch(next)
                outcome = next
            }
            Result.Success(outcome ?: ActiveStopwatch.Idle)
        } catch (e: IOException) {
            Result.Error(DataError.Local.DISK_FULL)
        } catch (e: Exception) {
            coroutineContext.ensureActive()
            Result.Error(DataError.Local.UNKNOWN)
        }
    }

    private suspend fun editPrefs(
        transform: (MutablePreferences) -> Unit,
    ): EmptyResult<DataError.Local> {
        return try {
            dataStore.edit(transform)
            Result.Success(Unit)
        } catch (e: IOException) {
            Result.Error(DataError.Local.DISK_FULL)
        } catch (e: Exception) {
            coroutineContext.ensureActive()
            Result.Error(DataError.Local.UNKNOWN)
        }
    }

    private fun Preferences.toActiveStopwatch(): ActiveStopwatch {
        val status = this[Keys.STATUS]
            ?.let { stored -> StopwatchStatus.entries.firstOrNull { it.name == stored } }
            ?: StopwatchStatus.IDLE
        return ActiveStopwatch(
            status = status,
            accumulatedMs = this[Keys.ACCUMULATED_MS] ?: 0L,
            startedAtEpochMs = this[Keys.STARTED_AT_EPOCH_MS] ?: 0L,
            runningSinceElapsedMs = this[Keys.RUNNING_SINCE_ELAPSED_MS] ?: 0L,
        )
    }

    private fun MutablePreferences.writeStopwatch(stopwatch: ActiveStopwatch) {
        this[Keys.STATUS] = stopwatch.status.name
        this[Keys.ACCUMULATED_MS] = stopwatch.accumulatedMs
        this[Keys.STARTED_AT_EPOCH_MS] = stopwatch.startedAtEpochMs
        this[Keys.RUNNING_SINCE_ELAPSED_MS] = stopwatch.runningSinceElapsedMs
    }

    private object Keys {
        val STATUS = stringPreferencesKey("stopwatch_status")
        val ACCUMULATED_MS = longPreferencesKey("stopwatch_accumulated_ms")
        val STARTED_AT_EPOCH_MS = longPreferencesKey("stopwatch_started_at_epoch_ms")
        val RUNNING_SINCE_ELAPSED_MS = longPreferencesKey("stopwatch_running_since_elapsed_ms")
    }
}
