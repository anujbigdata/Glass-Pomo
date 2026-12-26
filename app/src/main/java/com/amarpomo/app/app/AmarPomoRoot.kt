package com.amarpomo.app.app

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.amarpomo.app.AmarPomoApplication
import com.amarpomo.app.core.design.AmbientBackground
import com.amarpomo.app.core.design.AmarPomoTheme
import com.amarpomo.app.core.design.LocalGlassPalette
import com.amarpomo.app.core.glass.GlassGovernorState
import com.amarpomo.app.core.glass.LocalAppBackdrop
import com.amarpomo.app.core.glass.LocalGlassEnabled
import com.amarpomo.app.core.glass.LocalGlassScale
import com.amarpomo.app.core.glass.LocalGlassTier
import com.amarpomo.app.core.glass.backdrop.backdrops.layerBackdrop
import com.amarpomo.app.core.glass.backdrop.backdrops.rememberLayerBackdrop
import com.amarpomo.app.core.glass.rememberGlassGovernor
import com.amarpomo.app.core.glassnative.GlassTier
import com.amarpomo.app.domain.model.ThemeMode
import kotlinx.coroutines.launch

/**
 * App root:
 *  - resolves theme (System / Light / Dark) from DataStore,
 *  - runs the native glass governor only while the screen is RESUMED + glass is on,
 *  - records **only** the ambient background into a [LayerBackdrop] and exposes it via
 *    [LocalAppBackdrop]; every glass surface is a later sibling that samples that layer,
 *  - hosts the navigation shell above it.
 */
@Composable
fun AmarPomoRoot() {
    val context = LocalContext.current
    val app = remember(context) { context.applicationContext as AmarPomoApplication }
    val container = app.container
    val settings = container.settingsRepository
    val scope = rememberCoroutineScope()

    val glassEnabled by settings.glassEnabled.collectAsStateWithLifecycle(initialValue = true)
    val themeMode by settings.themeMode.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)

    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    // Track whether the UI is RESUMED so the ambient animation and governor sleep in background.
    val lifecycleOwner = LocalLifecycleOwner.current
    var resumed by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ ->
            resumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val governor = rememberGlassGovernor(enabled = glassEnabled, resumed = resumed)
    val effectiveTier = if (glassEnabled) governor.tier else GlassTier.LIGHTWEIGHT
    val effectiveScale = if (effectiveTier == GlassTier.LIGHTWEIGHT) 0f else governor.scale
    val samplingActive = glassEnabled && effectiveTier != GlassTier.LIGHTWEIGHT

    AmarPomoTheme(darkTheme = darkTheme) {
        val palette = LocalGlassPalette.current
        val backdrop = rememberLayerBackdrop()
        val ambientModifier = if (samplingActive) {
            Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop)
        } else {
            Modifier.fillMaxSize()
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.background)
        ) {
            // Recorded layer — contains ONLY the ambient background (never glass surfaces).
            AmbientBackground(
                modifier = ambientModifier,
                animated = resumed,
            )

            CompositionLocalProvider(
                LocalAppBackdrop provides backdrop,
                LocalGlassEnabled provides glassEnabled,
                LocalGlassTier provides effectiveTier,
                LocalGlassScale provides effectiveScale,
            ) {
                AppShell(
                    container = container,
                    darkTheme = darkTheme,
                    glassEnabled = glassEnabled,
                    onToggleGlass = {
                        scope.launch { settings.setGlassEnabled(!glassEnabled) }
                    },
                    onToggleTheme = {
                        scope.launch {
                            settings.setThemeMode(if (darkTheme) ThemeMode.LIGHT else ThemeMode.DARK)
                        }
                    },
                )
            }
        }
    }
}
