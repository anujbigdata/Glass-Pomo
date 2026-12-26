package com.amarpomo.app.data.store

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.amarpomo.app.domain.model.ActiveStopwatch
import com.amarpomo.app.domain.model.StopwatchStatus
import com.amarpomo.app.domain.repository.ActiveStopwatchStore
import kotlinx.coroutines.flow.first

class DataStoreActiveStopwatchStore(
    private val dataStore: DataStore<Preferences>,
) : ActiveStopwatchStore {

    override suspend fun load(nowElapsedMs: Long, nowEpochMs: Long): ActiveStopwatch {
        val prefs = runCatching { dataStore.data.first() }.getOrDefault(emptyPreferences())
        val status = prefs[Keys.STATUS]
            ?.let { stored -> runCatching { StopwatchStatus.valueOf(stored) }.getOrNull() }
            ?: StopwatchStatus.IDLE
        val persisted = ActiveStopwatch(
            status = status,
            accumulatedMs = prefs[Keys.ACCUMULATED_MS] ?: 0L,
            startedAtEpochMs = prefs[Keys.STARTED_AT_EPOCH_MS] ?: 0L,
            runningSinceElapsedMs = prefs[Keys.RUNNING_SINCE_ELAPSED_MS] ?: 0L,
        )
        val sanitized = persisted.sanitized(nowElapsedMs, nowEpochMs)
        if (sanitized != persisted) {
            save(sanitized)
        }
        return sanitized
    }

    override suspend fun save(stopwatch: ActiveStopwatch) {
        dataStore.edit { prefs ->
            prefs[Keys.STATUS] = stopwatch.status.name
            prefs[Keys.ACCUMULATED_MS] = stopwatch.accumulatedMs
            prefs[Keys.STARTED_AT_EPOCH_MS] = stopwatch.startedAtEpochMs
            prefs[Keys.RUNNING_SINCE_ELAPSED_MS] = stopwatch.runningSinceElapsedMs
        }
    }

    private object Keys {
        val STATUS = stringPreferencesKey("stopwatch_status")
        val ACCUMULATED_MS = longPreferencesKey("stopwatch_accumulated_ms")
        val STARTED_AT_EPOCH_MS = longPreferencesKey("stopwatch_started_at_epoch_ms")
        val RUNNING_SINCE_ELAPSED_MS = longPreferencesKey("stopwatch_running_since_elapsed_ms")
    }
}
