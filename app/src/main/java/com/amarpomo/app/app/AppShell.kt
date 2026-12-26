package com.amarpomo.app.app

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.amarpomo.app.AppContainer
import com.amarpomo.app.core.glass.components.GlassNavBar
import com.amarpomo.app.core.glass.components.GlassNavTab
import com.amarpomo.app.core.ui.AppIcons
import com.amarpomo.app.feature.stats.StatsRoute
import com.amarpomo.app.feature.stats.StatsViewModel
import com.amarpomo.app.feature.stopwatch.StopwatchRoute
import com.amarpomo.app.feature.stopwatch.StopwatchViewModel

private object Routes {
    const val STOPWATCH = "stopwatch"
    const val STATS = "stats"
}

/**
 * Navigation shell: two destinations behind a floating liquid-glass bottom nav bar.
 * Both ViewModels are hoisted here (Activity-scoped) so the stopwatch stays alive while
 * the user browses stats.
 */
@Composable
fun AppShell(
    container: AppContainer,
    darkTheme: Boolean,
    glassEnabled: Boolean,
    onToggleGlass: () -> Unit,
    onToggleTheme: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Routes.STOPWATCH

    val stopwatchViewModel: StopwatchViewModel = viewModel(factory = StopwatchViewModel.factory(container))
    val statsViewModel: StatsViewModel = viewModel(factory = StatsViewModel.factory(container))

    val tabs = remember {
        listOf(
            GlassNavTab(label = "Stopwatch", icon = AppIcons.Timer),
            GlassNavTab(label = "Stats", icon = AppIcons.BarChart),
        )
    }
    val routes = remember { listOf(Routes.STOPWATCH, Routes.STATS) }
    val selectedIndex = if (currentRoute == Routes.STATS) 1 else 0

    // Keep scrollable content clear of the floating nav bar + system gesture inset.
    val navigationBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val contentBottomPadding = navigationBarInset + 104.dp

    Box(modifier = modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = Routes.STOPWATCH,
            modifier = Modifier.fillMaxSize(),
            enterTransition = { fadeIn(animationSpec = tween(durationMillis = 220, delayMillis = 40)) },
            exitTransition = { fadeOut(animationSpec = tween(durationMillis = 160)) },
            popEnterTransition = { fadeIn(animationSpec = tween(durationMillis = 220, delayMillis = 40)) },
            popExitTransition = { fadeOut(animationSpec = tween(durationMillis = 160)) },
        ) {
            composable(Routes.STOPWATCH) {
                StopwatchRoute(
                    viewModel = stopwatchViewModel,
                    darkTheme = darkTheme,
                    glassEnabled = glassEnabled,
                    onToggleGlass = onToggleGlass,
                    onToggleTheme = onToggleTheme,
                    bottomContentPadding = contentBottomPadding,
                )
            }
            composable(Routes.STATS) {
                StatsRoute(
                    viewModel = statsViewModel,
                    darkTheme = darkTheme,
                    glassEnabled = glassEnabled,
                    onToggleGlass = onToggleGlass,
                    onToggleTheme = onToggleTheme,
                    bottomContentPadding = contentBottomPadding,
                )
            }
        }

        GlassNavBar(
            tabs = tabs,
            selectedIndex = selectedIndex,
            onSelect = { index ->
                val route = routes.getOrNull(index) ?: return@GlassNavBar
                if (route != currentRoute) {
                    navController.navigate(route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 12.dp),
        )
    }
}
