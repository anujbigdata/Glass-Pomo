package com.glasspomo.core.domain

/** Clock abstraction so domain/presentation stay testable without Android dependencies. */
interface TimeSource {
    /** Monotonic uptime milliseconds including deep sleep (for elapsed durations). */
    fun elapsedRealtime(): Long

    /** Wall-clock UTC epoch milliseconds (for session start/end timestamps). */
    fun currentTimeMillis(): Long
}
