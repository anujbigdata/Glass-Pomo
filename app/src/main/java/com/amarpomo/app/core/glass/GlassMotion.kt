package com.amarpomo.app.core.glass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import com.amarpomo.app.core.glass.backdrop.isRuntimeShaderSupported
import com.amarpomo.app.core.glassnative.GlassNativeEngine
import com.amarpomo.app.core.glassnative.GlassTier

/**
 * A spring-animated float driven by the native C++ spring solver (or its Kotlin
 * fallback). Each target change starts a fresh native spring from the current value;
 * the handle is released when the spring settles or the effect is cancelled.
 */
@Composable
fun rememberGlassSpring(
    target: Float,
    stiffness: Float = 520f,
    dampingRatio: Float = 0.72f,
): State<Float> {
    val state = remember { mutableFloatStateOf(target) }
    LaunchedEffect(target, stiffness, dampingRatio) {
        if (state.floatValue == target) return@LaunchedEffect
        val handle = GlassNativeEngine.createSpring(stiffness, dampingRatio, state.floatValue)
        try {
            var last = withFrameNanos { it }
            while (true) {
                val now = withFrameNanos { it }
                val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, 0.05f)
                last = now
                state.floatValue = handle.step(target, dt)
                if (handle.isSettled(target)) {
                    state.floatValue = target
                    break
                }
            }
        } finally {
            handle.destroy()
        }
    }
    return state
}

/**
 * Holds the native frame-time governor for the composition. [tier] and [scale] are
 * Compose state so glass surfaces recompose when the governor changes quality.
 */
@Stable
class GlassGovernorState(startingTier: Int) {
    private val handle = GlassNativeEngine.createGovernor(startingTier)
    private var released = false

    var tier by mutableIntStateOf(startingTier)
        private set

    var scale by mutableFloatStateOf(handle.qualityScale())
        private set

    var framesReported by mutableIntStateOf(0)
        private set

    fun report(frameMs: Float) {
        if (released) return
        val nextTier = handle.report(frameMs, glassEnabled = true)
        val nextScale = handle.qualityScale()
        framesReported += 1
        if (nextTier != tier) tier = nextTier
        if (nextScale != scale) scale = nextScale
    }

    fun release() {
        if (released) return
        released = true
        handle.destroy()
    }
}

/**
 * Creates the app's glass governor and feeds it per-frame timings while the screen is
 * resumed. Liquid glass is always on; the governor only chooses the rendering tier
 * (Full → Frost → Lightweight). Stops its frame loop entirely when not resumed.
 */
@Composable
fun rememberGlassGovernor(resumed: Boolean): GlassGovernorState {
    val startingTier = if (isRuntimeShaderSupported()) GlassTier.FULL else GlassTier.FROST
    val state = remember { GlassGovernorState(startingTier) }
    DisposableEffect(state) {
        onDispose { state.release() }
    }
    LaunchedEffect(state, resumed) {
        if (!resumed) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val frameMs = (now - last) / 1_000_000f
            last = now
            state.report(frameMs)
        }
    }
    return state
}
