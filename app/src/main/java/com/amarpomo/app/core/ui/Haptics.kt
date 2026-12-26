package com.amarpomo.app.core.ui

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

@Immutable
class AmarHaptics(private val view: View) {
    fun tick() {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    fun click() {
        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }

    fun confirm() {
        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
    }

    fun toggle() {
        view.performHapticFeedback(HapticFeedbackConstants.TOGGLE_ON)
    }
}

@Composable
fun rememberAmarHaptics(): AmarHaptics {
    val view = LocalView.current
    return remember(view) { AmarHaptics(view) }
}
