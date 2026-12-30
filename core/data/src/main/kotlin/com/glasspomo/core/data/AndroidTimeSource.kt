package com.glasspomo.core.data

import android.os.SystemClock
import com.glasspomo.core.domain.TimeSource

object AndroidTimeSource : TimeSource {
    override fun elapsedRealtime(): Long = SystemClock.elapsedRealtime()
    override fun currentTimeMillis(): Long = System.currentTimeMillis()
}
