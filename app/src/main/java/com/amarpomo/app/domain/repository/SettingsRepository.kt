package com.amarpomo.app.domain.repository

import com.amarpomo.app.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val glassEnabled: Flow<Boolean>
    val themeMode: Flow<ThemeMode>
    suspend fun setGlassEnabled(enabled: Boolean)
    suspend fun setThemeMode(mode: ThemeMode)
}
