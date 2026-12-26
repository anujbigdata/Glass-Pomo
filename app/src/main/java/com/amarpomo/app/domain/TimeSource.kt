package com.amarpomo.app.domain

/** Wall + monotonic clock abstraction so stopwatch logic is testable on the JVM. */
interface TimeSource {
    /** `SystemClock.elapsedRealtime()` — monotonic, includes deep sleep. */
    fun elapsedRealtime(): Long

    /** `System.currentTimeMillis()` — wall clock, only for session timestamps. */
    fun currentTimeMillis(): Long
}
