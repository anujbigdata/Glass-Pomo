package com.glasspomo.feature.stats.presentation.navigation

import androidx.compose.ui.unit.Dp
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.glasspomo.feature.stats.presentation.StatsRoot
import kotlinx.serialization.Serializable

@Serializable
data object StatsRoute

fun NavGraphBuilder.statsGraph(
    topContentPadding: Dp,
    bottomContentPadding: Dp,
) {
    composable<StatsRoute> {
        StatsRoot(
            topContentPadding = topContentPadding,
            bottomContentPadding = bottomContentPadding,
        )
    }
}
