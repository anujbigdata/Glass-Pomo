package com.amarpomo.app.core.glassnative

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.sqrt

/** A damped spring handle (native C++ registry or the pure-Kotlin fallback). */
interface GlassSpringHandle {
    /** Advances the spring toward [target] by [dtSeconds] and returns the new value. */
    fun step(target: Float, dtSeconds: Float): Float

    fun isSettled(target: Float): Boolean

    fun destroy()
}

/** Frame-time governor handle (native C++ registry or the pure-Kotlin fallback). */
interface GlassGovernorHandle {
    fun report(frameMs: Float, glassEnabled: Boolean): Int

    fun qualityScale(): Float

    fun destroy()
}

/**
 * Public entry point to the C++17 native glass core. Every call degrades gracefully to
 * a Kotlin implementation of the same algorithm when the `.so` cannot be loaded.
 */
object GlassNativeEngine {

    val isNativeAvailable: Boolean
        get() = GlassNativeBridge.isAvailable

    fun computeOptics(
        widthPx: Float,
        heightPx: Float,
        cornerRadiusPx: Float,
        density: Float,
        styleValues: FloatArray,
        resolutionScale: Float,
    ): GlassOptics {
        val densityScaled = density * resolutionScale
        if (GlassNativeBridge.isAvailable) {
            val native = runCatching {
                GlassNativeBridge.nativeComputeOptics(
                    widthPx = widthPx,
                    heightPx = heightPx,
                    cornerRadiusPx = cornerRadiusPx,
                    densityScaled = densityScaled,
                    styleValues = styleValues,
                    resolutionScale = resolutionScale,
                )
            }.getOrNull()
            if (native != null && native.size >= GlassOptics.FLOAT_COUNT) {
                return GlassOptics.fromArray(native)
            }
        }
        return GlassOpticsFallback.compute(
            widthPx = widthPx,
            heightPx = heightPx,
            cornerRadiusPx = cornerRadiusPx,
            densityScaled = densityScaled,
            styleValues = styleValues,
            resolutionScale = resolutionScale,
        )
    }

    fun createSpring(stiffness: Float, dampingRatio: Float, initialValue: Float): GlassSpringHandle {
        if (GlassNativeBridge.isAvailable) {
            val handle = runCatching {
                GlassNativeBridge.nativeSpringCreate(stiffness, dampingRatio, initialValue)
            }.getOrDefault(0L)
            if (handle > 0L) return NativeSpringHandle(handle)
        }
        return FallbackSpringHandle(stiffness, dampingRatio, initialValue)
    }

    fun createGovernor(startingTier: Int): GlassGovernorHandle {
        val tier = startingTier.coerceIn(GlassTier.LIGHTWEIGHT, GlassTier.FULL)
        if (GlassNativeBridge.isAvailable) {
            val handle = runCatching {
                GlassNativeBridge.nativeGovernorCreate(tier)
            }.getOrDefault(0L)
            if (handle > 0L) return NativeGovernorHandle(handle)
        }
        return FallbackGovernorHandle(tier)
    }
}

private class NativeSpringHandle(private val handle: Long) : GlassSpringHandle {
    override fun step(target: Float, dtSeconds: Float): Float =
        GlassNativeBridge.nativeSpringStep(handle, target, dtSeconds)

    override fun isSettled(target: Float): Boolean =
        GlassNativeBridge.nativeSpringIsSettled(handle, target)

    override fun destroy() {
        try {
            GlassNativeBridge.nativeSpringDestroy(handle)
        } catch (_: LinkageError) {
            // Best-effort release: a native-link failure must never break teardown.
        }
    }
}

private class NativeGovernorHandle(private val handle: Long) : GlassGovernorHandle {
    override fun report(frameMs: Float, glassEnabled: Boolean): Int =
        GlassNativeBridge.nativeGovernorReport(handle, frameMs, glassEnabled)

    override fun qualityScale(): Float =
        GlassNativeBridge.nativeGovernorScale(handle)

    override fun destroy() {
        try {
            GlassNativeBridge.nativeGovernorDestroy(handle)
        } catch (_: LinkageError) {
            // Best-effort release: a native-link failure must never break teardown.
        }
    }
}

/** Mirrors `amarpomo::SpringStep` (`glass_spring.cpp`): sub-stepped semi-implicit Euler. */
private class FallbackSpringHandle(
    stiffness: Float,
    dampingRatio: Float,
    initialValue: Float,
) : GlassSpringHandle {

    private val k = max(stiffness, 1f)
    private val zeta = max(dampingRatio, 0f)
    private var value = initialValue
    private var velocity = 0f

    override fun step(target: Float, dtSeconds: Float): Float {
        val dt = dtSeconds.coerceIn(0f, MAX_FRAME_SECONDS)
        if (dt <= 0f) return value
        val c = 2f * zeta * sqrt(k)
        val steps = max(1, ceil(dt / MAX_SUBSTEP_SECONDS).toInt())
        val h = dt / steps
        repeat(steps) {
            val displacement = value - target
            val acceleration = -k * displacement - c * velocity
            velocity += acceleration * h
            value += velocity * h
        }
        if (isSettled(target)) {
            value = target
            velocity = 0f
        }
        return value
    }

    override fun isSettled(target: Float): Boolean =
        abs(velocity) < VELOCITY_EPSILON && abs(value - target) < POSITION_EPSILON

    override fun destroy() {
        velocity = 0f
    }

    private companion object {
        const val MAX_FRAME_SECONDS = 0.05f
        const val MAX_SUBSTEP_SECONDS = 1f / 240f
        const val POSITION_EPSILON = 0.0004f
        const val VELOCITY_EPSILON = 0.0004f
    }
}

/** Mirrors `amarpomo::GovernorReport` (`glass_governor.cpp`). */
private class FallbackGovernorHandle(startingTier: Int) : GlassGovernorHandle {

    private var emaFrameMs = 16.6f
    private var tier = startingTier.coerceIn(GlassTier.LIGHTWEIGHT, GlassTier.FULL)
    private var slowFrames = 0
    private var fastFrames = 0

    override fun report(frameMs: Float, glassEnabled: Boolean): Int {
        if (!(frameMs > 0f) || frameMs > 250f) return tier

        if (!glassEnabled) {
            emaFrameMs += EMA_ALPHA * (frameMs - emaFrameMs)
            return tier
        }

        emaFrameMs += EMA_ALPHA * (frameMs - emaFrameMs)

        if (emaFrameMs > SLOW_THRESHOLD_MS) {
            slowFrames += 1
            fastFrames = 0
        } else {
            slowFrames = 0
            if (emaFrameMs < FAST_THRESHOLD_MS) {
                fastFrames += 1
            } else {
                fastFrames = 0
            }
        }

        if (slowFrames >= SLOW_FRAMES_BEFORE_DOWNGRADE && tier > GlassTier.LIGHTWEIGHT) {
            tier -= 1
            slowFrames = 0
            fastFrames = 0
            return tier
        }

        val framesNeeded =
            if (tier == GlassTier.LIGHTWEIGHT) FAST_FRAMES_AFTER_DROP else FAST_FRAMES_BEFORE_UPGRADE
        if (fastFrames >= framesNeeded && tier < GlassTier.FULL) {
            tier += 1
            slowFrames = 0
            fastFrames = 0
        }
        return tier
    }

    override fun qualityScale(): Float = when (tier) {
        GlassTier.FULL -> RESOLUTION_FULL
        GlassTier.FROST -> RESOLUTION_FROST
        else -> 0f
    }

    override fun destroy() = Unit

    private companion object {
        const val EMA_ALPHA = 0.06f
        const val SLOW_THRESHOLD_MS = 18.5f
        const val FAST_THRESHOLD_MS = 12.5f
        const val SLOW_FRAMES_BEFORE_DOWNGRADE = 36
        const val FAST_FRAMES_BEFORE_UPGRADE = 420
        const val FAST_FRAMES_AFTER_DROP = 600
        const val RESOLUTION_FULL = 0.36f
        const val RESOLUTION_FROST = 0.26f
    }
}
