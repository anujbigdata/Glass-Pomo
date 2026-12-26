package com.amarpomo.app

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.amarpomo.app.data.AndroidTimeSource
import com.amarpomo.app.data.local.AmarPomoDatabase
import com.amarpomo.app.data.local.SessionDao
import com.amarpomo.app.data.repository.SessionRepositoryImpl
import com.amarpomo.app.data.store.DataStoreActiveStopwatchStore
import com.amarpomo.app.data.store.DataStoreSettingsRepository
import com.amarpomo.app.data.store.prefsDataStore
import com.amarpomo.app.domain.TimeSource
import com.amarpomo.app.domain.repository.ActiveStopwatchStore
import com.amarpomo.app.domain.repository.SessionRepository
import com.amarpomo.app.domain.repository.SettingsRepository
import com.amarpomo.app.domain.usecase.ObserveStatsUseCase
import com.amarpomo.app.domain.usecase.SaveSessionUseCase
import com.amarpomo.app.domain.usecase.SessionBackupUseCase

/**
 * Manual dependency-injection graph (no Hilt). One lazy instance is owned by
 * [AmarPomoApplication]; everything is created on first use.
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    private val dataStore: DataStore<Preferences> by lazy { appContext.prefsDataStore }

    private val database: AmarPomoDatabase by lazy { AmarPomoDatabase.create(appContext) }
    private val sessionDao: SessionDao by lazy { database.sessionDao() }

    val timeSource: TimeSource = AndroidTimeSource

    val sessionRepository: SessionRepository by lazy { SessionRepositoryImpl(sessionDao) }
    val activeStopwatchStore: ActiveStopwatchStore by lazy { DataStoreActiveStopwatchStore(dataStore) }
    val settingsRepository: SettingsRepository by lazy { DataStoreSettingsRepository(dataStore) }

    val saveSession: SaveSessionUseCase by lazy { SaveSessionUseCase(sessionRepository) }
    val observeStats: ObserveStatsUseCase by lazy { ObserveStatsUseCase(sessionRepository) }
    val sessionBackup: SessionBackupUseCase by lazy { SessionBackupUseCase(sessionRepository) }
}
