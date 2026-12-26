package com.amarpomo.app.core.design

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

val LocalGlassPalette = staticCompositionLocalOf { DarkGlassPalette }

private val DarkColorScheme = darkColorScheme(
    primary = DarkGlassPalette.accent,
    onPrimary = Color(0xFF04121F),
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
    error = Color(0xFFFF8A9A),
    onError = Color(0xFF3A0009),
)

private val LightColorScheme = lightColorScheme(
    primary = LightGlassPalette.accent,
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
    error = Color(0xFFB3261E),
    onError = Color.White,
)

@Composable
fun AmarPomoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val palette = if (darkTheme) DarkGlassPalette else LightGlassPalette
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context as? Activity
            val window = activity?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(LocalGlassPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AmarPomoTypography,
            content = content,
        )
    }
}
