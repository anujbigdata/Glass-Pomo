/*
 * Amar Pomo's own integration glue on top of the vendored Kyant0/backdrop engine
 * (Apache-2.0, see core/glass/backdrop/). The backdrop pipeline is unchanged; this file
 * decides which tier to use, asks the C++ optics solver for pixel parameters, and draws
 * the tint / rim / shadow. Written from scratch for this app (not copied from GPL code).
 */
package com.amarpomo.app.core.glass

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import com.amarpomo.app.core.design.LocalGlassPalette
import com.amarpomo.app.core.glass.backdrop.BackdropEffectScope
import com.amarpomo.app.core.glass.backdrop.drawBackdrop
import com.amarpomo.app.core.glass.backdrop.effects.blur
import com.amarpomo.app.core.glass.backdrop.effects.colorControls
import com.amarpomo.app.core.glass.backdrop.effects.lens
import com.amarpomo.app.core.glass.backdrop.highlight.HighlightElement
import com.amarpomo.app.core.glass.backdrop.internal.ShapeProvider
import com.amarpomo.app.core.glass.backdrop.isRenderEffectSupported
import com.amarpomo.app.core.glass.backdrop.isRuntimeShaderSupported
import com.amarpomo.app.core.glass.backdrop.shadow.ShadowElement
import com.amarpomo.app.core.glassnative.GlassNativeEngine
import com.amarpomo.app.core.glassnative.GlassOptics
import com.amarpomo.app.core.glassnative.GlassTier

/** Backdrop blur needs RenderEffect, i.e. Android 12 (API 31) — which is our minSdk. */
fun isGlassSupported(sdkInt: Int = Build.VERSION.SDK_INT): Boolean =
    sdkInt >= Build.VERSION_CODES.S && isRenderEffectSupported()

/**
 * Renders this composable as a liquid-glass surface sampling [LocalAppBackdrop].
 *
 * - Full tier (API 33+): colour vibrancy → blur → AGSL lens refraction with dispersion.
 * - Frost tier (API 31–32, or when the governor downgrades): doubled blur, no lens.
 * - Lightweight (glass off, or governor's lowest tier): translucent tint + rim + shadow only.
 *
 * Pixel parameters come from the C++ optics solver via [GlassNativeEngine.computeOptics]
 * (with a Kotlin fallback), using the backdrop's reduced recording resolution.
 */
@Composable
fun Modifier.liquidGlass(
    shape: CornerBasedShape,
    style: GlassStyle = GlassStyle.Default,
    tint: Color? = null,
): Modifier {
    val palette = LocalGlassPalette.current
    val enabled = LocalGlassEnabled.current
    val tier = LocalGlassTier.current
    val resolutionScale = LocalGlassScale.current
    val backdrop = LocalAppBackdrop.current
    val effectiveTint = tint ?: palette.glassTint

    if (!enabled || !isGlassSupported() || tier == GlassTier.LIGHTWEIGHT || resolutionScale <= 0f) {
        return lightweightGlass(shape = shape, style = style, tint = effectiveTint)
    }

    val lensAllowed = tier == GlassTier.FULL && isRuntimeShaderSupported()
    val frost = !lensAllowed
    val blurRadiusDp = if (frost) GlassDefaults.FROST_BLUR_RADIUS_DP else style.blurRadiusDp
    val surfaceTint = effectiveTint.copy(alpha = style.surfaceOpacity.coerceIn(0f, 1f))
    val styleValues = style.toNativeArray(blurRadiusDp)

    return drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            val optics = solveOptics(this, styleValues, resolutionScale)
            colorControls(saturation = optics.saturation)
            blur(optics.blurRadiusPx)
            if (lensAllowed) {
                lens(
                    refractionHeight = optics.refractionHeightPx,
                    refractionAmount = optics.refractionAmountPx,
                    depthEffect = true,
                    chromaticAberration = optics.dispersion > 0.01f,
                )
            }
        },
        highlight = { style.highlight },
        shadow = { style.shadow },
        onDrawSurface = {
            drawRect(color = surfaceTint, size = size)
        },
        backdropScale = resolutionScale,
    )
}

/**
 * No-sampling glass: translucent tint, gradient rim highlight, hairline border and a
 * soft drop shadow. Used when glass is off, on the governor's lowest tier, or below API 31.
 */
@Composable
fun Modifier.lightweightGlass(
    shape: CornerBasedShape,
    style: GlassStyle = GlassStyle.Default,
    tint: Color = LocalGlassPalette.current.glassTint,
): Modifier {
    val palette = LocalGlassPalette.current
    val shapeProvider = remember(shape) { ShapeProvider { shape } }
    val alpha = style.surfaceOpacity.coerceIn(0f, 1f)

    var result: Modifier = this
    val shadow = style.shadow
    if (shadow != null) {
        result = result.then(ShadowElement(shapeProvider = shapeProvider, shadow = { shadow }))
    }
    result = result
        .clip(shape)
        .background(color = tint.copy(alpha = alpha), shape = shape)
    val highlight = style.highlight
    if (highlight != null) {
        result = result.then(HighlightElement(shapeProvider = shapeProvider, highlight = { highlight }))
    }
    return result.border(GlassDefaults.EdgeWidth, palette.rimColor, shape)
}

private fun solveOptics(
    scope: BackdropEffectScope,
    styleValues: FloatArray,
    resolutionScale: Float,
): GlassOptics {
    val cornerRadiusPx = cornerRadiusPx(scope.shape, scope.size, scope)
    return GlassNativeEngine.computeOptics(
        widthPx = scope.size.width,
        heightPx = scope.size.height,
        cornerRadiusPx = cornerRadiusPx,
        density = scope.density,
        styleValues = styleValues,
        resolutionScale = resolutionScale,
    )
}

private fun cornerRadiusPx(shape: Shape, size: Size, density: Density): Float {
    val cornerShape = shape as? CornerBasedShape ?: return 0f
    val maxRadius = size.minDimension / 2f
    return cornerShape.topStart.toPx(size, density).coerceIn(0f, maxRadius)
}
