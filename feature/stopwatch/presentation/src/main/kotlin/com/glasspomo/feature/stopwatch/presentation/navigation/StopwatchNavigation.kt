package com.glasspomo.feature.stopwatch.presentation.navigation

import androidx.compose.ui.unit.Dp
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.glasspomo.feature.stopwatch.presentation.StopwatchRoot
import kotlinx.serialization.Serializable

@Serializable
data object StopwatchRoute

fun NavGraphBuilder.stopwatchGraph(
    topContentPadding: Dp,
    bottomContentPadding: Dp,
) {
    composable<StopwatchRoute> {
        StopwatchRoot(
            topContentPadding = topContentPadding,
            bottomContentPadding = bottomContentPadding,
            isActive = true,
        )
    }
}
