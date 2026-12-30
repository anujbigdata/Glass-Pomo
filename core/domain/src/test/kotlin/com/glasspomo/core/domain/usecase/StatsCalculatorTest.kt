package com.glasspomo.core.domain.usecase

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import com.glasspomo.core.domain.model.StatsPeriod
import com.glasspomo.core.domain.model.StopwatchSession
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

class StatsCalculatorTest {

    private val utc: ZoneId = ZoneId.of("UTC")
    private val newYork: ZoneId = ZoneId.of("America/New_York")
    private val kolkata: ZoneId = ZoneId.of("Asia/Kolkata")

    private fun localMs(dateTime: LocalDateTime, zone: ZoneId = utc): Long =
        dateTime.atZone(zone).toInstant().toEpochMilli()

    private fun instantMs(iso: String): Long = Instant.parse(iso).toEpochMilli()

    private fun session(
        id: Long,
        start: LocalDateTime,
        durationMs: Long,
        zone: ZoneId = utc,
    ): StopwatchSession {
        val startMs = localMs(start, zone)
        return StopwatchSession(
            id = id,
            startedAtEpochMs = startMs,
            endedAtEpochMs = startMs + durationMs,
            durationMs = durationMs,
        )
    }

    private fun sessionAt(id: Long, startIso: String, durationMs: Long): StopwatchSession {
        val startMs = instantMs(startIso)
        return StopwatchSession(
            id = id,
            startedAtEpochMs = startMs,
            endedAtEpochMs = startMs + durationMs,
            durationMs = durationMs,
        )
    }

    private fun noon(date: LocalDate, zone: ZoneId = utc): ZonedDateTime =
        date.atTime(12, 0).atZone(zone)

    @Test
    fun `daily buckets by local hour and aggregates correctly`() {
        val day = LocalDate.of(2026, 12, 26)
        val sessions = listOf(
            session(1, LocalDateTime.of(2026, 12, 26, 0, 15), 600_000),
            session(2, LocalDateTime.of(2026, 12, 26, 0, 45), 300_000),
            session(3, LocalDateTime.of(2026, 12, 26, 11, 30), 1_800_000),
            session(4, LocalDateTime.of(2026, 12, 26, 23, 59, 59), 180_000),
            session(5, LocalDateTime.of(2026, 12, 25, 23, 0), 1_200_000),
            session(6, LocalDateTime.of(2026, 12, 27, 0, 0), 420_000),
        )

        val snapshot = StatsCalculator.compute(StatsPeriod.DAILY, day, sessions, utc, noon(day))

        assertThat(snapshot.buckets.size).isEqualTo(24)
        assertThat(snapshot.buckets[0].label).isEqualTo("00")
        assertThat(snapshot.buckets[23].label).isEqualTo("23")
        assertThat(snapshot.buckets[0].title).isEqualTo("00:00 – 01:00")
        assertThat(snapshot.buckets[23].title).isEqualTo("23:00 – 00:00")
        assertThat(snapshot.buckets[0].totalMs).isEqualTo(900_000L)
        assertThat(snapshot.buckets[0].sessionCount).isEqualTo(2)
        assertThat(snapshot.buckets[11].totalMs).isEqualTo(1_800_000L)
        assertThat(snapshot.buckets[11].sessionCount).isEqualTo(1)
        assertThat(snapshot.buckets[23].totalMs).isEqualTo(180_000L)
        assertThat(snapshot.buckets[1].totalMs).isEqualTo(0L)
        assertThat(snapshot.buckets[1].sessionCount).isEqualTo(0)

        assertThat(snapshot.totalMs).isEqualTo(2_880_000L)
        assertThat(snapshot.sessionCount).isEqualTo(4)
        assertThat(snapshot.averageSessionMs).isEqualTo(720_000L)
        assertThat(snapshot.longestSessionMs).isEqualTo(1_800_000L)
        assertThat(snapshot.bestBucketIndex).isEqualTo(11)
        assertThat(snapshot.sessions.map { it.id }).containsExactly(4L, 3L, 2L, 1L)
        assertThat(snapshot.rangeTitle).isEqualTo("Today")
        assertThat(snapshot.rangeSubtitle).isEqualTo("Sat, Dec 26")
        assertThat(snapshot.canGoNext).isFalse()
        assertThat(snapshot.isCurrentPeriod).isTrue()
        assertThat(snapshot.hasSessions).isTrue()
    }

    @Test
    fun `daily empty day still has 24 zero buckets`() {
        val day = LocalDate.of(2026, 12, 26)
        val snapshot = StatsCalculator.compute(StatsPeriod.DAILY, day, emptyList(), utc, noon(day))
        assertThat(snapshot.buckets.size).isEqualTo(24)
        assertThat(snapshot.buckets.all { it.totalMs == 0L && it.sessionCount == 0 }).isTrue()
        assertThat(snapshot.bestBucketIndex).isNull()
        assertThat(snapshot.totalMs).isEqualTo(0L)
        assertThat(snapshot.hasSessions).isFalse()
    }

    @Test
    fun `daily navigation flags and titles`() {
        val today = LocalDate.of(2026, 12, 26)
        val prev = StatsCalculator.compute(StatsPeriod.DAILY, today.minusDays(1), emptyList(), utc, noon(today))
        assertThat(prev.rangeTitle).isEqualTo("Yesterday")
        assertThat(prev.canGoNext).isTrue()
        assertThat(prev.isCurrentPeriod).isFalse()

        val future = StatsCalculator.compute(StatsPeriod.DAILY, today.plusDays(1), emptyList(), utc, noon(today))
        assertThat(future.rangeTitle).isEqualTo("Tomorrow")
        assertThat(future.canGoNext).isFalse()

        val older = StatsCalculator.compute(StatsPeriod.DAILY, LocalDate.of(2026, 12, 20), emptyList(), utc, noon(today))
        assertThat(older.rangeTitle).isEqualTo("Sun, Dec 20, 2026")
        assertThat(older.canGoNext).isTrue()
    }

    @Test
    fun `daily session crossing midnight is bucketed by start only`() {
        val crossing = StopwatchSession(
            id = 1,
            startedAtEpochMs = localMs(LocalDateTime.of(2026, 12, 26, 23, 50)),
            endedAtEpochMs = localMs(LocalDateTime.of(2026, 12, 27, 0, 5)),
            durationMs = 900_000,
        )
        val now = noon(LocalDate.of(2026, 12, 26))

        val onStartDay = StatsCalculator.compute(StatsPeriod.DAILY, LocalDate.of(2026, 12, 26), listOf(crossing), utc, now)
        assertThat(onStartDay.buckets[23].totalMs).isEqualTo(900_000L)
        assertThat(onStartDay.totalMs).isEqualTo(900_000L)

        val onNextDay = StatsCalculator.compute(StatsPeriod.DAILY, LocalDate.of(2026, 12, 27), listOf(crossing), utc, now)
        assertThat(onNextDay.totalMs).isEqualTo(0L)
        assertThat(onNextDay.sessionCount).isEqualTo(0)
    }

    @Test
    fun `weekly normalizes to Monday and uses ISO day order`() {
        val wednesday = LocalDate.of(2026, 12, 23)
        val monday = LocalDate.of(2026, 12, 21)
        assertThat(StatsCalculator.normalizeAnchor(StatsPeriod.WEEKLY, wednesday)).isEqualTo(monday)

        val sessions = listOf(
            session(1, LocalDateTime.of(2026, 12, 20, 23, 59), 600_000),
            session(2, LocalDateTime.of(2026, 12, 21, 0, 0), 3_600_000),
            session(3, LocalDateTime.of(2026, 12, 23, 10, 0), 1_800_000),
            session(4, LocalDateTime.of(2026, 12, 27, 23, 59), 2_700_000),
            session(5, LocalDateTime.of(2026, 12, 28, 0, 0), 600_000),
        )
        val snapshot = StatsCalculator.compute(StatsPeriod.WEEKLY, wednesday, sessions, utc, noon(wednesday))

        assertThat(snapshot.buckets.map { it.label }).containsExactly("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        assertThat(snapshot.buckets.map { it.totalMs }).containsExactly(3_600_000L, 0L, 1_800_000L, 0L, 0L, 0L, 2_700_000L)
        assertThat(snapshot.totalMs).isEqualTo(8_100_000L)
        assertThat(snapshot.sessionCount).isEqualTo(3)
        assertThat(snapshot.bestBucketIndex).isEqualTo(0)
        assertThat(snapshot.rangeTitle).isEqualTo("Dec 21 – 27, 2026")
    }

    @Test
    fun `weekly navigation across year and month boundaries`() {
        val now = noon(LocalDate.of(2026, 12, 23))
        val yearEnd = StatsCalculator.compute(
            StatsPeriod.WEEKLY, LocalDate.of(2025, 12, 31), emptyList(), utc, noon(LocalDate.of(2025, 12, 31))
        )
        assertThat(yearEnd.rangeTitle).isEqualTo("Dec 29, 2025 – Jan 4, 2026")
        assertThat(yearEnd.rangeStartEpochMs).isEqualTo(instantMs("2025-12-29T00:00:00Z"))
        assertThat(yearEnd.rangeEndEpochMs).isEqualTo(instantMs("2026-01-05T00:00:00Z"))

        val crossMonth = StatsCalculator.compute(StatsPeriod.WEEKLY, LocalDate.of(2026, 11, 30), emptyList(), utc, now)
        assertThat(crossMonth.rangeTitle).isEqualTo("Nov 30 – Dec 6, 2026")
        assertThat(crossMonth.canGoNext).isTrue()
    }

    @Test
    fun `monthly handles non-leap and leap years`() {
        val now = noon(LocalDate.of(2026, 2, 15))
        val sessions = listOf(
            session(1, LocalDateTime.of(2026, 2, 1, 0, 0), 60_000),
            session(2, LocalDateTime.of(2026, 2, 28, 23, 59), 120_000),
        )
        val snapshot = StatsCalculator.compute(StatsPeriod.MONTHLY, LocalDate.of(2026, 2, 20), sessions, utc, now)
        assertThat(snapshot.buckets.size).isEqualTo(28)
        assertThat(snapshot.totalMs).isEqualTo(180_000L)
        assertThat(snapshot.bestBucketIndex).isEqualTo(27)
        assertThat(snapshot.rangeTitle).isEqualTo("February 2026")

        val leap = StatsCalculator.compute(
            StatsPeriod.MONTHLY, LocalDate.of(2024, 2, 10), emptyList(), utc, noon(LocalDate.of(2024, 2, 15))
        )
        assertThat(leap.buckets.size).isEqualTo(29)
    }

    @Test
    fun `yearly has twelve month buckets`() {
        val now = noon(LocalDate.of(2026, 6, 15))
        val sessions = listOf(
            session(1, LocalDateTime.of(2026, 1, 1, 0, 0), 1_800_000),
            session(2, LocalDateTime.of(2026, 12, 31, 23, 59), 2_700_000),
        )
        val snapshot = StatsCalculator.compute(StatsPeriod.YEARLY, LocalDate.of(2026, 8, 8), sessions, utc, now)
        assertThat(snapshot.buckets.size).isEqualTo(12)
        assertThat(snapshot.buckets[0].totalMs).isEqualTo(1_800_000L)
        assertThat(snapshot.buckets[11].totalMs).isEqualTo(2_700_000L)
        assertThat(snapshot.bestBucketIndex).isEqualTo(11)
        assertThat(snapshot.rangeTitle).isEqualTo("2026")
    }

    @Test
    fun `allTime includes empty gap months and respects zone`() {
        val sessions = listOf(
            session(1, LocalDateTime.of(2025, 12, 10, 9, 0), 60_000),
            session(2, LocalDateTime.of(2026, 2, 14, 10, 0), 120_000),
            session(3, LocalDateTime.of(2026, 4, 1, 0, 0), 30_000),
        )
        val snapshot = StatsCalculator.compute(
            StatsPeriod.ALL_TIME, LocalDate.of(2020, 1, 1), sessions, utc, noon(LocalDate.of(2026, 12, 26))
        )
        assertThat(snapshot.buckets.map { it.label }).containsExactly("Dec", "Jan", "Feb", "Mar", "Apr")
        assertThat(snapshot.rangeSubtitle).isEqualTo("Since Dec 2025")

        val empty = StatsCalculator.compute(
            StatsPeriod.ALL_TIME, LocalDate.of(2026, 12, 26), emptyList(), utc, noon(LocalDate.of(2026, 12, 26))
        )
        assertThat(empty.buckets).isEmpty()
        assertThat(empty.rangeSubtitle).isEqualTo("No sessions yet")
    }

    @Test
    fun `dst spring forward and fall back days handle 23h and 25h properly`() {
        val springDay = LocalDate.of(2026, 3, 8)
        val springBounds = StatsCalculator.rangeBounds(StatsPeriod.DAILY, springDay, newYork)!!
        assertThat(springBounds.second - springBounds.first).isEqualTo(23L * 3_600_000L)

        val fallDay = LocalDate.of(2026, 11, 1)
        val fallBounds = StatsCalculator.rangeBounds(StatsPeriod.DAILY, fallDay, newYork)!!
        assertThat(fallBounds.second - fallBounds.first).isEqualTo(25L * 3_600_000L)

        val fallSessions = listOf(
            sessionAt(1, "2026-11-01T05:30:00Z", 900_000),
            sessionAt(2, "2026-11-01T06:30:00Z", 1_500_000),
        )
        val fallSnapshot = StatsCalculator.compute(
            StatsPeriod.DAILY, fallDay, fallSessions, newYork, fallDay.atTime(12, 0).atZone(newYork)
        )
        assertThat(fallSnapshot.buckets[1].totalMs).isEqualTo(2_400_000L)
        assertThat(fallSnapshot.buckets[1].sessionCount).isEqualTo(2)
    }

    @Test
    fun `zone parameter controls range bounds and hour buckets`() {
        val sessions = listOf(
            sessionAt(1, "2026-12-26T18:00:00Z", 120_000),
            sessionAt(2, "2026-12-26T18:45:00Z", 180_000),
        )
        val nowIst = Instant.parse("2026-12-26T12:00:00Z").atZone(kolkata)
        val dec26Ist = StatsCalculator.compute(StatsPeriod.DAILY, LocalDate.of(2026, 12, 26), sessions, kolkata, nowIst)
        assertThat(dec26Ist.totalMs).isEqualTo(120_000L)
        assertThat(dec26Ist.buckets[23].totalMs).isEqualTo(120_000L)
    }
}
