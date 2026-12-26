package com.amarpomo.app.domain.usecase

import com.amarpomo.app.domain.model.StatsPeriod
import com.amarpomo.app.domain.model.StopwatchSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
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

    // ------------------------------------------------------------------ Daily

    @Test
    fun daily_bucketsByLocalHour_andAggregatesCorrectly() {
        val day = LocalDate.of(2026, 12, 26)
        val sessions = listOf(
            session(1, LocalDateTime.of(2026, 12, 26, 0, 15), 600_000),   // hour 0: 10m
            session(2, LocalDateTime.of(2026, 12, 26, 0, 45), 300_000),   // hour 0: 5m
            session(3, LocalDateTime.of(2026, 12, 26, 11, 30), 1_800_000), // hour 11: 30m
            session(4, LocalDateTime.of(2026, 12, 26, 23, 59, 59), 180_000), // hour 23: 3m
            session(5, LocalDateTime.of(2026, 12, 25, 23, 0), 1_200_000), // previous day — excluded
            session(6, LocalDateTime.of(2026, 12, 27, 0, 0), 420_000),    // next day midnight — excluded
        )

        val snapshot = StatsCalculator.compute(StatsPeriod.DAILY, day, sessions, utc, noon(day))
        // Anchor is not mutated by un-normalized input elsewhere; compute(day) filters to the day.
        val timed = StatsCalculator.compute(StatsPeriod.DAILY, day, sessions, utc, noon(day))

        assertEquals(24, snapshot.buckets.size)
        assertEquals("00", snapshot.buckets[0].label)
        assertEquals("23", snapshot.buckets[23].label)
        assertEquals("00:00 – 01:00", snapshot.buckets[0].title)
        assertEquals("23:00 – 00:00", snapshot.buckets[23].title)

        assertEquals(900_000L, snapshot.buckets[0].totalMs)
        assertEquals(2, snapshot.buckets[0].sessionCount)
        assertEquals(1_800_000L, snapshot.buckets[11].totalMs)
        assertEquals(1, snapshot.buckets[11].sessionCount)
        assertEquals(180_000L, snapshot.buckets[23].totalMs)
        assertEquals(0L, snapshot.buckets[1].totalMs)
        assertEquals(0, snapshot.buckets[1].sessionCount)

        assertEquals(2_880_000L, timed.totalMs)
        assertEquals(4, timed.sessionCount)
        assertEquals(720_000L, timed.averageSessionMs)
        assertEquals(1_800_000L, timed.longestSessionMs)
        assertEquals(11, timed.bestBucketIndex)
        assertEquals(listOf(4L, 3L, 2L, 1L), timed.sessions.map { it.id })

        assertEquals(localMs(LocalDateTime.of(2026, 12, 26, 0, 0)), timed.rangeStartEpochMs)
        assertEquals(localMs(LocalDateTime.of(2026, 12, 27, 0, 0)), timed.rangeEndEpochMs)
        assertEquals("Today", timed.rangeTitle)
        assertEquals("Sat, Dec 26", timed.rangeSubtitle)
        assertFalse(timed.canGoNext)
        assertTrue(timed.isCurrentPeriod)
        assertTrue(timed.hasSessions)
    }

    @Test
    fun daily_emptyDay_stillHas24ZeroBuckets() {
        val day = LocalDate.of(2026, 12, 26)
        val snapshot = StatsCalculator.compute(StatsPeriod.DAILY, day, emptyList(), utc, noon(day))
        assertEquals(24, snapshot.buckets.size)
        assertTrue(snapshot.buckets.all { it.totalMs == 0L && it.sessionCount == 0 })
        assertNull(snapshot.bestBucketIndex)
        assertEquals(0L, snapshot.totalMs)
        assertEquals(0, snapshot.sessionCount)
        assertEquals(0L, snapshot.averageSessionMs)
        assertEquals(0L, snapshot.longestSessionMs)
        assertFalse(snapshot.hasSessions)
    }

    @Test
    fun daily_navigationFlagsAndTitles() {
        val today = LocalDate.of(2026, 12, 26)
        val yesterday = LocalDate.of(2026, 12, 25)
        val tomorrow = LocalDate.of(2026, 12, 27)

        val prev = StatsCalculator.compute(StatsPeriod.DAILY, yesterday, emptyList(), utc, noon(today))
        assertEquals("Yesterday", prev.rangeTitle)
        assertEquals("Fri, Dec 25", prev.rangeSubtitle)
        assertTrue(prev.canGoNext)
        assertFalse(prev.isCurrentPeriod)

        val future = StatsCalculator.compute(StatsPeriod.DAILY, tomorrow, emptyList(), utc, noon(today))
        assertEquals("Tomorrow", future.rangeTitle)
        assertFalse(future.canGoNext)
        assertFalse(future.isCurrentPeriod)

        val older = StatsCalculator.compute(
            StatsPeriod.DAILY,
            LocalDate.of(2026, 12, 20),
            emptyList(),
            utc,
            noon(today),
        )
        assertEquals("Sun, Dec 20, 2026", older.rangeTitle)
        assertEquals("Sun, Dec 20", older.rangeSubtitle)
        assertTrue(older.canGoNext)
        assertFalse(older.isCurrentPeriod)
    }

    @Test
    fun daily_sessionCrossingMidnight_isBucketedByStartOnly() {
        val crossing = StopwatchSession(
            id = 1,
            startedAtEpochMs = localMs(LocalDateTime.of(2026, 12, 26, 23, 50)),
            endedAtEpochMs = localMs(LocalDateTime.of(2026, 12, 27, 0, 5)),
            durationMs = 900_000,
        )
        val now = noon(LocalDate.of(2026, 12, 26))

        val onStartDay = StatsCalculator.compute(
            StatsPeriod.DAILY, LocalDate.of(2026, 12, 26), listOf(crossing), utc, now
        )
        assertEquals(900_000L, onStartDay.buckets[23].totalMs)
        assertEquals(900_000L, onStartDay.totalMs)

        // On the next day the session belongs to the previous day, so it is not counted.
        val onNextDay = StatsCalculator.compute(
            StatsPeriod.DAILY, LocalDate.of(2026, 12, 27), listOf(crossing), utc, now
        )
        assertEquals(0L, onNextDay.totalMs)
        assertEquals(0, onNextDay.sessionCount)
    }

    // ---------------------------------------------------------------- Weekly

    @Test
    fun weekly_normalizesToMonday_andUsesIsoDayOrder() {
        val wednesday = LocalDate.of(2026, 12, 23)
        val monday = LocalDate.of(2026, 12, 21)
        assertEquals(monday, StatsCalculator.normalizeAnchor(StatsPeriod.WEEKLY, wednesday))
        assertEquals(monday, StatsCalculator.normalizeAnchor(StatsPeriod.WEEKLY, monday))
        assertEquals(monday, StatsCalculator.normalizeAnchor(StatsPeriod.WEEKLY, LocalDate.of(2026, 12, 27)))

        val sessions = listOf(
            session(1, LocalDateTime.of(2026, 12, 20, 23, 59), 600_000),   // Sunday of previous week
            session(2, LocalDateTime.of(2026, 12, 21, 0, 0), 3_600_000),    // Monday 00:00
            session(3, LocalDateTime.of(2026, 12, 23, 10, 0), 1_800_000),   // Wednesday
            session(4, LocalDateTime.of(2026, 12, 27, 23, 59), 2_700_000),  // Sunday 23:59
            session(5, LocalDateTime.of(2026, 12, 28, 0, 0), 600_000),      // next Monday 00:00
        )
        val now = noon(wednesday)
        val snapshot = StatsCalculator.compute(StatsPeriod.WEEKLY, wednesday, sessions, utc, now)

        assertEquals(listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"), snapshot.buckets.map { it.label })
        assertEquals(
            listOf(3_600_000L, 0L, 1_800_000L, 0L, 0L, 0L, 2_700_000L),
            snapshot.buckets.map { it.totalMs },
        )
        assertEquals(listOf(1, 0, 1, 0, 0, 0, 1), snapshot.buckets.map { it.sessionCount })
        assertEquals(8_100_000L, snapshot.totalMs)
        assertEquals(3, snapshot.sessionCount)
        assertEquals(2_700_000L, snapshot.averageSessionMs)
        assertEquals(3_600_000L, snapshot.longestSessionMs)
        assertEquals(0, snapshot.bestBucketIndex)
        assertEquals(listOf(4L, 3L, 2L), snapshot.sessions.map { it.id })
        assertEquals("Dec 21 – 27, 2026", snapshot.rangeTitle)
        assertEquals("Weekly total", snapshot.rangeSubtitle)
        assertEquals("Wed, Dec 23", snapshot.buckets[2].title)
        assertEquals(localMs(LocalDateTime.of(2026, 12, 21, 0, 0)), snapshot.rangeStartEpochMs)
        assertEquals(localMs(LocalDateTime.of(2026, 12, 28, 0, 0)), snapshot.rangeEndEpochMs)
        assertFalse(snapshot.canGoNext)
        assertTrue(snapshot.isCurrentPeriod)
    }

    @Test
    fun weekly_navigationAcrossWeeksAndYearBoundary() {
        val now = noon(LocalDate.of(2026, 12, 23))

        val prevAnchor = StatsCalculator.normalizeAnchor(
            StatsPeriod.WEEKLY,
            StatsCalculator.step(StatsPeriod.WEEKLY, LocalDate.of(2026, 12, 21), -1),
        )
        assertEquals(LocalDate.of(2026, 12, 14), prevAnchor)
        val sundaySession = session(1, LocalDateTime.of(2026, 12, 20, 23, 0), 600_000)
        val prev = StatsCalculator.compute(StatsPeriod.WEEKLY, prevAnchor, listOf(sundaySession), utc, now)
        assertEquals("Dec 14 – 20, 2026", prev.rangeTitle)
        assertEquals(600_000L, prev.buckets[6].totalMs)
        assertTrue(prev.canGoNext)
        assertFalse(prev.isCurrentPeriod)

        // Future week: navigator must not allow going "next" again.
        val future = StatsCalculator.compute(
            StatsPeriod.WEEKLY, LocalDate.of(2026, 12, 28), emptyList(), utc, now
        )
        assertEquals(LocalDate.of(2026, 12, 28), future.buckets.first().startEpochMs.let {
            Instant.ofEpochMilli(it).atZone(utc).toLocalDate()
        })
        assertEquals("Dec 28, 2026 – Jan 3, 2027", future.rangeTitle)
        assertFalse(future.canGoNext)
        assertFalse(future.isCurrentPeriod)

        // A week crossing the year boundary.
        val yearEnd = StatsCalculator.compute(
            StatsPeriod.WEEKLY, LocalDate.of(2025, 12, 31), emptyList(), utc, noon(LocalDate.of(2025, 12, 31))
        )
        assertEquals("Dec 29, 2025 – Jan 4, 2026", yearEnd.rangeTitle)
        assertEquals(instantMs("2025-12-29T00:00:00Z"), yearEnd.rangeStartEpochMs)
        assertEquals(instantMs("2026-01-05T00:00:00Z"), yearEnd.rangeEndEpochMs)

        // A week spanning two months within one year.
        val crossMonth = StatsCalculator.compute(
            StatsPeriod.WEEKLY, LocalDate.of(2026, 11, 30), emptyList(), utc, noon(LocalDate.of(2026, 12, 3))
        )
        assertEquals("Nov 30 – Dec 6, 2026", crossMonth.rangeTitle)
    }

    // --------------------------------------------------------------- Monthly

    @Test
    fun monthly_hasOneBucketPerDay_andHandlesLeapYears() {
        val now = noon(LocalDate.of(2026, 2, 15))
        val sessions = listOf(
            session(1, LocalDateTime.of(2026, 1, 31, 23, 59), 600_000),  // previous month
            session(2, LocalDateTime.of(2026, 2, 1, 0, 0), 60_000),      // day 1
            session(3, LocalDateTime.of(2026, 2, 28, 23, 59), 120_000),  // day 28
            session(4, LocalDateTime.of(2026, 3, 1, 0, 0), 900_000),     // next month
        )
        val snapshot = StatsCalculator.compute(
            StatsPeriod.MONTHLY, LocalDate.of(2026, 2, 20), sessions, utc, now
        )

        assertEquals(28, snapshot.buckets.size) // 2026 is not a leap year
        assertEquals("1", snapshot.buckets.first().label)
        assertEquals("28", snapshot.buckets.last().label)
        assertEquals(60_000L, snapshot.buckets[0].totalMs)
        assertEquals(120_000L, snapshot.buckets[27].totalMs)
        assertEquals(180_000L, snapshot.totalMs)
        assertEquals(2, snapshot.sessionCount)
        assertEquals(90_000L, snapshot.averageSessionMs)
        assertEquals(120_000L, snapshot.longestSessionMs)
        assertEquals(27, snapshot.bestBucketIndex)
        assertEquals("February 2026", snapshot.rangeTitle)
        assertEquals("Monthly total", snapshot.rangeSubtitle)
        assertEquals(instantMs("2026-02-01T00:00:00Z"), snapshot.rangeStartEpochMs)
        assertEquals(instantMs("2026-03-01T00:00:00Z"), snapshot.rangeEndEpochMs)
        assertFalse(snapshot.canGoNext)
        assertTrue(snapshot.isCurrentPeriod)

        val leap = StatsCalculator.compute(
            StatsPeriod.MONTHLY, LocalDate.of(2024, 2, 10), emptyList(), utc, noon(LocalDate.of(2024, 2, 15))
        )
        assertEquals(29, leap.buckets.size)
        assertEquals("February 2024", leap.rangeTitle)
        assertEquals(instantMs("2024-03-01T00:00:00Z"), leap.rangeEndEpochMs)
    }

    @Test
    fun monthly_navigationAcrossYearBoundary() {
        val now = noon(LocalDate.of(2026, 2, 15))

        val jan = StatsCalculator.compute(
            StatsPeriod.MONTHLY, LocalDate.of(2026, 1, 15), emptyList(), utc, now
        )
        assertEquals(31, jan.buckets.size)
        assertEquals("January 2026", jan.rangeTitle)
        assertTrue(jan.canGoNext)
        assertFalse(jan.isCurrentPeriod)

        val future = StatsCalculator.compute(
            StatsPeriod.MONTHLY, LocalDate.of(2026, 3, 1), emptyList(), utc, now
        )
        assertEquals("March 2026", future.rangeTitle)
        assertFalse(future.canGoNext)
        assertFalse(future.isCurrentPeriod)

        val prevAnchor = StatsCalculator.normalizeAnchor(
            StatsPeriod.MONTHLY,
            StatsCalculator.step(StatsPeriod.MONTHLY, LocalDate.of(2026, 1, 1), -1),
        )
        assertEquals(LocalDate.of(2025, 12, 1), prevAnchor)
        val dec = StatsCalculator.compute(StatsPeriod.MONTHLY, prevAnchor, emptyList(), utc, now)
        assertEquals(31, dec.buckets.size)
        assertEquals("December 2025", dec.rangeTitle)
        assertEquals(instantMs("2025-12-01T00:00:00Z"), dec.rangeStartEpochMs)
        assertEquals(instantMs("2026-01-01T00:00:00Z"), dec.rangeEndEpochMs)
        assertTrue(dec.canGoNext)
    }

    // ---------------------------------------------------------------- Yearly

    @Test
    fun yearly_hasTwelveMonthBuckets() {
        val now = noon(LocalDate.of(2026, 6, 15))
        val sessions = listOf(
            session(1, LocalDateTime.of(2025, 12, 31, 23, 59), 600_000), // previous year
            session(2, LocalDateTime.of(2026, 1, 1, 0, 0), 1_800_000),   // January
            session(3, LocalDateTime.of(2026, 12, 31, 23, 59), 2_700_000), // December
            session(4, LocalDateTime.of(2027, 1, 1, 0, 0), 600_000),     // next year
        )
        val snapshot = StatsCalculator.compute(
            StatsPeriod.YEARLY, LocalDate.of(2026, 8, 8), sessions, utc, now
        )

        assertEquals(12, snapshot.buckets.size)
        assertEquals(
            listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"),
            snapshot.buckets.map { it.label },
        )
        assertEquals("January 2026", snapshot.buckets[0].title)
        assertEquals("December 2026", snapshot.buckets[11].title)
        assertEquals(1_800_000L, snapshot.buckets[0].totalMs)
        assertEquals(2_700_000L, snapshot.buckets[11].totalMs)
        assertEquals(4_500_000L, snapshot.totalMs)
        assertEquals(2, snapshot.sessionCount)
        assertEquals(2_250_000L, snapshot.averageSessionMs)
        assertEquals(2_700_000L, snapshot.longestSessionMs)
        assertEquals(11, snapshot.bestBucketIndex)
        assertEquals("2026", snapshot.rangeTitle)
        assertEquals("Yearly total", snapshot.rangeSubtitle)
        assertEquals(instantMs("2026-01-01T00:00:00Z"), snapshot.rangeStartEpochMs)
        assertEquals(instantMs("2027-01-01T00:00:00Z"), snapshot.rangeEndEpochMs)
        assertFalse(snapshot.canGoNext)
        assertTrue(snapshot.isCurrentPeriod)

        val prev = StatsCalculator.compute(
            StatsPeriod.YEARLY, LocalDate.of(2025, 5, 5), sessions, utc, now
        )
        assertEquals("2025", prev.rangeTitle)
        assertEquals(600_000L, prev.buckets[11].totalMs)
        assertTrue(prev.canGoNext)
        assertFalse(prev.isCurrentPeriod)

        val future = StatsCalculator.compute(
            StatsPeriod.YEARLY, LocalDate.of(2027, 1, 1), emptyList(), utc, now
        )
        assertEquals("2027", future.rangeTitle)
        assertFalse(future.canGoNext)
        assertFalse(future.isCurrentPeriod)
    }

    // -------------------------------------------------------------- All-time

    @Test
    fun allTime_hasMonthlyBucketsIncludingEmptyGapMonths() {
        val sessions = listOf(
            session(1, LocalDateTime.of(2025, 12, 10, 9, 0), 60_000),
            session(2, LocalDateTime.of(2026, 2, 14, 10, 0), 120_000),
            session(3, LocalDateTime.of(2026, 2, 20, 11, 0), 240_000),
            session(4, LocalDateTime.of(2026, 4, 1, 0, 0), 30_000),
        )
        val snapshot = StatsCalculator.compute(
            StatsPeriod.ALL_TIME, LocalDate.of(2020, 1, 1), sessions, utc, noon(LocalDate.of(2026, 12, 26))
        )

        assertEquals(5, snapshot.buckets.size) // Dec, Jan (gap), Feb, Mar (gap), Apr
        assertEquals(listOf("Dec", "Jan", "Feb", "Mar", "Apr"), snapshot.buckets.map { it.label })
        assertEquals(
            listOf("December 2025", "January 2026", "February 2026", "March 2026", "April 2026"),
            snapshot.buckets.map { it.title },
        )
        assertEquals(listOf(60_000L, 0L, 360_000L, 0L, 30_000L), snapshot.buckets.map { it.totalMs })
        assertEquals(listOf(1, 0, 2, 0, 1), snapshot.buckets.map { it.sessionCount })
        assertEquals(450_000L, snapshot.totalMs)
        assertEquals(4, snapshot.sessionCount)
        assertEquals(112_500L, snapshot.averageSessionMs)
        assertEquals(240_000L, snapshot.longestSessionMs)
        assertEquals(2, snapshot.bestBucketIndex)
        assertEquals(listOf(4L, 3L, 2L, 1L), snapshot.sessions.map { it.id })
        assertEquals("All time", snapshot.rangeTitle)
        assertEquals("Since Dec 2025", snapshot.rangeSubtitle)
        assertEquals(instantMs("2025-12-01T00:00:00Z"), snapshot.rangeStartEpochMs)
        assertEquals(instantMs("2026-05-01T00:00:00Z"), snapshot.rangeEndEpochMs)
        assertFalse(snapshot.canGoNext)
        assertTrue(snapshot.isCurrentPeriod)
    }

    @Test
    fun allTime_emptyAndSingleMonth() {
        val now = noon(LocalDate.of(2026, 12, 26))
        val empty = StatsCalculator.compute(StatsPeriod.ALL_TIME, LocalDate.of(2026, 12, 26), emptyList(), utc, now)
        assertTrue(empty.buckets.isEmpty())
        assertNull(empty.bestBucketIndex)
        assertEquals(0L, empty.totalMs)
        assertEquals(0, empty.sessionCount)
        assertEquals(0L, empty.averageSessionMs)
        assertEquals(0L, empty.longestSessionMs)
        assertTrue(empty.sessions.isEmpty())
        assertEquals("All time", empty.rangeTitle)
        assertEquals("No sessions yet", empty.rangeSubtitle)
        assertFalse(empty.canGoNext)
        assertTrue(empty.isCurrentPeriod)
        assertFalse(empty.hasSessions)

        val single = StatsCalculator.compute(
            StatsPeriod.ALL_TIME,
            LocalDate.of(2026, 12, 26),
            listOf(session(1, LocalDateTime.of(2026, 6, 15, 8, 0), 90_000)),
            utc,
            now,
        )
        assertEquals(1, single.buckets.size)
        assertEquals("Jun", single.buckets[0].label)
        assertEquals("June 2026", single.buckets[0].title)
        assertEquals(instantMs("2026-06-01T00:00:00Z"), single.rangeStartEpochMs)
        assertEquals(instantMs("2026-07-01T00:00:00Z"), single.rangeEndEpochMs)
        assertEquals("Since Jun 2026", single.rangeSubtitle)
        assertEquals(0, single.bestBucketIndex)
    }

    @Test
    fun allTime_bucketsByLocalMonthOfRequestedZone() {
        val now = noon(LocalDate.of(2026, 12, 26))
        val sessions = listOf(
            sessionAt(1, "2025-12-31T19:00:00Z", 60_000), // 2026-01-01 00:30 IST
            sessionAt(2, "2026-03-31T20:00:00Z", 60_000), // 2026-04-01 01:30 IST
        )

        val ist = StatsCalculator.compute(StatsPeriod.ALL_TIME, LocalDate.of(2026, 12, 26), sessions, kolkata, now)
        assertEquals(listOf("Jan", "Feb", "Mar", "Apr"), ist.buckets.map { it.label })
        assertEquals(
            listOf("January 2026", "February 2026", "March 2026", "April 2026"),
            ist.buckets.map { it.title },
        )
        assertEquals(listOf(60_000L, 0L, 0L, 60_000L), ist.buckets.map { it.totalMs })
        assertEquals("Since Jan 2026", ist.rangeSubtitle)

        val asUtc = StatsCalculator.compute(StatsPeriod.ALL_TIME, LocalDate.of(2026, 12, 26), sessions, utc, now)
        assertEquals(listOf("Dec", "Jan", "Feb", "Mar"), asUtc.buckets.map { it.label })
        assertEquals(
            listOf("December 2025", "January 2026", "February 2026", "March 2026"),
            asUtc.buckets.map { it.title },
        )
        assertEquals(listOf(60_000L, 0L, 0L, 60_000L), asUtc.buckets.map { it.totalMs })
        assertEquals("Since Dec 2025", asUtc.rangeSubtitle)
    }

    // --------------------------------------------------------------- DST days

    @Test
    fun dst_springForwardDay_is23Hours_andSkipsMissingHour() {
        val day = LocalDate.of(2026, 3, 8) // US spring-forward date
        val bounds = StatsCalculator.rangeBounds(StatsPeriod.DAILY, day, newYork)!!
        assertEquals(instantMs("2026-03-08T05:00:00Z"), bounds.first) // 00:00 EST
        assertEquals(instantMs("2026-03-09T04:00:00Z"), bounds.second) // 00:00 EDT next day
        assertEquals(23L * 3_600_000L, bounds.second - bounds.first)

        val sessions = listOf(
            session(1, LocalDateTime.of(2026, 3, 8, 1, 30), 600_000, newYork), // 06:30Z, bucket 1
            session(2, LocalDateTime.of(2026, 3, 8, 3, 30), 1_200_000, newYork), // 07:30Z, bucket 3
        )
        val snapshot = StatsCalculator.compute(
            StatsPeriod.DAILY, day, sessions, newYork, day.atTime(12, 0).atZone(newYork)
        )

        assertEquals(24, snapshot.buckets.size)
        assertEquals(600_000L, snapshot.buckets[1].totalMs)
        assertEquals(0L, snapshot.buckets[2].totalMs)
        assertEquals(0, snapshot.buckets[2].sessionCount)
        // 02:00 does not exist locally; the bucket collapses onto the 03:00 instant.
        assertEquals(instantMs("2026-03-08T07:00:00Z"), snapshot.buckets[2].startEpochMs)
        assertEquals(instantMs("2026-03-08T07:00:00Z"), snapshot.buckets[2].endEpochMs)
        assertEquals(1_200_000L, snapshot.buckets[3].totalMs)
        assertEquals(1_800_000L, snapshot.totalMs)
        assertEquals(2, snapshot.sessionCount)
        assertEquals(3, snapshot.bestBucketIndex)
        assertEquals("Today", snapshot.rangeTitle)
    }

    @Test
    fun dst_fallBackDay_is25Hours_andRepeatedHourSharesOneBucket() {
        val day = LocalDate.of(2026, 11, 1) // US fall-back date
        val bounds = StatsCalculator.rangeBounds(StatsPeriod.DAILY, day, newYork)!!
        assertEquals(instantMs("2026-11-01T04:00:00Z"), bounds.first) // 00:00 EDT
        assertEquals(instantMs("2026-11-02T05:00:00Z"), bounds.second) // 00:00 EST next day
        assertEquals(25L * 3_600_000L, bounds.second - bounds.first)

        val sessions = listOf(
            sessionAt(1, "2026-11-01T05:30:00Z", 900_000),  // 01:30 EDT
            sessionAt(2, "2026-11-01T06:30:00Z", 1_500_000), // 01:30 EST (second 1 o'clock)
        )
        val snapshot = StatsCalculator.compute(
            StatsPeriod.DAILY, day, sessions, newYork, day.atTime(12, 0).atZone(newYork)
        )

        assertEquals(2_400_000L, snapshot.buckets[1].totalMs)
        assertEquals(2, snapshot.buckets[1].sessionCount)
        assertEquals(instantMs("2026-11-01T05:00:00Z"), snapshot.buckets[1].startEpochMs)
        assertEquals(instantMs("2026-11-01T07:00:00Z"), snapshot.buckets[1].endEpochMs) // 02:00 EST
        assertEquals(instantMs("2026-11-01T07:00:00Z"), snapshot.buckets[2].startEpochMs)
        assertEquals(0L, snapshot.buckets[2].totalMs)
        assertEquals(1, snapshot.bestBucketIndex)
    }

    // ---------------------------------------------------- Zone parameter tests

    @Test
    fun zoneParameter_controlsRangeBoundsAndHourBuckets() {
        val sessionA = sessionAt(1, "2026-12-26T18:00:00Z", 120_000) // 23:30 IST Dec 26
        val sessionB = sessionAt(2, "2026-12-26T18:45:00Z", 180_000) // 00:15 IST Dec 27
        val sessions = listOf(sessionA, sessionB)
        val nowIst = Instant.parse("2026-12-26T12:00:00Z").atZone(kolkata)

        val boundsIst = StatsCalculator.rangeBounds(StatsPeriod.DAILY, LocalDate.of(2026, 12, 26), kolkata)!!
        assertEquals(instantMs("2026-12-25T18:30:00Z"), boundsIst.first)
        assertEquals(instantMs("2026-12-26T18:30:00Z"), boundsIst.second)

        val dec26Ist = StatsCalculator.compute(
            StatsPeriod.DAILY, LocalDate.of(2026, 12, 26), sessions, kolkata, nowIst
        )
        assertEquals(120_000L, dec26Ist.totalMs)
        assertEquals(1, dec26Ist.sessionCount)
        assertEquals(120_000L, dec26Ist.buckets[23].totalMs)
        assertEquals(0L, dec26Ist.buckets[0].totalMs)
        assertEquals(listOf(1L), dec26Ist.sessions.map { it.id })

        val dec27Ist = StatsCalculator.compute(
            StatsPeriod.DAILY, LocalDate.of(2026, 12, 27), sessions, kolkata, nowIst
        )
        assertEquals(180_000L, dec27Ist.totalMs)
        assertEquals(180_000L, dec27Ist.buckets[0].totalMs)
        assertEquals(listOf(2L), dec27Ist.sessions.map { it.id })

        val nowUtc = noon(LocalDate.of(2026, 12, 26))
        val dec26Utc = StatsCalculator.compute(
            StatsPeriod.DAILY, LocalDate.of(2026, 12, 26), sessions, utc, nowUtc
        )
        assertEquals(300_000L, dec26Utc.totalMs)
        assertEquals(2, dec26Utc.buckets[18].sessionCount)
        assertEquals(300_000L, dec26Utc.buckets[18].totalMs)

        val dec27Utc = StatsCalculator.compute(
            StatsPeriod.DAILY, LocalDate.of(2026, 12, 27), sessions, utc, nowUtc
        )
        assertEquals(0L, dec27Utc.totalMs)
        assertEquals(0, dec27Utc.sessionCount)
    }

    // ---------------------------------------------------------- Best / anchors

    @Test
    fun bestBucket_tiesPickFirst_andZeroBucketsNeverWin() {
        val day = LocalDate.of(2026, 12, 26)
        val sessions = listOf(
            session(1, LocalDateTime.of(2026, 12, 26, 1, 10), 600_000),
            session(2, LocalDateTime.of(2026, 12, 26, 2, 10), 600_000),
            session(3, LocalDateTime.of(2026, 12, 26, 4, 10), 600_000),
        )
        val snapshot = StatsCalculator.compute(StatsPeriod.DAILY, day, sessions, utc, noon(day))
        assertEquals(1, snapshot.bestBucketIndex)
        assertEquals(1_800_000L, snapshot.totalMs)
        assertEquals(600_000L, snapshot.averageSessionMs)
        assertEquals(600_000L, snapshot.longestSessionMs)

        val empty = StatsCalculator.compute(StatsPeriod.DAILY, day, emptyList(), utc, noon(day))
        assertNull(empty.bestBucketIndex)
    }

    @Test
    fun normalizeAnchor_andStep_followPeriodSemantics() {
        assertEquals(
            LocalDate.of(2026, 12, 23),
            StatsCalculator.normalizeAnchor(StatsPeriod.DAILY, LocalDate.of(2026, 12, 23)),
        )
        assertEquals(
            LocalDate.of(2026, 12, 23),
            StatsCalculator.normalizeAnchor(StatsPeriod.ALL_TIME, LocalDate.of(2026, 12, 23)),
        )
        assertEquals(
            LocalDate.of(2026, 12, 21),
            StatsCalculator.normalizeAnchor(StatsPeriod.WEEKLY, LocalDate.of(2026, 12, 27)),
        )
        assertEquals(
            LocalDate.of(2026, 12, 1),
            StatsCalculator.normalizeAnchor(StatsPeriod.MONTHLY, LocalDate.of(2026, 12, 31)),
        )
        assertEquals(
            LocalDate.of(2026, 1, 1),
            StatsCalculator.normalizeAnchor(StatsPeriod.YEARLY, LocalDate.of(2026, 12, 31)),
        )

        assertEquals(
            LocalDate.of(2027, 1, 1),
            StatsCalculator.step(StatsPeriod.DAILY, LocalDate.of(2026, 12, 31), +1),
        )
        assertEquals(
            LocalDate.of(2026, 12, 28),
            StatsCalculator.step(StatsPeriod.WEEKLY, LocalDate.of(2026, 12, 21), +1),
        )
        assertEquals(
            LocalDate.of(2027, 1, 1),
            StatsCalculator.step(StatsPeriod.MONTHLY, LocalDate.of(2026, 12, 1), +1),
        )
        assertEquals(
            LocalDate.of(2025, 1, 1),
            StatsCalculator.step(StatsPeriod.YEARLY, LocalDate.of(2026, 1, 1), -1),
        )
        assertEquals(
            LocalDate.of(2026, 12, 23),
            StatsCalculator.step(StatsPeriod.ALL_TIME, LocalDate.of(2026, 12, 23), +1),
        )

        assertNull(StatsCalculator.rangeBounds(StatsPeriod.ALL_TIME, LocalDate.of(2026, 12, 23), utc))

        // rangeBounds normalizes its anchor (Wednesday → Monday).
        val bounds = StatsCalculator.rangeBounds(StatsPeriod.WEEKLY, LocalDate.of(2026, 12, 23), utc)!!
        assertEquals(instantMs("2026-12-21T00:00:00Z"), bounds.first)
        assertEquals(instantMs("2026-12-28T00:00:00Z"), bounds.second)
    }
}
