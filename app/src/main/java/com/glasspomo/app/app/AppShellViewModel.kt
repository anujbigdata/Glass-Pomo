package com.glasspomo.app.app

import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.glasspomo.core.domain.datasource.SettingsLocalDataSource
import com.glasspomo.core.domain.model.AppThemeStyle
import com.glasspomo.core.domain.model.GlassPreferences
import com.glasspomo.core.domain.model.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Stable
data class AppShellState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val themeStyle: AppThemeStyle = AppThemeStyle.AURORA,
    val glassPreferences: GlassPreferences = GlassPreferences(),
    val userName: String? = null,
    val settingsLoaded: Boolean = false,
)

sealed interface AppShellAction {
    data class OnSaveUserName(val name: String) : AppShellAction
    data class OnToggleDarkLightMode(val currentlyDark: Boolean) : AppShellAction
    data class OnSelectThemeStyle(val style: AppThemeStyle) : AppShellAction
    data class OnSelectThemeMode(val mode: ThemeMode) : AppShellAction
    data class OnToggleLiquidGlass(val enabled: Boolean) : AppShellAction
    data class OnToggleBetterPerformance(val enabled: Boolean) : AppShellAction
    data class OnToggleProgressiveBlur(val enabled: Boolean) : AppShellAction
    data class OnChangeGlassDiffusion(val diffusion: Float) : AppShellAction
}

class AppShellViewModel(
    private val settings: SettingsLocalDataSource,
) : ViewModel() {

    val state: StateFlow<AppShellState> = combine(
        settings.themeMode,
        settings.themeStyle,
        settings.glassPreferences,
        settings.userName,
    ) { mode, style, glassPrefs, userName ->
        AppShellState(
            themeMode = mode,
            themeStyle = style,
            glassPreferences = glassPrefs,
            userName = userName,
            settingsLoaded = true,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = AppShellState(),
    )

    fun onAction(action: AppShellAction) {
        when (action) {
            is AppShellAction.OnSaveUserName -> {
                val name = action.name.trim()
                if (name.isNotEmpty()) {
                    viewModelScope.launch { settings.setUserName(name) }
                }
            }
            is AppShellAction.OnToggleDarkLightMode -> {
                viewModelScope.launch {
                    settings.setThemeMode(if (action.currentlyDark) ThemeMode.LIGHT else ThemeMode.DARK)
                }
            }
            is AppShellAction.OnSelectThemeStyle -> {
                viewModelScope.launch { settings.setThemeStyle(action.style) }
            }
            is AppShellAction.OnSelectThemeMode -> {
                viewModelScope.launch { settings.setThemeMode(action.mode) }
            }
            is AppShellAction.OnToggleLiquidGlass -> {
                viewModelScope.launch { settings.setLiquidGlassEnabled(action.enabled) }
            }
            is AppShellAction.OnToggleBetterPerformance -> {
                viewModelScope.launch { settings.setBetterPerformanceForGlass(action.enabled) }
            }
            is AppShellAction.OnToggleProgressiveBlur -> {
                viewModelScope.launch { settings.setProgressiveBlurEnabled(action.enabled) }
            }
            is AppShellAction.OnChangeGlassDiffusion -> {
                viewModelScope.launch { settings.setGlassDiffusion(action.diffusion.coerceIn(0f, 1f)) }
            }
        }
    }
}
