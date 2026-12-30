package com.glasspomo.core.data.datasource

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.glasspomo.core.domain.datasource.SettingsLocalDataSource
import com.glasspomo.core.domain.model.AppThemeStyle
import com.glasspomo.core.domain.model.AppSettingsSnapshot
import com.glasspomo.core.domain.model.GlassPreferences
import com.glasspomo.core.domain.model.ThemeMode
import com.glasspomo.core.domain.util.DataError
import com.glasspomo.core.domain.util.EmptyResult
import com.glasspomo.core.domain.util.Result
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException
import kotlin.coroutines.coroutineContext

class DataStoreSettingsDataSource(
    private val dataStore: DataStore<Preferences>,
) : SettingsLocalDataSource {

    private val safeData: Flow<Preferences> = dataStore.data.catch { throwable ->
        if (throwable is IOException) emit(emptyPreferences()) else throw throwable
    }

    override val themeMode: Flow<ThemeMode> = safeData
        .map { prefs -> ThemeMode.fromStorage(prefs[Keys.THEME_MODE]) }
        .distinctUntilChanged()

    override val themeStyle: Flow<AppThemeStyle> = safeData
        .map { prefs -> AppThemeStyle.fromStorage(prefs[Keys.THEME_STYLE]) }
        .distinctUntilChanged()

    override val glassPreferences: Flow<GlassPreferences> = safeData
        .map { prefs ->
            GlassPreferences(
                liquidGlassEnabled = prefs[Keys.LIQUID_GLASS_ENABLED] ?: true,
                betterPerformanceForGlass = prefs[Keys.BETTER_PERFORMANCE_GLASS] ?: false,
                progressiveBlurEnabled = prefs[Keys.PROGRESSIVE_BLUR_ENABLED] ?: true,
                glassDiffusion = (prefs[Keys.GLASS_DIFFUSION] ?: GlassPreferences.DEFAULT_GLASS_DIFFUSION)
                    .coerceIn(0f, 1f),
            )
        }
        .distinctUntilChanged()

    override val userName: Flow<String?> = safeData
        .map { prefs -> prefs[Keys.USER_NAME]?.trim()?.takeIf(String::isNotEmpty) }
        .distinctUntilChanged()

    override suspend fun setThemeMode(mode: ThemeMode): EmptyResult<DataError.Local> =
        editPreference { prefs -> prefs[Keys.THEME_MODE] = mode.storageValue }

    override suspend fun setThemeStyle(style: AppThemeStyle): EmptyResult<DataError.Local> =
        editPreference { prefs -> prefs[Keys.THEME_STYLE] = style.storageValue }

    override suspend fun setLiquidGlassEnabled(enabled: Boolean): EmptyResult<DataError.Local> =
        editPreference { prefs -> prefs[Keys.LIQUID_GLASS_ENABLED] = enabled }

    override suspend fun setBetterPerformanceForGlass(enabled: Boolean): EmptyResult<DataError.Local> =
        editPreference { prefs -> prefs[Keys.BETTER_PERFORMANCE_GLASS] = enabled }

    override suspend fun setProgressiveBlurEnabled(enabled: Boolean): EmptyResult<DataError.Local> =
        editPreference { prefs -> prefs[Keys.PROGRESSIVE_BLUR_ENABLED] = enabled }

    override suspend fun setGlassDiffusion(diffusion: Float): EmptyResult<DataError.Local> =
        editPreference { prefs -> prefs[Keys.GLASS_DIFFUSION] = diffusion.coerceIn(0f, 1f) }

    override suspend fun setUserName(name: String): EmptyResult<DataError.Local> =
        editPreference { prefs ->
            val normalizedName = name.trim()
            if (normalizedName.isEmpty()) {
                prefs.remove(Keys.USER_NAME)
            } else {
                prefs[Keys.USER_NAME] = normalizedName
            }
        }

    override suspend fun restoreBackupSettings(snapshot: AppSettingsSnapshot): EmptyResult<DataError.Local> =
        editPreference { prefs ->
            prefs[Keys.THEME_MODE] = snapshot.themeMode.storageValue
            prefs[Keys.THEME_STYLE] = snapshot.themeStyle.storageValue
            prefs[Keys.LIQUID_GLASS_ENABLED] = snapshot.glassPreferences.liquidGlassEnabled
            prefs[Keys.BETTER_PERFORMANCE_GLASS] = snapshot.glassPreferences.betterPerformanceForGlass
            prefs[Keys.PROGRESSIVE_BLUR_ENABLED] = snapshot.glassPreferences.progressiveBlurEnabled
            prefs[Keys.GLASS_DIFFUSION] = snapshot.glassPreferences.glassDiffusion.coerceIn(0f, 1f)
            snapshot.userName?.trim()?.takeIf(String::isNotEmpty)?.let { name ->
                prefs[Keys.USER_NAME] = name
            } ?: prefs.remove(Keys.USER_NAME)
        }

    private suspend fun editPreference(
        transform: (androidx.datastore.preferences.core.MutablePreferences) -> Unit,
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

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val THEME_STYLE = stringPreferencesKey("theme_style")
        val LIQUID_GLASS_ENABLED = booleanPreferencesKey("liquid_glass_enabled")
        val BETTER_PERFORMANCE_GLASS = booleanPreferencesKey("better_performance_glass")
        val PROGRESSIVE_BLUR_ENABLED = booleanPreferencesKey("progressive_blur_enabled")
        val GLASS_DIFFUSION = floatPreferencesKey("glass_diffusion")
        val USER_NAME = stringPreferencesKey("user_name")
    }
}
