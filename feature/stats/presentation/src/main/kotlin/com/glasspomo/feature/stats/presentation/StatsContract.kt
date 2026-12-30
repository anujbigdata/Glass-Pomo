package com.glasspomo.feature.stats.presentation

import androidx.compose.runtime.Stable
import com.glasspomo.core.domain.model.StatsPeriod
import com.glasspomo.core.domain.model.StopwatchSession
import com.glasspomo.core.presentation.UiText
import java.time.LocalDate

/** One-step undo for a destructive or editing action in the session history. */
sealed interface StatsUndo {
    data class SessionDeleted(val session: StopwatchSession) : StatsUndo
    data class SessionEdited(val previous: StopwatchSession) : StatsUndo
    data class HistoryCleared(val sessions: List<StopwatchSession>) : StatsUndo
}

@Stable
data class StatsState(
    val period: StatsPeriod = StatsPeriod.WEEKLY,
    val anchor: LocalDate = LocalDate.now(),
    val snapshot: StatsSnapshotUi? = null,
    val selectedBucketIndex: Int? = null,
    val editingSessionId: Long? = null,
    val editDurationMs: Long = 0L,
    val undo: StatsUndo? = null,
) {
    val selectedBucket: StatsBucketUi?
        get() = selectedBucketIndex?.let { index ->
            snapshot?.buckets?.getOrNull(index)
        }

    val editingSession: SessionUi?
        get() = editingSessionId?.let { id ->
            snapshot?.sessions?.firstOrNull { it.id == id }
        }
}

sealed interface StatsAction {
    data class OnSelectPeriod(val period: StatsPeriod) : StatsAction
    data object OnPreviousClick : StatsAction
    data object OnNextClick : StatsAction
    data object OnJumpToNowClick : StatsAction
    data class OnSelectBucket(val index: Int) : StatsAction
    data class OnExportToUri(val uriString: String) : StatsAction
    data class OnImportFromUri(val uriString: String) : StatsAction
    data class OnSessionLongPress(val id: Long) : StatsAction
    data object OnDismissSessionEditor : StatsAction
    data class OnEditDurationDelta(val deltaMs: Long) : StatsAction
    data object OnSaveSessionEdit : StatsAction
    data object OnDeleteEditingSession : StatsAction
    data object OnUndoLastAction : StatsAction
    data object OnDismissUndo : StatsAction
    data object OnClearAllHistory : StatsAction
}

sealed interface StatsEvent {
    data class Exported(val sessionCount: Int) : StatsEvent
    data class Imported(val sessionCount: Int) : StatsEvent
    data class ShowError(val message: UiText) : StatsEvent
}
