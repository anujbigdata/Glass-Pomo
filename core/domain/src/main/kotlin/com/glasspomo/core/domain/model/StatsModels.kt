package com.glasspomo.core.domain.model

enum class StatsPeriod(val label: String, val shortLabel: String) {
    DAILY("Daily", "Day"),
    WEEKLY("Weekly", "Week"),
    MONTHLY("Monthly", "Month"),
    YEARLY("Yearly", "Year"),
    ALL_TIME("All-time", "All"),
}

data class StatsBucket(
    val label: String,
    val title: String,
    val startEpochMs: Long,
    val endEpochMs: Long,
    val totalMs: Long,
    val sessionCount: Int,
)

data class StatsSnapshot(
    val period: StatsPeriod,
    val rangeStartEpochMs: Long,
    val rangeEndEpochMs: Long,
    val rangeTitle: String,
    val rangeSubtitle: String,
    val totalMs: Long,
    val sessionCount: Int,
    val averageSessionMs: Long,
    val longestSessionMs: Long,
    val buckets: List<StatsBucket>,
    val bestBucketIndex: Int?,
    val sessions: List<StopwatchSession>,
    val canGoNext: Boolean,
    val isCurrentPeriod: Boolean,
) {
    val hasSessions: Boolean get() = sessionCount > 0
}
