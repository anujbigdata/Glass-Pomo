package com.amarpomo.app.core.glass

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp
import com.amarpomo.app.core.glass.backdrop.Backdrop
import com.amarpomo.app.core.glass.backdrop.backdrops.emptyBackdrop
import com.amarpomo.app.core.glass.backdrop.highlight.Highlight
import com.amarpomo.app.core.glass.backdrop.shadow.Shadow
import com.amarpomo.app.core.glassnative.GlassTier

/** Effective quality tier from the C++ frame-time governor (`GlassTier.*`). */
val LocalGlassTier = staticCompositionLocalOf { GlassTier.FULL }

/** Recording resolution fraction reported by the C++ governor (e.g. 0.36 / 0.26). */
val LocalGlassScale = staticCompositionLocalOf { GlassDefaults.RESOLUTION_FULL }

/** The recorded ambient-background layer that liquid-glass surfaces sample. */
val LocalAppBackdrop = staticCompositionLocalOf<Backdrop> { emptyBackdrop() }

/** Stable corner shapes reused across glass surfaces. */
object GlassShapes {
    val Card: CornerBasedShape = RoundedCornerShape(28.dp)
    val CardSmall: CornerBasedShape = RoundedCornerShape(22.dp)
    val Pill: CornerBasedShape = RoundedCornerShape(percent = 50)
    val Circle: CornerBasedShape = CircleShape
    val NavBar: CornerBasedShape = RoundedCornerShape(32.dp)
    val SegmentTrack: CornerBasedShape = RoundedCornerShape(22.dp)
    val SegmentThumb: CornerBasedShape = RoundedCornerShape(17.dp)
    val Chip: CornerBasedShape = RoundedCornerShape(16.dp)
}

object GlassDefaults {
    /** Apple-matched defaults (same family of values as Kyant0/backdrop & BitChord). */
    const val RESOLUTION_FULL = 0.36f
    const val RESOLUTION_FROST = 0.26f
    const val BLUR_RADIUS_DP = 8f
    const val FROST_BLUR_RADIUS_DP = 16f
    const val REFRACTION_HEIGHT = 0.5f
    const val REFRACTION_AMOUNT = 0.5f
    const val LENS_MAX_DP = 48f
    const val SURFACE_OPACITY = 0.4f
    const val DISPERSION = 1f
    const val VIBRANCY = 1f
    const val RIM_WIDTH_DP = 0.5f
    val EdgeWidth = 0.5.dp
}

/**
 * Style inputs for a liquid-glass surface. All lengths are density-independent so the
 * C++ optics solver can turn them into pixels for the recorded backdrop's resolution.
 */
@Immutable
data class GlassStyle(
    val blurRadiusDp: Float = GlassDefaults.BLUR_RADIUS_DP,
    val refractionHeight: Float = GlassDefaults.REFRACTION_HEIGHT,
    val refractionAmount: Float = GlassDefaults.REFRACTION_AMOUNT,
    val lensMaxDp: Float = GlassDefaults.LENS_MAX_DP,
    val surfaceOpacity: Float = GlassDefaults.SURFACE_OPACITY,
    val dispersion: Float = GlassDefaults.DISPERSION,
    val vibrancy: Float = GlassDefaults.VIBRANCY,
    val highlightAlpha: Float = 1f,
    val rimWidthDp: Float = GlassDefaults.RIM_WIDTH_DP,
    val maxCornerFraction: Float = 0.5f,
    val highlight: Highlight? = Highlight.Default,
    val shadow: Shadow? = Shadow.Default,
) {
    /** Layout expected by `GlassStyleInput` (10 floats, see `jni_bridge.cpp`). */
    fun toNativeArray(blurRadiusDp: Float = this.blurRadiusDp): FloatArray = floatArrayOf(
        blurRadiusDp,
        refractionHeight,
        refractionAmount,
        lensMaxDp,
        surfaceOpacity,
        dispersion,
        vibrancy,
        highlightAlpha,
        rimWidthDp,
        maxCornerFraction,
    )

    companion object {
        val Default = GlassStyle()

        /** Cards / content surfaces — translucent tint with strong rim specular. */
        val Card = GlassStyle(surfaceOpacity = 0.28f, rimWidthDp = 0.8f)

        /** Floating bottom navigation bar — brighter, more transparent. */
        val Nav = GlassStyle(surfaceOpacity = 0.22f, rimWidthDp = 0.9f)

        /** Bright travelling selection pill inside a bar or segmented control. */
        val Pill = GlassStyle(surfaceOpacity = 0.28f, shadow = Shadow.Default.copy(radius = 12.dp))

        /** Primary call-to-action (Start / Pause). */
        val Primary = GlassStyle(surfaceOpacity = 0.55f)

        /** Small circular icon buttons. */
        val IconButton = GlassStyle(surfaceOpacity = 0.30f)

        /** Delete-style / destructive primary action. */
        val Destructive = GlassStyle(
            surfaceOpacity = 0.6f,
            shadow = Shadow.Default.copy(radius = 20.dp, offset = androidx.compose.ui.unit.DpOffset(0.dp, 8.dp)),
        )
    }
}
