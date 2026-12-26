package com.amarpomo.app.feature.stats

import com.amarpomo.app.domain.model.StatsBucket
import com.amarpomo.app.domain.model.StatsPeriod
import com.amarpomo.app.domain.model.StatsSnapshot
import java.time.LocalDate

/** Immutable UI state for the stats screen. */
data class StatsUiState(
    val period: StatsPeriod,
    val anchor: LocalDate,
    val snapshot: StatsSnapshot? = null,
    val selectedBucketIndex: Int? = null,
) {
    val selectedBucket: StatsBucket?
        get() = selectedBucketIndex?.let { index ->
            snapshot?.buckets?.getOrNull(index)
        }
}

sealed interface StatsIntent {
    data class SelectPeriod(val period: StatsPeriod) : StatsIntent
    data object Previous : StatsIntent
    data object Next : StatsIntent
    data object JumpToNow : StatsIntent
    data class SelectBucket(val index: Int) : StatsIntent
}

/** Stats has no one-shot effects; kept for MVI symmetry. */
sealed interface StatsEffect
