package com.glasspomo.core.domain.datasource

import com.glasspomo.core.domain.model.AppThemeStyle
import com.glasspomo.core.domain.model.AppSettingsSnapshot
import com.glasspomo.core.domain.model.GlassPreferences
import com.glasspomo.core.domain.model.ThemeMode
import com.glasspomo.core.domain.util.DataError
import com.glasspomo.core.domain.util.EmptyResult
import kotlinx.coroutines.flow.Flow

interface SettingsLocalDataSource {
    val themeMode: Flow<ThemeMode>
    val themeStyle: Flow<AppThemeStyle>
    val glassPreferences: Flow<GlassPreferences>
    val userName: Flow<String?>

    suspend fun setThemeMode(mode: ThemeMode): EmptyResult<DataError.Local>
    suspend fun setThemeStyle(style: AppThemeStyle): EmptyResult<DataError.Local>
    suspend fun setLiquidGlassEnabled(enabled: Boolean): EmptyResult<DataError.Local>
    suspend fun setBetterPerformanceForGlass(enabled: Boolean): EmptyResult<DataError.Local>
    suspend fun setProgressiveBlurEnabled(enabled: Boolean): EmptyResult<DataError.Local>
    suspend fun setGlassDiffusion(diffusion: Float): EmptyResult<DataError.Local>
    suspend fun setUserName(name: String): EmptyResult<DataError.Local>

    suspend fun restoreBackupSettings(snapshot: AppSettingsSnapshot): EmptyResult<DataError.Local>
}
