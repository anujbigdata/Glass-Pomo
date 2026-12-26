package com.amarpomo.app.domain.usecase

import com.amarpomo.app.domain.model.StatsBucket
import com.amarpomo.app.domain.model.StatsPeriod
import com.amarpomo.app.domain.model.StatsSnapshot
import com.amarpomo.app.domain.model.StopwatchSession
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/**
 * Pure range math, bucketing and aggregation for the stats screen. All instants are
 * converted with an explicit [ZoneId]; sessions are always bucketed by their start time.
 */
object StatsCalculator {

    private val UsLocale: Locale = Locale.US
    private val DayDateYearFormatter = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", UsLocale)
    private val ShortDateFormatter = DateTimeFormatter.ofPattern("EEE, MMM d", UsLocale)
    private val MonthDayFormatter = DateTimeFormatter.ofPattern("MMM d", UsLocale)
    private val MonthDayYearFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", UsLocale)
    private val MonthYearFormatter = DateTimeFormatter.ofPattern("MMM yyyy", UsLocale)

    /** Canonical anchor for a period: a day, the week's Monday, the 1st, or Jan 1. */
    fun normalizeAnchor(period: StatsPeriod, date: LocalDate): LocalDate = when (period) {
        StatsPeriod.DAILY, StatsPeriod.ALL_TIME -> date
        StatsPeriod.WEEKLY -> date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        StatsPeriod.MONTHLY -> date.withDayOfMonth(1)
        StatsPeriod.YEARLY -> date.withDayOfYear(1)
    }

    /** Moves a normalized anchor by whole periods. ALL_TIME never moves. */
    fun step(period: StatsPeriod, anchor: LocalDate, direction: Int): LocalDate = when (period) {
        StatsPeriod.DAILY -> anchor.plusDays(direction.toLong())
        StatsPeriod.WEEKLY -> anchor.plusWeeks(direction.toLong())
        StatsPeriod.MONTHLY -> anchor.plusMonths(direction.toLong())
        StatsPeriod.YEARLY -> anchor.plusYears(direction.toLong())
        StatsPeriod.ALL_TIME -> anchor
    }

    /**
     * Half-open range `[startEpochMs, endEpochMs)` of the selected period in [zone], or
     * `null` for ALL_TIME (whose range is derived from the data).
     */
    fun rangeBounds(period: StatsPeriod, anchor: LocalDate, zone: ZoneId): Pair<Long, Long>? {
        if (period == StatsPeriod.ALL_TIME) return null
        val startDate = normalizeAnchor(period, anchor)
        val endDate = when (period) {
            StatsPeriod.DAILY -> startDate.plusDays(1)
            StatsPeriod.WEEKLY -> startDate.plusWeeks(1)
            StatsPeriod.MONTHLY -> startDate.plusMonths(1)
            StatsPeriod.YEARLY -> startDate.plusYears(1)
            StatsPeriod.ALL_TIME -> startDate
        }
        val start = startDate.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = endDate.atStartOfDay(zone).toInstant().toEpochMilli()
        return start to end
    }

    /**
     * Builds the snapshot for [anchor]. For every period except ALL_TIME, [sessions]
     * should be the sessions inside [rangeBounds] (they are filtered defensively here);
     * for ALL_TIME pass every session.
     */
    fun compute(
        period: StatsPeriod,
        anchor: LocalDate,
        sessions: List<StopwatchSession>,
        zone: ZoneId,
        now: ZonedDateTime,
    ): StatsSnapshot {
        val today = now.withZoneSameInstant(zone).toLocalDate()
        val normalized = normalizeAnchor(period, anchor)
        return if (period == StatsPeriod.ALL_TIME) {
            computeAllTime(sessions, zone, today)
        } else {
            computePeriod(period, normalized, sessions, zone, today)
        }
    }

    private fun computePeriod(
        period: StatsPeriod,
        anchor: LocalDate,
        input: List<StopwatchSession>,
        zone: ZoneId,
        today: LocalDate,
    ): StatsSnapshot {
        val bounds = rangeBounds(period, anchor, zone)
            ?: error("ALL_TIME has no fixed range")
        val (startMs, endMs) = bounds

        val sessions = input.asSequence()
            .filter { it.startedAtEpochMs in startMs until endMs }
            .sortedByDescending { it.startedAtEpochMs }
            .toList()

        val specs: List<BucketSpec> = when (period) {
            StatsPeriod.DAILY -> dailyBuckets(anchor, zone)
            StatsPeriod.WEEKLY -> weeklyBuckets(anchor, zone)
            StatsPeriod.MONTHLY -> monthlyBuckets(anchor, zone)
            StatsPeriod.YEARLY -> yearlyBuckets(anchor, zone)
            StatsPeriod.ALL_TIME -> emptyList()
        }

        val totals = LongArray(specs.size)
        val counts = IntArray(specs.size)
        for (session in sessions) {
            val local = Instant.ofEpochMilli(session.startedAtEpochMs).atZone(zone)
            val index = when (period) {
                StatsPeriod.DAILY -> local.hour
                StatsPeriod.WEEKLY -> ChronoUnit.DAYS.between(anchor, local.toLocalDate()).toInt()
                StatsPeriod.MONTHLY -> local.dayOfMonth - 1
                StatsPeriod.YEARLY -> local.monthValue - 1
                StatsPeriod.ALL_TIME -> -1
            }
            if (index in specs.indices) {
                totals[index] += session.durationMs.coerceAtLeast(0L)
                counts[index] += 1
            }
        }

        val buckets = specs.mapIndexed { i, spec ->
            StatsBucket(
                label = spec.label,
                title = spec.title,
                startEpochMs = spec.startMs,
                endEpochMs = spec.endMs,
                totalMs = totals[i],
                sessionCount = counts[i],
            )
        }
        val aggregate = aggregate(sessions, totals, counts)

        val currentAnchor = normalizeAnchor(period, today)
        val nextAnchor = normalizeAnchor(period, step(period, anchor, +1))
        val canGoNext = nextAnchor <= currentAnchor
        val isCurrentPeriod = anchor == currentAnchor

        val rangeTitle = when (period) {
            StatsPeriod.DAILY -> when (anchor) {
                today -> "Today"
                today.minusDays(1) -> "Yesterday"
                today.plusDays(1) -> "Tomorrow"
                else -> anchor.format(DayDateYearFormatter)
            }
            StatsPeriod.WEEKLY -> formatWeekRange(anchor)
            StatsPeriod.MONTHLY -> "${anchor.month.getDisplayName(TextStyle.FULL, UsLocale)} ${anchor.year}"
            StatsPeriod.YEARLY -> anchor.year.toString()
            StatsPeriod.ALL_TIME -> "All time"
        }
        val rangeSubtitle = when (period) {
            // Short and navigator-friendly ("Sat, Dec 26"); the full date lives in the hero card's range title.
            StatsPeriod.DAILY -> anchor.format(ShortDateFormatter)
            StatsPeriod.WEEKLY -> "Weekly total"
            StatsPeriod.MONTHLY -> "Monthly total"
            StatsPeriod.YEARLY -> "Yearly total"
            StatsPeriod.ALL_TIME -> "All-time total"
        }

        return StatsSnapshot(
            period = period,
            rangeStartEpochMs = startMs,
            rangeEndEpochMs = endMs,
            rangeTitle = rangeTitle,
            rangeSubtitle = rangeSubtitle,
            totalMs = aggregate.totalMs,
            sessionCount = aggregate.sessionCount,
            averageSessionMs = aggregate.averageMs,
            longestSessionMs = aggregate.longestMs,
            buckets = buckets,
            bestBucketIndex = aggregate.bestIndex,
            sessions = sessions,
            canGoNext = canGoNext,
            isCurrentPeriod = isCurrentPeriod,
        )
    }

    private fun computeAllTime(
        input: List<StopwatchSession>,
        zone: ZoneId,
        today: LocalDate,
    ): StatsSnapshot {
        val sessions = input.sortedByDescending { it.startedAtEpochMs }
        if (sessions.isEmpty()) {
            val month = YearMonth.from(today)
            val startMs = month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val endMs = month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
            return StatsSnapshot(
                period = StatsPeriod.ALL_TIME,
                rangeStartEpochMs = startMs,
                rangeEndEpochMs = endMs,
                rangeTitle = "All time",
                rangeSubtitle = "No sessions yet",
                totalMs = 0L,
                sessionCount = 0,
                averageSessionMs = 0L,
                longestSessionMs = 0L,
                buckets = emptyList(),
                bestBucketIndex = null,
                sessions = emptyList(),
                canGoNext = false,
                isCurrentPeriod = true,
            )
        }

        val earliestMs = sessions.minOf { it.startedAtEpochMs }
        val latestMs = sessions.maxOf { it.startedAtEpochMs }
        val startMonth = YearMonth.from(Instant.ofEpochMilli(earliestMs).atZone(zone).toLocalDate())
        val endMonth = YearMonth.from(Instant.ofEpochMilli(latestMs).atZone(zone).toLocalDate())
        val monthCount = (ChronoUnit.MONTHS.between(startMonth, endMonth) + 1)
            .coerceIn(1L, 2400L)
            .toInt()

        val totals = LongArray(monthCount)
        val counts = IntArray(monthCount)
        for (session in sessions) {
            val date = Instant.ofEpochMilli(session.startedAtEpochMs).atZone(zone).toLocalDate()
            val index = ChronoUnit.MONTHS.between(startMonth, YearMonth.from(date)).toInt()
            if (index in 0 until monthCount) {
                totals[index] += session.durationMs.coerceAtLeast(0L)
                counts[index] += 1
            }
        }

        val buckets = (0 until monthCount).map { i ->
            val yearMonth = startMonth.plusMonths(i.toLong())
            val first = yearMonth.atDay(1)
            BucketSpec(
                label = first.month.getDisplayName(TextStyle.SHORT, UsLocale),
                title = "${first.month.getDisplayName(TextStyle.FULL, UsLocale)} ${yearMonth.year}",
                startMs = first.atStartOfDay(zone).toInstant().toEpochMilli(),
                endMs = first.plusMonths(1).atStartOfDay(zone).toInstant().toEpochMilli(),
            )
        }.mapIndexed { i, spec ->
            StatsBucket(
                label = spec.label,
                title = spec.title,
                startEpochMs = spec.startMs,
                endEpochMs = spec.endMs,
                totalMs = totals[i],
                sessionCount = counts[i],
            )
        }

        val aggregate = aggregate(sessions, totals, counts)
        val rangeStart = startMonth.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val rangeEnd = endMonth.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()

        return StatsSnapshot(
            period = StatsPeriod.ALL_TIME,
            rangeStartEpochMs = rangeStart,
            rangeEndEpochMs = rangeEnd,
            rangeTitle = "All time",
            rangeSubtitle = "Since ${startMonth.format(MonthYearFormatter)}",
            totalMs = aggregate.totalMs,
            sessionCount = aggregate.sessionCount,
            averageSessionMs = aggregate.averageMs,
            longestSessionMs = aggregate.longestMs,
            buckets = buckets,
            bestBucketIndex = aggregate.bestIndex,
            sessions = sessions,
            canGoNext = false,
            isCurrentPeriod = true,
        )
    }

    private fun aggregate(
        sessions: List<StopwatchSession>,
        bucketTotals: LongArray,
        bucketCounts: IntArray,
    ): Aggregate {
        var total = 0L
        var longest = 0L
        for (session in sessions) {
            val duration = session.durationMs.coerceAtLeast(0L)
            total += duration
            if (duration > longest) longest = duration
        }
        val count = sessions.size
        var bestIndex: Int? = null
        var bestTotal = 0L
        for (i in bucketTotals.indices) {
            if (bucketCounts[i] > 0 && bucketTotals[i] > bestTotal) {
                bestTotal = bucketTotals[i]
                bestIndex = i
            }
        }
        return Aggregate(
            totalMs = total,
            sessionCount = count,
            averageMs = if (count > 0) total / count else 0L,
            longestMs = longest,
            bestIndex = bestIndex,
        )
    }

    private fun formatWeekRange(monday: LocalDate): String {
        val sunday = monday.plusDays(6)
        return when {
            monday.year == sunday.year && monday.month == sunday.month ->
                "${monday.format(MonthDayFormatter)} – ${sunday.dayOfMonth}, ${sunday.year}"
            monday.year == sunday.year ->
                "${monday.format(MonthDayFormatter)} – ${sunday.format(MonthDayFormatter)}, ${sunday.year}"
            else ->
                "${monday.format(MonthDayYearFormatter)} – ${sunday.format(MonthDayYearFormatter)}"
        }
    }

    private fun dailyBuckets(day: LocalDate, zone: ZoneId): List<BucketSpec> =
        (0..23).map { hour ->
            val start = if (hour == 0) {
                day.atStartOfDay(zone)
            } else {
                day.atTime(hour, 0).atZone(zone)
            }
            val end = if (hour == 23) {
                day.plusDays(1).atStartOfDay(zone)
            } else {
                day.atTime(hour + 1, 0).atZone(zone)
            }
            BucketSpec(
                label = String.format(UsLocale, "%02d", hour),
                title = if (hour == 23) "23:00 – 00:00" else String.format(UsLocale, "%02d:00 – %02d:00", hour, hour + 1),
                startMs = start.toInstant().toEpochMilli(),
                endMs = end.toInstant().toEpochMilli(),
            )
        }

    private fun weeklyBuckets(monday: LocalDate, zone: ZoneId): List<BucketSpec> =
        (0..6).map { offset ->
            val day = monday.plusDays(offset.toLong())
            BucketSpec(
                label = day.dayOfWeek.getDisplayName(TextStyle.SHORT, UsLocale),
                title = day.format(DateTimeFormatter.ofPattern("EEE, MMM d", UsLocale)),
                startMs = day.atStartOfDay(zone).toInstant().toEpochMilli(),
                endMs = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(),
            )
        }

    private fun monthlyBuckets(first: LocalDate, zone: ZoneId): List<BucketSpec> =
        (0 until first.lengthOfMonth()).map { offset ->
            val day = first.plusDays(offset.toLong())
            BucketSpec(
                label = day.dayOfMonth.toString(),
                title = day.format(DateTimeFormatter.ofPattern("EEE, MMM d", UsLocale)),
                startMs = day.atStartOfDay(zone).toInstant().toEpochMilli(),
                endMs = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(),
            )
        }

    private fun yearlyBuckets(jan1: LocalDate, zone: ZoneId): List<BucketSpec> =
        (1..12).map { monthNumber ->
            val month = Month.of(monthNumber)
            val first = LocalDate.of(jan1.year, month, 1)
            BucketSpec(
                label = month.getDisplayName(TextStyle.SHORT, UsLocale),
                title = "${month.getDisplayName(TextStyle.FULL, UsLocale)} ${jan1.year}",
                startMs = first.atStartOfDay(zone).toInstant().toEpochMilli(),
                endMs = first.plusMonths(1).atStartOfDay(zone).toInstant().toEpochMilli(),
            )
        }

    private data class BucketSpec(
        val label: String,
        val title: String,
        val startMs: Long,
        val endMs: Long,
    )

    private data class Aggregate(
        val totalMs: Long,
        val sessionCount: Int,
        val averageMs: Long,
        val longestMs: Long,
        val bestIndex: Int?,
    )
}
