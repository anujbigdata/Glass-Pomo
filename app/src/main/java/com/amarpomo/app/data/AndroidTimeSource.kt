package com.amarpomo.app.data

import android.os.SystemClock
import com.amarpomo.app.domain.TimeSource

object AndroidTimeSource : TimeSource {
    override fun elapsedRealtime(): Long = SystemClock.elapsedRealtime()
    override fun currentTimeMillis(): Long = System.currentTimeMillis()
}
