package com.glasspomo.feature.stats.presentation

import androidx.compose.runtime.Immutable
import com.glasspomo.core.domain.model.StatsBucket
import com.glasspomo.core.domain.model.StatsPeriod
import com.glasspomo.core.domain.model.StatsSnapshot
import com.glasspomo.core.domain.model.StopwatchSession
import com.glasspomo.core.presentation.formatDuration
import com.glasspomo.core.presentation.formatSessionTimeRange
import com.glasspomo.core.presentation.formatShortDate
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

@Immutable
data class StatsBucketUi(
    val label: String,
    val title: String,
    val totalMs: Long,
    val formattedTotal: String,
    val sessionCount: Int,
)

@Immutable
data class SessionUi(
    val id: Long,
    val formattedDuration: String,
    val formattedTimeRange: String,
    val formattedDate: String,
    val startedAtEpochMs: Long = 0L,
    val endedAtEpochMs: Long = 0L,
    val durationMs: Long = 0L,
)

@Immutable
class YearlyHeatmapUi(
    val year: Int,
    val leadingDays: Int,
    val totalDays: Int,
    val weekCount: Int,
    val activeDays: Int,
    private val dayLevels: IntArray,
    val monthLabels: List<Pair<Int, String>>,
) {
    fun levelAt(dayIndex: Int): Int = dayLevels[dayIndex]

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is YearlyHeatmapUi) return false
        return year == other.year &&
            leadingDays == other.leadingDays &&
            totalDays == other.totalDays &&
            weekCount == other.weekCount &&
            activeDays == other.activeDays &&
            dayLevels.contentEquals(other.dayLevels) &&
            monthLabels == other.monthLabels
    }

    override fun hashCode(): Int {
        var result = year
        result = 31 * result + leadingDays
        result = 31 * result + totalDays
        result = 31 * result + weekCount
        result = 31 * result + activeDays
        result = 31 * result + dayLevels.contentHashCode()
        result = 31 * result + monthLabels.hashCode()
        return result
    }
}

@Immutable
data class StatsSnapshotUi(
    val period: StatsPeriod,
    val periodHeader: String,
    val rangeTitle: String,
    val rangeSubtitle: String,
    val totalFormatted: String,
    val averageFormatted: String,
    val longestFormatted: String,
    val sessionCount: Int,
    val buckets: List<StatsBucketUi>,
    val bestBucketIndex: Int?,
    val bestBucket: StatsBucketUi?,
    val sessions: List<SessionUi>,
    val canGoNext: Boolean,
    val isCurrentPeriod: Boolean,
    val yearlyHeatmap: YearlyHeatmapUi? = null,
) {
    val hasSessions: Boolean get() = sessionCount > 0
}

fun StatsSnapshot.toUi(zone: ZoneId = ZoneId.systemDefault()): StatsSnapshotUi {
    val bucketUis = buckets.map { it.toUi() }
    val bestBucketUi = bestBucketIndex?.let { bucketUis.getOrNull(it) }
    val heatmap = if (period == StatsPeriod.YEARLY) {
        val year = Instant.ofEpochMilli(rangeStartEpochMs).atZone(zone).year
        buildYearlyHeatmapUi(year, sessions, zone)
    } else {
        null
    }
    return StatsSnapshotUi(
        period = period,
        periodHeader = period.label.uppercase(Locale.US),
        rangeTitle = rangeTitle,
        rangeSubtitle = rangeSubtitle,
        totalFormatted = formatDuration(totalMs),
        averageFormatted = formatDuration(averageSessionMs),
        longestFormatted = formatDuration(longestSessionMs),
        sessionCount = sessionCount,
        buckets = bucketUis,
        bestBucketIndex = bestBucketIndex,
        bestBucket = bestBucketUi,
        sessions = sessions.map { it.toUi(period, zone) },
        canGoNext = canGoNext,
        isCurrentPeriod = isCurrentPeriod,
        yearlyHeatmap = heatmap,
    )
}

private fun buildYearlyHeatmapUi(
    year: Int,
    sessions: List<StopwatchSession>,
    zone: ZoneId,
): YearlyHeatmapUi {
    val firstDay = LocalDate.of(year, 1, 1)
    val leadingDays = firstDay.dayOfWeek.value - 1
    val totalDays = firstDay.lengthOfYear()
    val weekCount = (leadingDays + totalDays + 6) / 7
    val dailyTotals = LongArray(totalDays)
    for (session in sessions) {
        val localDate = Instant.ofEpochMilli(session.startedAtEpochMs).atZone(zone).toLocalDate()
        if (localDate.year == year) {
            val dayIndex = localDate.dayOfYear - 1
            if (dayIndex in 0 until totalDays) {
                dailyTotals[dayIndex] += session.durationMs.coerceAtLeast(0L)
            }
        }
    }
    var activeDays = 0
    val dayLevels = IntArray(totalDays)
    for (i in 0 until totalDays) {
        val total = dailyTotals[i]
        if (total > 0L) activeDays++
        dayLevels[i] = when {
            total <= 0L -> 0
            total < 60_000L -> 1
            total < 300_000L -> 2
            total < 900_000L -> 3
            else -> 4
        }
    }
    val locale = Locale.getDefault()
    val monthLabels = (1..12).map { month ->
        val date = LocalDate.of(year, month, 1)
        val week = (leadingDays + date.dayOfYear - 1) / 7
        week to date.month.getDisplayName(TextStyle.SHORT, locale).take(3)
    }
    return YearlyHeatmapUi(
        year = year,
        leadingDays = leadingDays,
        totalDays = totalDays,
        weekCount = weekCount,
        activeDays = activeDays,
        dayLevels = dayLevels,
        monthLabels = monthLabels,
    )
}

fun StatsBucket.toUi(): StatsBucketUi = StatsBucketUi(
    label = label,
    title = title,
    totalMs = totalMs,
    formattedTotal = formatDuration(totalMs),
    sessionCount = sessionCount,
)

fun StopwatchSession.toUi(
    period: StatsPeriod,
    zone: ZoneId = ZoneId.systemDefault(),
): SessionUi {
    val includeYear = period == StatsPeriod.YEARLY || period == StatsPeriod.ALL_TIME || run {
        val startYear = Instant.ofEpochMilli(startedAtEpochMs).atZone(zone).year
        val endYear = Instant.ofEpochMilli(endedAtEpochMs).atZone(zone).year
        startYear != endYear
    }
    return SessionUi(
        id = id,
        formattedDuration = formatDuration(durationMs),
        formattedTimeRange = formatSessionTimeRange(startedAtEpochMs, endedAtEpochMs, zone),
        formattedDate = formatShortDate(startedAtEpochMs, includeYear = includeYear, zone = zone),
        startedAtEpochMs = startedAtEpochMs,
        endedAtEpochMs = endedAtEpochMs,
        durationMs = durationMs,
    )
}
