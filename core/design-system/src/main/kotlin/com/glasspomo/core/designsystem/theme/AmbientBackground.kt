package com.glasspomo.core.designsystem.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Animated ambient background recorded into the backdrop layers:
 * - Aurora: luminous 4-blob mesh gradient that drifts gently while [animated].
 * - Obsidian: deep OLED black canvas with a centered vertical midnight-blue to violet glow.
 */
@Composable
fun AmbientBackground(
    modifier: Modifier = Modifier,
    animated: Boolean = true,
) {
    val palette = LocalGlassPalette.current
    val themeStyle = LocalThemeStyle.current
    var phase by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(animated) {
        if (!animated) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, 0.05f)
            last = now
            phase = (phase + dt / 42f) % 1f
        }
    }

    Canvas(modifier.fillMaxSize()) {
        drawRect(color = palette.background)
        val w = size.width
        val h = size.height
        val t = phase * 2f * PI.toFloat()

        fun blob(color: Color, cx: Float, cy: Float, radius: Float, alpha: Float) {
            val center = Offset(cx, cy)
            val a = alpha.coerceIn(0f, 1f)
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0f to color.copy(alpha = a),
                        0.42f to color.copy(alpha = a * 0.55f),
                        0.75f to color.copy(alpha = a * 0.18f),
                        1f to Color.Transparent,
                    ),
                    center = center,
                    radius = radius,
                ),
                radius = radius,
                center = center,
            )
        }

        val isObsidian = themeStyle == GlassPomoThemeStyle.OBSIDIAN
        if (palette.isDark) {
            blob(
                color = palette.blobA,
                cx = w * (0.50f + 0.015f * sin(t)),
                cy = h * (0.33f + 0.015f * cos(t)),
                radius = w * 0.85f,
                alpha = if (isObsidian) 0.65f else 0.78f,
            )
            blob(
                color = palette.blobB,
                cx = w * (0.51f + 0.015f * cos(t + 1.0f)),
                cy = h * (0.48f + 0.015f * sin(t + 0.8f)),
                radius = w * 0.72f,
                alpha = if (isObsidian) 0.55f else 0.72f,
            )
            blob(
                color = palette.blobC,
                cx = w * (0.50f + 0.02f * sin(t + 2.0f)),
                cy = h * (0.64f + 0.015f * cos(t + 1.5f)),
                radius = w * 0.68f,
                alpha = if (isObsidian) 0.58f else 0.42f,
            )
        } else {
            blob(
                color = palette.blobA,
                cx = w * (0.42f + 0.025f * sin(t)),
                cy = h * (0.30f + 0.02f * cos(t)),
                radius = w * 0.78f,
                alpha = if (isObsidian) 0.42f else 0.55f,
            )
            blob(
                color = palette.blobB,
                cx = w * (0.62f + 0.025f * cos(t + 0.8f)),
                cy = h * (0.55f + 0.02f * sin(t + 0.4f)),
                radius = w * 0.76f,
                alpha = if (isObsidian) 0.36f else 0.42f,
            )
            blob(
                color = palette.blobC,
                cx = w * (0.40f + 0.025f * sin(t + 1.8f)),
                cy = h * (0.78f + 0.02f * cos(t + 1.2f)),
                radius = w * 0.64f,
                alpha = if (isObsidian) 0.26f else 0.34f,
            )
        }
    }
}
