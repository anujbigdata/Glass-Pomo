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
    /** Requests an export JSON payload from the ViewModel. */
    data object ExportData : StatsIntent
    /** Requests an import from the given JSON text. */
    data class ImportData(val json: String) : StatsIntent
}

sealed interface StatsEffect {
    /** Carries the exported JSON payload for the screen to write via SAF. */
    data class ExportReady(val json: String) : StatsEffect
    /** Reported after an import/restore completes successfully. */
    data class Imported(val sessionCount: Int) : StatsEffect
    /** Reported when import/export fails. */
    data class Failure(val message: String) : StatsEffect
}
