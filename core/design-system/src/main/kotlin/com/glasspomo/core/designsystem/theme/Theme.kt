package com.glasspomo.core.designsystem.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import dev.liquiddroid.compose.GlassSettings
import dev.liquiddroid.compose.LiquidDroidApp
import dev.liquiddroid.compose.LiquidGlassTheme
import dev.liquiddroid.liquid.GlassAppearance
import io.github.neoruaa.glasmio.core.GlassColors
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.core.defaultGlassColors

val LocalGlassPalette = staticCompositionLocalOf { DarkGlassPalette }
val LocalThemeStyle = staticCompositionLocalOf { GlassPomoThemeStyle.AURORA }

private val DarkColorScheme = darkColorScheme(
    primary = DarkGlassPalette.prominentAccent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF16305C),
    onPrimaryContainer = Color(0xFFD9ECFF),
    secondary = DarkGlassPalette.accentSecondary,
    onSecondary = Color(0xFF12081F),
    tertiary = DarkGlassPalette.accentTertiary,
    onTertiary = Color(0xFF03211D),
    background = DarkGlassPalette.background,
    onBackground = DarkGlassPalette.content,
    surface = Color(0xFF0B1022),
    onSurface = DarkGlassPalette.content,
    surfaceVariant = Color(0xFF141B33),
    onSurfaceVariant = DarkGlassPalette.contentMuted,
    outline = Color(0xFF3B466A),
    outlineVariant = Color(0xFF232C4A),
    error = DarkGlassPalette.destructive,
    onError = Color.White,
)

private val LightColorScheme = lightColorScheme(
    primary = LightGlassPalette.prominentAccent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD3EBFF),
    onPrimaryContainer = Color(0xFF00243D),
    secondary = LightGlassPalette.accentSecondary,
    onSecondary = Color.White,
    tertiary = LightGlassPalette.accentTertiary,
    onTertiary = Color.White,
    background = LightGlassPalette.background,
    onBackground = LightGlassPalette.content,
    surface = Color(0xFFF7F9FF),
    onSurface = LightGlassPalette.content,
    surfaceVariant = Color(0xFFE3E9FA),
    onSurfaceVariant = LightGlassPalette.contentMuted,
    outline = Color(0xFFB6C0DA),
    outlineVariant = Color(0xFFD5DCEF),
    error = LightGlassPalette.destructive,
    onError = Color.White,
)

private val ObsidianColorScheme = darkColorScheme(
    primary = ObsidianGlassPalette.prominentAccent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF25284E),
    onPrimaryContainer = Color(0xFFE2E5FF),
    secondary = ObsidianGlassPalette.accentSecondary,
    onSecondary = Color(0xFF12081F),
    tertiary = ObsidianGlassPalette.accentTertiary,
    onTertiary = Color(0xFF03211D),
    background = ObsidianGlassPalette.background,
    onBackground = ObsidianGlassPalette.content,
    surface = Color(0xFF0B0B10),
    onSurface = ObsidianGlassPalette.content,
    surfaceVariant = Color(0xFF181820),
    onSurfaceVariant = ObsidianGlassPalette.contentMuted,
    outline = Color(0xFF32344A),
    outlineVariant = Color(0xFF1E2030),
    error = ObsidianGlassPalette.destructive,
    onError = Color.White,
)

private val ObsidianLightColorScheme = lightColorScheme(
    primary = ObsidianLightGlassPalette.prominentAccent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE5DFFF),
    onPrimaryContainer = Color(0xFF21165D),
    secondary = ObsidianLightGlassPalette.accentSecondary,
    onSecondary = Color.White,
    tertiary = ObsidianLightGlassPalette.accentTertiary,
    onTertiary = Color.White,
    background = ObsidianLightGlassPalette.background,
    onBackground = ObsidianLightGlassPalette.content,
    surface = Color(0xFFFCFAFF),
    onSurface = ObsidianLightGlassPalette.content,
    surfaceVariant = Color(0xFFE9E5F3),
    onSurfaceVariant = ObsidianLightGlassPalette.contentMuted,
    outline = Color(0xFFC5C0D8),
    outlineVariant = Color(0xFFE0DCEC),
    error = ObsidianLightGlassPalette.destructive,
    onError = Color.White,
)

@Composable
fun GlassPomoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    themeStyle: GlassPomoThemeStyle = GlassPomoThemeStyle.AURORA,
    glassSettings: GlassSettings = GlassSettings(
        appearance = if (darkTheme) GlassAppearance.Dark else GlassAppearance.Light,
        adaptiveColor = false,
    ),
    content: @Composable () -> Unit,
) {
    val palette = themeStyle.paletteFor(darkTheme)
    val colorScheme = remember(themeStyle, darkTheme, palette) {
        when (themeStyle) {
            GlassPomoThemeStyle.OBSIDIAN -> if (darkTheme) ObsidianColorScheme else ObsidianLightColorScheme
            GlassPomoThemeStyle.AURORA -> if (darkTheme) DarkColorScheme else LightColorScheme
            else -> derivedColorScheme(palette, darkTheme)
        }
    }
    val effectiveSettings = remember(glassSettings, darkTheme) {
        glassSettings.copy(
            appearance = if (darkTheme) GlassAppearance.Dark else GlassAppearance.Light,
        )
    }
    val glassColors = remember(palette, themeStyle) {
        glasspomoGlassColors(palette = palette, themeStyle = themeStyle)
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        LaunchedEffect(view, darkTheme) {
            val activity = view.context as? Activity
            val window = activity?.window ?: return@LaunchedEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = GlassPomoTypography,
    ) {
        LiquidGlassTheme(
            settings = effectiveSettings,
            font = SfProTextFontFamily,
        ) {
            LiquidDroidApp(
                settings = effectiveSettings,
                strongHaptics = effectiveSettings.haptics && !view.isInEditMode,
                preserveMaterialTheme = true,
            ) {
                CompositionLocalProvider(
                    LocalGlassPalette provides palette,
                    LocalThemeStyle provides themeStyle,
                    LocalGlassColors provides glassColors,
                    content = content,
                )
            }
        }
    }
}

private fun derivedColorScheme(palette: GlassPalette, dark: Boolean): ColorScheme =
    if (dark) {
        darkColorScheme(
            primary = palette.prominentAccent,
            onPrimary = Color.White,
            primaryContainer = palette.blobA,
            onPrimaryContainer = palette.content,
            secondary = palette.accentSecondary,
            onSecondary = palette.onAccent,
            tertiary = palette.accentTertiary,
            onTertiary = palette.onAccent,
            background = palette.background,
            onBackground = palette.content,
            surface = palette.background,
            onSurface = palette.content,
            surfaceVariant = palette.blobA,
            onSurfaceVariant = palette.contentMuted,
            outline = palette.blobC,
            outlineVariant = palette.blobB,
            error = palette.destructive,
            onError = Color.White,
        )
    } else {
        lightColorScheme(
            primary = palette.prominentAccent,
            onPrimary = Color.White,
            primaryContainer = palette.blobC,
            onPrimaryContainer = palette.content,
            secondary = palette.accentSecondary,
            onSecondary = Color.White,
            tertiary = palette.accentTertiary,
            onTertiary = Color.White,
            background = palette.background,
            onBackground = palette.content,
            surface = palette.background,
            onSurface = palette.content,
            surfaceVariant = palette.blobD,
            onSurfaceVariant = palette.contentMuted,
            outline = palette.blobA,
            outlineVariant = palette.blobD,
            error = palette.destructive,
            onError = Color.White,
        )
    }

private fun glasspomoGlassColors(
    palette: GlassPalette,
    themeStyle: GlassPomoThemeStyle,
): GlassColors {
    val defaults = defaultGlassColors(
        isDark = palette.isDark,
        accent = palette.prominentAccent,
    )
    return defaults.copy(
        content = palette.content,
        secondaryContent = palette.contentMuted,
        tertiaryContent = palette.contentFaint,
        groupedBackground = palette.background,
        elevatedBackground = if (themeStyle == GlassPomoThemeStyle.OBSIDIAN && palette.isDark) {
            Color(0xFF13131A)
        } else {
            defaults.elevatedBackground
        },
        prominentContainer = palette.prominentAccent.copy(
            alpha = if (themeStyle == GlassPomoThemeStyle.OBSIDIAN) 0.88f else if (palette.isDark) 0.82f else 0.88f,
        ),
        destructive = palette.destructive,
    )
}
