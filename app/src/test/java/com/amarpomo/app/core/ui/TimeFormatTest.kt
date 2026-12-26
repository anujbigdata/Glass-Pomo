package com.amarpomo.app.core.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class TimeFormatTest {

    @Test
    fun stopwatch_formatsHoursMinutesSecondsCentiseconds() {
        assertEquals("00:00:00.00", formatStopwatch(0L))
        assertEquals("00:00:00.99", formatStopwatch(999L)) // centiseconds truncate
        assertEquals("00:00:12.34", formatStopwatch(12_340L))
        assertEquals("01:02:03.45", formatStopwatch(3_723_459L))
        assertEquals("01:00:00.00", formatStopwatch(3_600_000L))
        assertEquals("100:00:00.00", formatStopwatch(360_000_000L)) // hours are not capped at 24
        assertEquals("00:00:00.00", formatStopwatch(-50L))
    }

    @Test
    fun humanDuration_handlesSecondsMinutesHours() {
        assertEquals("0s", formatDuration(0L))
        assertEquals("1s", formatDuration(1L))
        assertEquals("1s", formatDuration(999L))
        assertEquals("59s", formatDuration(59_000L))
        assertEquals("59s", formatDuration(59_900L)) // never rounds up to "60s"
        assertEquals("1m", formatDuration(60_000L))
        assertEquals("1m 05s", formatDuration(65_000L))
        assertEquals("2m", formatDuration(120_000L))
        assertEquals("59m 59s", formatDuration(3_599_000L))
        assertEquals("1h", formatDuration(3_600_000L))
        assertEquals("1h 12m", formatDuration(4_320_000L))
        assertEquals("10h", formatDuration(36_000_000L))
        assertEquals("0s", formatDuration(-10L))
    }

    @Test
    fun compactDuration_isShortAndReadable() {
        assertEquals("0", formatDurationCompact(0L))
        assertEquals("0", formatDurationCompact(999L))
        assertEquals("1s", formatDurationCompact(1_000L))
        assertEquals("59s", formatDurationCompact(59_999L))
        assertEquals("1m", formatDurationCompact(60_000L))
        assertEquals("59m", formatDurationCompact(3_599_000L))
        assertEquals("1h", formatDurationCompact(3_600_000L))
        assertEquals("1h 12m", formatDurationCompact(4_320_000L))
        assertEquals("1d", formatDurationCompact(86_400_000L))
        assertEquals("1d 1h", formatDurationCompact(90_000_000L))
        assertEquals("2d", formatDurationCompact(172_800_000L))
    }

    @Test
    fun sessionTimeRange_crossingMidnightGetsPlusOne() {
        val utc = ZoneId.of("UTC")
        val sameDayStart = LocalDateTime.of(2026, 12, 26, 22, 42).atZone(utc).toInstant().toEpochMilli()
        val sameDayEnd = LocalDateTime.of(2026, 12, 26, 22, 55).atZone(utc).toInstant().toEpochMilli()
        assertEquals(
            "10:42 PM – 10:55 PM",
            formatSessionTimeRange(sameDayStart, sameDayEnd, utc),
        )

        val lateStart = LocalDateTime.of(2026, 12, 26, 23, 50).atZone(utc).toInstant().toEpochMilli()
        val nextDayEnd = LocalDateTime.of(2026, 12, 27, 0, 5).atZone(utc).toInstant().toEpochMilli()
        assertEquals(
            "11:50 PM – 12:05 AM (+1)",
            formatSessionTimeRange(lateStart, nextDayEnd, utc),
        )
    }

    @Test
    fun calendarFormatters_useRequestedZone() {
        val utc = ZoneId.of("UTC")
        val kolkata = ZoneId.of("Asia/Kolkata")
        // 2026-12-26 20:15 UTC == 2026-12-27 01:45 IST
        val instant = LocalDateTime.of(2026, 12, 26, 20, 15).atZone(utc).toInstant().toEpochMilli()
        assertEquals("Dec 26", formatShortDate(instant, includeYear = false, zone = utc))
        assertEquals("Dec 26, 2026", formatShortDate(instant, includeYear = true, zone = utc))
        assertEquals("Dec 27", formatShortDate(instant, includeYear = false, zone = kolkata))
        assertEquals("Sat, Dec 26, 2026", formatDayDate(instant, utc))
        assertEquals("Sun, Dec 27, 2026", formatDayDate(instant, kolkata))
        assertEquals("8:15 PM", formatClockTime(instant, utc))
        assertEquals("1:45 AM", formatClockTime(instant, kolkata))
    }
}
