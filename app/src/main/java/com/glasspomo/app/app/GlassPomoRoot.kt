package com.glasspomo.app.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.ui.unit.max
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.FrameRateCategory
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.preferredFrameRate
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.glasspomo.app.R
import com.glasspomo.core.designsystem.theme.AmbientBackground
import com.glasspomo.core.designsystem.theme.GlassPomoTheme
import com.glasspomo.core.designsystem.theme.GlassPomoThemeStyle
import com.glasspomo.core.domain.model.AppThemeStyle
import com.glasspomo.core.domain.model.ThemeMode
import com.glasspomo.feature.stats.presentation.StatsRoot
import com.glasspomo.feature.stopwatch.presentation.StopwatchRoot
import dev.liquiddroid.compose.GlassSettings
import dev.liquiddroid.compose.LiquidDock
import dev.liquiddroid.compose.LiquidDockItem
import dev.liquiddroid.compose.LiquidDockSymbol
import dev.liquiddroid.compose.LiquidScaffold
import dev.liquiddroid.compose.LiquidWallpaperLayer
import dev.liquiddroid.liquid.GlassAppearance
import org.koin.androidx.compose.koinViewModel

private enum class AppTab {
    STOPWATCH,
    STATS,
    SETTINGS,
}

private val OrderedTabs = listOf(AppTab.STOPWATCH, AppTab.STATS, AppTab.SETTINGS)
private val TabWarmupOrder = listOf(AppTab.STATS, AppTab.SETTINGS)

@Composable
fun GlassPomoRoot(
    viewModel: AppShellViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (state.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val designStyle = remember(state.themeStyle) {
        GlassPomoThemeStyle.valueOf(state.themeStyle.name)
    }

    val glassSettings = remember(darkTheme, state.glassPreferences, state.themeStyle) {
        GlassSettings(
            appearance = if (darkTheme) GlassAppearance.Dark else GlassAppearance.Light,
            reducedTransparency = !state.glassPreferences.liquidGlassEnabled,
            refraction = state.glassPreferences.liquidGlassEnabled &&
                !state.glassPreferences.betterPerformanceForGlass,
            adaptiveColor = state.themeStyle != AppThemeStyle.OBSIDIAN,
            diffusion = state.glassPreferences.glassDiffusion.coerceIn(0f, 1f),
            haptics = true,
        )
    }

    GlassPomoTheme(
        darkTheme = darkTheme,
        themeStyle = designStyle,
        glassSettings = glassSettings,
    ) {
        CompositionLocalProvider(
            LocalOverscrollFactory provides rememberLiquidOverscrollFactory(),
        ) {
            when {
                !state.settingsLoaded -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
                state.userName.isNullOrBlank() -> WelcomeScreen(
                    onContinue = { name -> viewModel.onAction(AppShellAction.OnSaveUserName(name)) },
                )
                else -> {
                    val onShellAction = remember(viewModel) { viewModel::onAction }
                    AppShell(
                        state = state,
                        effectiveDark = darkTheme,
                        onAction = onShellAction,
                    )
                }
            }
        }
    }
}

@Composable
private fun AppShell(
    state: AppShellState,
    effectiveDark: Boolean,
    onAction: (AppShellAction) -> Unit,
) {
    var selectedTab by rememberSaveable { mutableStateOf(AppTab.STOPWATCH) }

    BackHandler(enabled = selectedTab != AppTab.STOPWATCH) {
        selectedTab = AppTab.STOPWATCH
    }

    val stopwatchLabel = stringResource(R.string.tab_stopwatch)
    val statsLabel = stringResource(R.string.tab_stats)
    val settingsLabel = stringResource(R.string.tab_settings)
    val dockItems = remember(stopwatchLabel, statsLabel, settingsLabel) {
        listOf(
            LiquidDockItem(
                key = AppTab.STOPWATCH,
                label = stopwatchLabel,
                symbol = LiquidDockSymbol.Clock,
                selectedSymbol = LiquidDockSymbol.ClockFilled,
            ),
            LiquidDockItem(
                key = AppTab.STATS,
                label = statsLabel,
                symbol = LiquidDockSymbol.Waveform,
            ),
            LiquidDockItem(
                key = AppTab.SETTINGS,
                label = settingsLabel,
                symbol = LiquidDockSymbol.Gearshape,
            ),
        )
    }

    val edgeBlur = state.glassPreferences.liquidGlassEnabled &&
        state.glassPreferences.progressiveBlurEnabled

    val selectTab = remember { { tab: AppTab -> selectedTab = tab } }
    val staticWallpaper: @Composable BoxScope.() -> Unit = remember {
        {
            AmbientBackground(
                modifier = Modifier.fillMaxSize(),
                animated = false,
            )
        }
    }

    // Static wallpaper layer unlocks Glasmio's SharedBackdropMipCache and keeps the ambient
    // aura mounted permanently so tab transitions never snap or re-compose it.
    LiquidWallpaperLayer(
        modifier = Modifier
            .fillMaxSize()
            .preferredFrameRate(FrameRateCategory.High),
        wallpaper = staticWallpaper,
    ) {
        LiquidScaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            edgeBlur = edgeBlur,
            bottomBar = {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    LiquidDock(
                        items = dockItems,
                        selectedKey = selectedTab,
                        onSelected = selectTab,
                        onSearch = null,
                        // Tab changes keep the dock at its full centered width.
                        onExpand = {},
                    )
                }
            },
        ) { scaffoldPadding ->
            val systemTopPadding = WindowInsets.statusBars
                .union(WindowInsets.displayCutout)
                .asPaddingValues()
                .calculateTopPadding()
            val topPadding = max(scaffoldPadding.calculateTopPadding(), systemTopPadding)
            val bottomPadding = scaffoldPadding.calculateBottomPadding()

            val isStopwatchActive = remember { { selectedTab == AppTab.STOPWATCH } }
            val renderTab: @Composable (AppTab) -> Unit = remember(
                topPadding,
                bottomPadding,
                state.themeStyle,
                effectiveDark,
                state.userName,
                state.glassPreferences,
                onAction,
            ) {
                { tab ->
                    when (tab) {
                        AppTab.STOPWATCH -> StopwatchRoot(
                            topContentPadding = topPadding,
                            bottomContentPadding = bottomPadding,
                            isActiveProvider = isStopwatchActive,
                        )
                        AppTab.STATS -> StatsRoot(
                            topContentPadding = topPadding,
                            bottomContentPadding = bottomPadding,
                        )
                        AppTab.SETTINGS -> SettingsScreen(
                            themeStyle = state.themeStyle,
                            effectiveDark = effectiveDark,
                            userName = state.userName,
                            glassPreferences = state.glassPreferences,
                            topContentPadding = topPadding,
                            bottomContentPadding = bottomPadding,
                            onAction = onAction,
                        )
                    }
                }
            }

            CarouselTabHost(
                selected = selectedTab,
                tabs = OrderedTabs,
                prepare = TabWarmupOrder,
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds(),
                content = renderTab,
            )
        }
    }
}
