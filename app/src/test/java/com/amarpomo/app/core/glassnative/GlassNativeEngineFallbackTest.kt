package com.amarpomo.app.core.glassnative

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI

/**
 * Exercises the public [GlassNativeEngine] contract through its pure-Kotlin path (the
 * `.so` is not loadable on the JVM, so the engine transparently uses its fallback). The
 * fallback mirrors `glass_optics.cpp`, `glass_spring.cpp` and `glass_governor.cpp`.
 */
class GlassNativeEngineFallbackTest {

    // styleValues layout: blurDp, refractionHeight, refractionAmount, lensMaxDp, surfaceOpacity,
    // dispersion, vibrancy, highlightAlpha, rimWidthDp, maxCornerFraction
    private val cardStyle = floatArrayOf(8f, 0.5f, 0.5f, 48f, 0.46f, 1f, 1f, 1f, 0.5f, 0.5f)

    // ------------------------------------------------------------------ optics

    @Test
    fun optics_scalesPixelGeometryByDensityAndRecordingScale() {
        val optics = GlassNativeEngine.computeOptics(
            widthPx = 900f,
            heightPx = 400f,
            cornerRadiusPx = 60f,
            density = 3f,
            styleValues = cardStyle,
            resolutionScale = 0.36f,
        )

        assertEquals(900f, optics.widthPx, 0f)
        assertEquals(400f, optics.heightPx, 0f)
        assertEquals(60f, optics.cornerRadiusPx, 1e-3f)
        assertEquals(60f, optics.cornerTlPx, 1e-3f)
        assertEquals(60f, optics.cornerTrPx, 1e-3f)
        assertEquals(60f, optics.cornerBrPx, 1e-3f)
        assertEquals(60f, optics.cornerBlPx, 1e-3f)

        // densityScaled = 3 * 0.36 = 1.08; lensMaxPx = 48 * 1.08 = 51.84
        assertEquals(25.92f, optics.refractionHeightPx, 1e-3f)
        assertEquals(25.92f, optics.refractionAmountPx, 1e-3f)
        assertEquals(8.64f, optics.blurRadiusPx, 1e-3f)
        assertEquals(0.54f, optics.rimWidthPx, 1e-3f)

        assertEquals(1f, optics.dispersion, 0f)
        assertEquals(0.46f, optics.tintAlpha, 0f)
        assertEquals(1f, optics.highlightAlpha, 0f)
        assertEquals(45f * (PI.toFloat() / 180f), optics.highlightAngleRad, 1e-3f)
        assertEquals(0.36f, optics.resolutionScale, 1e-4f)
        assertEquals(400f / 900f, optics.aspectRatio, 1e-4f)
        assertEquals(2f + 0.55f * (1f - 400f / 900f), optics.falloffExponent, 1e-4f)
        assertEquals(1.5f, optics.saturation, 1e-4f)
    }

    @Test
    fun optics_clampsDegenerateAndExtremeInputsIntoTheDocumentedBounds() {
        val optics = GlassNativeEngine.computeOptics(
            widthPx = -10f,
            heightPx = 0f,
            cornerRadiusPx = 999f,
            density = -5f,
            styleValues = floatArrayOf(500f, 5f, 9f, 500f, 2f, 4f, 9f, -1f, -3f, 2f),
            resolutionScale = 0f,
        )

        // Size floors at 1px; negative density*scale floors at 0.01.
        assertEquals(1f, optics.widthPx, 0f)
        assertEquals(1f, optics.heightPx, 0f)
        // Corner radius is capped at 50% of the short side.
        assertEquals(0.5f, optics.cornerRadiusPx, 1e-5f)
        // Refraction height is capped at 45% of the short side; amount at max(height, 25%).
        assertEquals(0.45f, optics.refractionHeightPx, 1e-5f)
        assertEquals(0.45f, optics.refractionAmountPx, 1e-5f)
        // Blur is capped at 1/8 of the short side.
        assertEquals(0.125f, optics.blurRadiusPx, 1e-5f)
        assertEquals(1f, optics.dispersion, 0f)
        assertEquals(1f, optics.tintAlpha, 0f)
        assertEquals(0f, optics.highlightAlpha, 0f)
        // Rim width never drops below half a pixel.
        assertEquals(0.5f, optics.rimWidthPx, 0f)
        assertEquals(0.05f, optics.resolutionScale, 0f)
        assertEquals(1f, optics.aspectRatio, 0f)
        assertEquals(2f, optics.falloffExponent, 1e-5f)
        assertEquals(1.5f, optics.saturation, 1e-5f)
    }

    @Test
    fun optics_payloadRoundTripsThroughFloatArray() {
        val optics = GlassNativeEngine.computeOptics(
            widthPx = 320f,
            heightPx = 320f,
            cornerRadiusPx = 160f,
            density = 2.5f,
            styleValues = cardStyle,
            resolutionScale = 0.5f,
        )
        val array = floatArrayOf(
            optics.widthPx, optics.heightPx,
            optics.cornerTlPx, optics.cornerTrPx, optics.cornerBrPx, optics.cornerBlPx,
            optics.refractionHeightPx, optics.refractionAmountPx, optics.blurRadiusPx,
            optics.dispersion, optics.tintAlpha, optics.highlightAlpha, optics.highlightAngleRad,
            optics.rimWidthPx, optics.resolutionScale, optics.cornerRadiusPx,
            optics.aspectRatio, optics.falloffExponent, optics.saturation,
        )
        assertEquals(GlassOptics.FLOAT_COUNT, array.size)
        assertEquals(optics, GlassOptics.fromArray(array))
        // Circular disc: radius clamped to half the short side.
        assertEquals(160f, optics.cornerRadiusPx, 0f)
        assertEquals(1f, optics.aspectRatio, 0f)
    }

    // ------------------------------------------------------------------ springs

    @Test
    fun spring_convergesFromZeroToOneAndSettlesWithinAModerateNumberOfFrames() {
        val spring = GlassNativeEngine.createSpring(stiffness = 520f, dampingRatio = 0.72f, initialValue = 0f)
        try {
            var value = 0f
            var frames = 0
            while (frames < 600) {
                value = spring.step(target = 1f, dtSeconds = 1f / 60f)
                frames++
                assertTrue("non-finite spring value at frame $frames", value.isFinite())
                if (spring.isSettled(1f)) break
            }

            assertTrue("spring did not settle within 600 frames (value=$value)", frames < 600)
            assertTrue("spring should take more than a couple of frames to settle", frames > 5)
            assertEquals(1f, value, 1e-4f)
            assertFalse("spring settled at target must not report settled for another target", spring.isSettled(0f))

            // A settled spring snaps exactly to the target and stays there.
            assertEquals(1f, spring.step(target = 1f, dtSeconds = 1f / 60f), 1e-6f)

            // Retargeting moves it back toward zero.
            val afterRetarget = spring.step(target = 0f, dtSeconds = 1f / 60f)
            assertTrue("expected value to move down, was $afterRetarget", afterRetarget < 1f)
        } finally {
            spring.destroy()
        }
    }

    @Test
    fun spring_ignoresNonPositiveFrameTimes() {
        val spring = GlassNativeEngine.createSpring(stiffness = 300f, dampingRatio = 1f, initialValue = 0.25f)
        try {
            assertEquals(0.25f, spring.step(target = 1f, dtSeconds = 0f), 0f)
        } finally {
            spring.destroy()
        }

        val negative = GlassNativeEngine.createSpring(stiffness = 300f, dampingRatio = 1f, initialValue = 0.25f)
        try {
            assertEquals(0.25f, negative.step(target = 1f, dtSeconds = -1f), 0f)
        } finally {
            negative.destroy()
        }
    }

    @Test
    fun spring_veryLargeFrameTimeIsClampedAndStillStable() {
        val spring = GlassNativeEngine.createSpring(stiffness = 520f, dampingRatio = 0.72f, initialValue = 0f)
        try {
            val value = spring.step(target = 1f, dtSeconds = 5f)
            assertTrue(value.isFinite())
            assertTrue("a clamped frame may not overshoot wildly, was $value", value in -0.5f..1.5f)
        } finally {
            spring.destroy()
        }
    }

    // ------------------------------------------------------------------ governor

    @Test
    fun governor_staysAtFullWhenFrameTimesSitBetweenFastAndSlowThresholds() {
        val governor = GlassNativeEngine.createGovernor(GlassTier.FULL)
        try {
            assertEquals(0.36f, governor.qualityScale(), 0f)
            repeat(600) { assertEquals(GlassTier.FULL, governor.report(16.6f, glassEnabled = true)) }
            assertEquals(0.36f, governor.qualityScale(), 0f)
        } finally {
            governor.destroy()
        }
    }

    @Test
    fun governor_downgradesOneTierPerSustainedSlowPeriod_andReportsMatchingScales() {
        val governor = GlassNativeEngine.createGovernor(GlassTier.FULL)
        try {
            var tier = GlassTier.FULL
            var framesToFrost = 0
            while (tier == GlassTier.FULL && framesToFrost < 600) {
                tier = governor.report(33f, glassEnabled = true)
                framesToFrost++
            }
            assertEquals(GlassTier.FROST, tier)
            assertEquals(0.26f, governor.qualityScale(), 0f)
            // EMA has to rise above 18.5ms first, then 36 consecutive slow frames are needed.
            assertTrue("unexpected frames to Frost: $framesToFrost", framesToFrost in 36..48)

            var framesToLightweight = 0
            while (tier == GlassTier.FROST && framesToLightweight < 600) {
                tier = governor.report(33f, glassEnabled = true)
                framesToLightweight++
            }
            assertEquals(GlassTier.LIGHTWEIGHT, tier)
            assertEquals(0f, governor.qualityScale(), 0f)
            // The EMA is already over the slow threshold, so this drop is immediate (36 frames).
            assertEquals(36, framesToLightweight)

            // Already at the cheapest tier: more slow frames cannot go lower.
            repeat(120) { assertEquals(GlassTier.LIGHTWEIGHT, governor.report(40f, glassEnabled = true)) }
            assertEquals(0f, governor.qualityScale(), 0f)
        } finally {
            governor.destroy()
        }
    }

    @Test
    fun governor_fastFramesUpgradeFrostToFullAfterTheUpgradeWindow() {
        val governor = GlassNativeEngine.createGovernor(GlassTier.FROST)
        try {
            var tier = GlassTier.FROST
            var frames = 0
            while (tier == GlassTier.FROST && frames < 1_000) {
                tier = governor.report(8f, glassEnabled = true)
                frames++
            }
            assertEquals(GlassTier.FULL, tier)
            assertEquals(0.36f, governor.qualityScale(), 0f)
            // ~11 frames for the EMA to fall under 12.5ms + 420 fast frames to upgrade.
            assertTrue("unexpected frames to Full: $frames", frames in 420..460)
        } finally {
            governor.destroy()
        }
    }

    @Test
    fun governor_recoveryFromLightweightNeedsMoreFastFramesThanANormalUpgrade() {
        val governor = GlassNativeEngine.createGovernor(GlassTier.LIGHTWEIGHT)
        try {
            assertEquals(0f, governor.qualityScale(), 0f)
            var tier = GlassTier.LIGHTWEIGHT
            var frames = 0
            while (tier == GlassTier.LIGHTWEIGHT && frames < 1_000) {
                tier = governor.report(8f, glassEnabled = true)
                frames++
            }
            assertEquals(GlassTier.FROST, tier)
            assertEquals(0.26f, governor.qualityScale(), 0f)
            // 11 EMA frames + 600 fast frames after having dropped to the lowest tier.
            assertTrue("unexpected frames out of Lightweight: $frames", frames in 600..640)
        } finally {
            governor.destroy()
        }
    }

    @Test
    fun governor_ignoresBogusSamplesAndGlassDisabledReports() {
        val governor = GlassNativeEngine.createGovernor(GlassTier.FULL)
        try {
            // Out-of-range samples neither change the tier nor count as slow frames.
            repeat(200) {
                assertEquals(GlassTier.FULL, governor.report(0f, glassEnabled = true))
                assertEquals(GlassTier.FULL, governor.report(-16f, glassEnabled = true))
                assertEquals(GlassTier.FULL, governor.report(251f, glassEnabled = true))
                assertEquals(GlassTier.FULL, governor.report(Float.NaN, glassEnabled = true))
                assertEquals(GlassTier.FULL, governor.report(Float.POSITIVE_INFINITY, glassEnabled = true))
            }
            // With glass off, even sustained slow frames never change the tier.
            repeat(300) { assertEquals(GlassTier.FULL, governor.report(40f, glassEnabled = false)) }
            assertEquals(0.36f, governor.qualityScale(), 0f)

            // Turning glass on again with the warmed-up EMA: 36 slow frames downgrade once.
            var tier = GlassTier.FULL
            var frames = 0
            while (tier == GlassTier.FULL && frames < 100) {
                tier = governor.report(40f, glassEnabled = true)
                frames++
            }
            assertEquals(GlassTier.FROST, tier)
            assertEquals(36, frames)
        } finally {
            governor.destroy()
        }
    }
}
