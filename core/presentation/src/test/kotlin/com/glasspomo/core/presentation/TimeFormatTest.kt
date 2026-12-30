package com.glasspomo.core.presentation

import assertk.assertThat
import assertk.assertions.isEqualTo
import org.junit.jupiter.api.Test
import java.time.LocalDateTime
import java.time.ZoneId

class TimeFormatTest {

    @Test
    fun `formatStopwatch produces 6-digit HH-MM-SS without centiseconds`() {
        assertThat(formatStopwatch(0L)).isEqualTo("00:00:00")
        assertThat(formatStopwatch(999L)).isEqualTo("00:00:00")
        assertThat(formatStopwatch(1_000L)).isEqualTo("00:00:01")
        assertThat(formatStopwatch(12_340L)).isEqualTo("00:00:12")
        assertThat(formatStopwatch(3_723_459L)).isEqualTo("01:02:03")
        assertThat(formatStopwatch(3_600_000L)).isEqualTo("01:00:00")
        assertThat(formatStopwatch(360_000_000L)).isEqualTo("100:00:00")
        assertThat(formatStopwatch(-50L)).isEqualTo("00:00:00")
    }

    @Test
    fun `human duration handles seconds minutes hours`() {
        assertThat(formatDuration(0L)).isEqualTo("0s")
        assertThat(formatDuration(1L)).isEqualTo("1s")
        assertThat(formatDuration(59_900L)).isEqualTo("59s")
        assertThat(formatDuration(60_000L)).isEqualTo("1m")
        assertThat(formatDuration(65_000L)).isEqualTo("1m 05s")
        assertThat(formatDuration(3_600_000L)).isEqualTo("1h")
        assertThat(formatDuration(4_320_000L)).isEqualTo("1h 12m")
        assertThat(formatDuration(-10L)).isEqualTo("0s")
    }

    @Test
    fun `compact duration formats chart axis values`() {
        assertThat(formatDurationCompact(0L)).isEqualTo("0")
        assertThat(formatDurationCompact(999L)).isEqualTo("0")
        assertThat(formatDurationCompact(1_000L)).isEqualTo("1s")
        assertThat(formatDurationCompact(60_000L)).isEqualTo("1m")
        assertThat(formatDurationCompact(4_320_000L)).isEqualTo("1h 12m")
        assertThat(formatDurationCompact(90_000_000L)).isEqualTo("1d 1h")
    }

    @Test
    fun `session time range crossing midnight appends plus one`() {
        val utc = ZoneId.of("UTC")
        val sameDayStart = LocalDateTime.of(2026, 12, 26, 22, 42).atZone(utc).toInstant().toEpochMilli()
        val sameDayEnd = LocalDateTime.of(2026, 12, 26, 22, 55).atZone(utc).toInstant().toEpochMilli()
        assertThat(formatSessionTimeRange(sameDayStart, sameDayEnd, utc)).isEqualTo("10:42 PM – 10:55 PM")

        val lateStart = LocalDateTime.of(2026, 12, 26, 23, 50).atZone(utc).toInstant().toEpochMilli()
        val nextDayEnd = LocalDateTime.of(2026, 12, 27, 0, 5).atZone(utc).toInstant().toEpochMilli()
        assertThat(formatSessionTimeRange(lateStart, nextDayEnd, utc)).isEqualTo("11:50 PM – 12:05 AM (+1)")
    }

    @Test
    fun `calendar formatters respect requested timezone`() {
        val utc = ZoneId.of("UTC")
        val kolkata = ZoneId.of("Asia/Kolkata")
        val instant = LocalDateTime.of(2026, 12, 26, 20, 15).atZone(utc).toInstant().toEpochMilli()
        assertThat(formatShortDate(instant, includeYear = false, zone = utc)).isEqualTo("Dec 26")
        assertThat(formatShortDate(instant, includeYear = true, zone = utc)).isEqualTo("Dec 26, 2026")
        assertThat(formatShortDate(instant, includeYear = false, zone = kolkata)).isEqualTo("Dec 27")
        assertThat(formatDayDate(instant, utc)).isEqualTo("Sat, Dec 26, 2026")
        assertThat(formatClockTime(instant, kolkata)).isEqualTo("1:45 AM")
    }
}
