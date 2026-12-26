package com.amarpomo.app.core.glassnative

import kotlin.math.max
import kotlin.math.min

/** Quality tiers; values match `amarpomo::GlassTier` in `glass_governor.h`. */
object GlassTier {
    const val LIGHTWEIGHT = 0
    const val FROST = 1
    const val FULL = 2
}

/**
 * Packed output of the C++ optics solver (`glass_optics.cpp`). Indices match
 * `amarpomo::OpticsIndex` in `glass_types.h` — keep both in sync.
 */
data class GlassOptics(
    val widthPx: Float,
    val heightPx: Float,
    val cornerTlPx: Float,
    val cornerTrPx: Float,
    val cornerBrPx: Float,
    val cornerBlPx: Float,
    val refractionHeightPx: Float,
    val refractionAmountPx: Float,
    val blurRadiusPx: Float,
    val dispersion: Float,
    val tintAlpha: Float,
    val highlightAlpha: Float,
    val highlightAngleRad: Float,
    val rimWidthPx: Float,
    val resolutionScale: Float,
    val cornerRadiusPx: Float,
    val aspectRatio: Float,
    val falloffExponent: Float,
    val saturation: Float,
) {
    companion object {
        const val FLOAT_COUNT = 19

        fun fromArray(values: FloatArray): GlassOptics {
            require(values.size >= FLOAT_COUNT) { "Optics payload too small: ${values.size}" }
            return GlassOptics(
                widthPx = values[0],
                heightPx = values[1],
                cornerTlPx = values[2],
                cornerTrPx = values[3],
                cornerBrPx = values[4],
                cornerBlPx = values[5],
                refractionHeightPx = values[6],
                refractionAmountPx = values[7],
                blurRadiusPx = values[8],
                dispersion = values[9],
                tintAlpha = values[10],
                highlightAlpha = values[11],
                highlightAngleRad = values[12],
                rimWidthPx = values[13],
                resolutionScale = values[14],
                cornerRadiusPx = values[15],
                aspectRatio = values[16],
                falloffExponent = values[17],
                saturation = values[18],
            )
        }
    }
}

/**
 * Pure-Kotlin mirror of `amarpomo::ComputeGlassOptics` (`glass_optics.cpp`). Used when
 * the native library is unavailable or returns an unexpected payload.
 */
internal object GlassOpticsFallback {

    fun compute(
        widthPx: Float,
        heightPx: Float,
        cornerRadiusPx: Float,
        densityScaled: Float,
        styleValues: FloatArray,
        resolutionScale: Float,
    ): GlassOptics {
        require(styleValues.size >= 10) { "Style payload too small: ${styleValues.size}" }
        val blurRadiusDp = styleValues[0]
        val refractionHeight = styleValues[1]
        val refractionAmount = styleValues[2]
        val lensMaxDp = styleValues[3]
        val surfaceOpacity = styleValues[4]
        val dispersion = styleValues[5]
        val vibrancy = styleValues[6]
        val highlightAlpha = styleValues[7]
        val rimWidthDp = styleValues[8]
        val maxCornerFraction = styleValues[9]

        val w = max(widthPx, 1f)
        val h = max(heightPx, 1f)
        val minDim = min(w, h)
        val maxDim = max(w, h)
        val density = max(densityScaled, 0.01f)

        val maxCorner = minDim * maxCornerFraction.coerceIn(0f, 0.5f)
        val radius = cornerRadiusPx.coerceIn(0f, maxCorner)

        val lensMaxPx = max(lensMaxDp, 0f) * density
        val edgeLimit = minDim * 0.45f
        val refractionHeightPx = (refractionHeight * lensMaxPx).coerceIn(0f, edgeLimit)
        val amountLimit = max(refractionHeightPx, minDim * 0.25f)
        val refractionAmountPx = (refractionAmount * lensMaxPx).coerceIn(0f, amountLimit)

        val blurRadiusPx = (blurRadiusDp * density).coerceIn(0f, minDim * 0.125f)

        val safeDispersion = dispersion.coerceIn(0f, 1f)
        val safeTint = surfaceOpacity.coerceIn(0f, 1f)
        val safeHighlight = highlightAlpha.coerceIn(0f, 1f)
        val rimWidthPx = max(rimWidthDp * density, 0.5f)
        val saturation = 1f + 0.5f * vibrancy.coerceIn(0f, 1f)
        val aspect = minDim / maxDim
        val falloffExponent = 2f + 0.55f * (1f - aspect.coerceIn(0f, 1f))

        return GlassOptics(
            widthPx = w,
            heightPx = h,
            cornerTlPx = radius,
            cornerTrPx = radius,
            cornerBrPx = radius,
            cornerBlPx = radius,
            refractionHeightPx = refractionHeightPx,
            refractionAmountPx = refractionAmountPx,
            blurRadiusPx = blurRadiusPx,
            dispersion = safeDispersion,
            tintAlpha = safeTint,
            highlightAlpha = safeHighlight,
            highlightAngleRad = 45f * (Math.PI.toFloat() / 180f),
            rimWidthPx = rimWidthPx,
            resolutionScale = resolutionScale.coerceIn(0.05f, 1f),
            cornerRadiusPx = radius,
            aspectRatio = aspect,
            falloffExponent = falloffExponent,
            saturation = saturation,
        )
    }
}
