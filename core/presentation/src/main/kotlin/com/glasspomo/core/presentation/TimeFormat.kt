package com.glasspomo.core.presentation

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToLong

private val ClockFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("h:mm a", Locale.US)

private val DayDateFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.US)

private val ShortDateFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MMM d", Locale.US)

private val ShortDateYearFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)

/** Timer display: `HH:MM:SS` (6 digits — hours, minutes, seconds; hours are not capped at 24). */
fun formatStopwatch(elapsedMs: Long): String {
    val clamped = elapsedMs.coerceAtLeast(0L)
    val totalSeconds = clamped / 1000L
    val seconds = (totalSeconds % 60L).toInt()
    val minutes = ((totalSeconds / 60L) % 60L).toInt()
    val hours = totalSeconds / 3600L
    return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
}

/**
 * Human-readable duration for cards and summaries:
 * `<1m` → `"42s"`, `<1h` → `"12m 05s"` / `"12m"`, otherwise `"1h 12m"` / `"2h"`.
 */
fun formatDuration(durationMs: Long): String {
    val ms = durationMs.coerceAtLeast(0L)
    if (ms < 60_000L) {
        val seconds = (ms / 1000.0).roundToLong()
            .coerceAtLeast(if (ms > 0L) 1L else 0L)
            .coerceAtMost(59L)
        return "${seconds}s"
    }
    if (ms < 3_600_000L) {
        val totalSeconds = (ms / 1000.0).roundToLong().coerceAtMost(3_599L)
        val minutes = totalSeconds / 60L
        val seconds = (totalSeconds % 60L).toInt()
        return if (seconds == 0) "${minutes}m" else "${minutes}m ${String.format(Locale.US, "%02d", seconds)}s"
    }
    val totalMinutes = (ms / 60_000.0).roundToLong()
    val hours = totalMinutes / 60L
    val minutes = (totalMinutes % 60L).toInt()
    return if (minutes == 0) "${hours}h" else "${hours}h ${String.format(Locale.US, "%02d", minutes)}m"
}

/** Very compact duration for chart axis labels: `"45s"`, `"12m"`, `"1h 20m"`, `"2d 3h"`. */
fun formatDurationCompact(durationMs: Long): String {
    val ms = durationMs.coerceAtLeast(0L)
    if (ms < 1000L) return "0"
    if (ms < 60_000L) return "${ms / 1000L}s"
    if (ms < 3_600_000L) return "${ms / 60_000L}m"
    val totalHours = ms / 3_600_000L
    if (totalHours < 24L) {
        val minutes = (ms % 3_600_000L) / 60_000L
        return if (minutes == 0L) "${totalHours}h" else "${totalHours}h ${minutes}m"
    }
    val days = totalHours / 24L
    val hours = totalHours % 24L
    return if (hours == 0L) "${days}d" else "${days}d ${hours}h"
}

fun formatClockTime(epochMs: Long, zone: ZoneId = ZoneId.systemDefault()): String =
    ClockFormatter.format(Instant.ofEpochMilli(epochMs).atZone(zone))

fun formatDayDate(epochMs: Long, zone: ZoneId = ZoneId.systemDefault()): String =
    DayDateFormatter.format(Instant.ofEpochMilli(epochMs).atZone(zone))

/** Right-hand date label on session rows: `"Dec 22"` or `"Dec 22, 2025"`. */
fun formatShortDate(
    epochMs: Long,
    includeYear: Boolean = false,
    zone: ZoneId = ZoneId.systemDefault(),
): String {
    val formatter = if (includeYear) ShortDateYearFormatter else ShortDateFormatter
    return formatter.format(Instant.ofEpochMilli(epochMs).atZone(zone))
}

/** `"10:42 PM – 10:55 PM"`, with ` (+N)` on the end time when the run crosses local midnights. */
fun formatSessionTimeRange(
    startedAtEpochMs: Long,
    endedAtEpochMs: Long,
    zone: ZoneId = ZoneId.systemDefault(),
): String {
    val start = Instant.ofEpochMilli(startedAtEpochMs).atZone(zone)
    val end = Instant.ofEpochMilli(endedAtEpochMs).atZone(zone)
    val base = "${ClockFormatter.format(start)} – ${ClockFormatter.format(end)}"
    val daySpan = ChronoUnit.DAYS.between(start.toLocalDate(), end.toLocalDate())
    return if (daySpan > 0L) "$base (+$daySpan)" else base
}
