package com.amarpomo.app.data.store

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.amarpomo.app.domain.model.ThemeMode
import com.amarpomo.app.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException

class DataStoreSettingsRepository(
    private val dataStore: DataStore<Preferences>,
) : SettingsRepository {

    private val safeData: Flow<Preferences> = dataStore.data.catch { throwable ->
        if (throwable is IOException) emit(emptyPreferences()) else throw throwable
    }

    override val glassEnabled: Flow<Boolean> = safeData
        .map { prefs -> prefs[Keys.GLASS_ENABLED] ?: true }
        .distinctUntilChanged()

    override val themeMode: Flow<ThemeMode> = safeData
        .map { prefs -> ThemeMode.fromStorage(prefs[Keys.THEME_MODE]) }
        .distinctUntilChanged()

    override suspend fun setGlassEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.GLASS_ENABLED] = enabled }
    }

    override suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { prefs -> prefs[Keys.THEME_MODE] = mode.storageValue }
    }

    private object Keys {
        val GLASS_ENABLED = booleanPreferencesKey("glass_enabled")
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }
}
