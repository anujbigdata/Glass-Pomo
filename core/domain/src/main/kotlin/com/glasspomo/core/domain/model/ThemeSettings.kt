package com.glasspomo.core.domain.model

enum class ThemeMode(val storageValue: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromStorage(value: String?): ThemeMode =
            entries.firstOrNull { it.storageValue == value } ?: SYSTEM
    }
}

enum class AppThemeStyle(val storageValue: String) {
    AURORA("aurora"),
    OBSIDIAN("obsidian"),
    MOONWALKER("moonwalker"),
    TERMINAL("terminal"),
    EMBER("ember"),
    VOLT("volt"),
    CITRUS("citrus"),
    SUNSET("sunset"),
    LAGOON("lagoon"),
    IRIS("iris"),
    COBALT("cobalt");

    companion object {
        fun fromStorage(value: String?): AppThemeStyle =
            entries.firstOrNull { it.storageValue == value } ?: AURORA
    }
}

data class GlassPreferences(
    val liquidGlassEnabled: Boolean = true,
    val betterPerformanceForGlass: Boolean = false,
    val progressiveBlurEnabled: Boolean = true,
    val glassDiffusion: Float = DEFAULT_GLASS_DIFFUSION,
) {
    companion object {
        const val DEFAULT_GLASS_DIFFUSION = 0.5f
    }
}

data class AppSettingsSnapshot(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val themeStyle: AppThemeStyle = AppThemeStyle.AURORA,
    val glassPreferences: GlassPreferences = GlassPreferences(),
    val userName: String? = null,
)
