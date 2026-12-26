package com.amarpomo.app.domain.model

enum class StatsPeriod(val label: String, val shortLabel: String) {
    DAILY("Daily", "Day"),
    WEEKLY("Weekly", "Week"),
    MONTHLY("Monthly", "Month"),
    YEARLY("Yearly", "Year"),
    ALL_TIME("All-time", "All"),
}

/** One bar in the activity chart. */
data class StatsBucket(
    /** Short axis label: `"00"`, `"Mon"`, `"12"`, `"Jan"`. */
    val label: String,
    /** Long name for the selected-bar readout: `"Mon, Dec 22"`, `"December 2026"`. */
    val title: String,
    val startEpochMs: Long,
    val endEpochMs: Long,
    val totalMs: Long,
    val sessionCount: Int,
)

/** Everything the stats screen renders for one period + anchor + database state. */
data class StatsSnapshot(
    val period: StatsPeriod,
    /** Start of the selected period (local midnight-ish, epoch ms). */
    val rangeStartEpochMs: Long,
    /** Exclusive end of the selected period. */
    val rangeEndEpochMs: Long,
    val rangeTitle: String,
    val rangeSubtitle: String,
    val totalMs: Long,
    val sessionCount: Int,
    val averageSessionMs: Long,
    val longestSessionMs: Long,
    val buckets: List<StatsBucket>,
    val bestBucketIndex: Int?,
    /** Sessions in the range, newest first. */
    val sessions: List<StopwatchSession>,
    val canGoNext: Boolean,
    /** True when the selected range is the one containing "now" (jump-to-now disabled). */
    val isCurrentPeriod: Boolean,
) {
    val hasSessions: Boolean get() = sessionCount > 0
}
