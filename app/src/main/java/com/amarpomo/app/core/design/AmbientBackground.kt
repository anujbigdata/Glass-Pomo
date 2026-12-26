package com.amarpomo.app.core.design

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
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Animated aurora / mesh-gradient background. It is drawn inside the app's recorded
 * backdrop layer, so every liquid-glass surface blurs and refracts these blobs.
 *
 * The drift loop only runs while [animated] is true (the screen is RESUMED); when it
 * stops, the last frame stays put.
 */
@Composable
fun AmbientBackground(
    modifier: Modifier = Modifier,
    animated: Boolean = true,
) {
    val palette = LocalGlassPalette.current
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
        val strength = if (palette.isDark) 1f else 0.92f

        fun blob(color: Color, cx: Float, cy: Float, radius: Float, alpha: Float) {
            val center = Offset(cx, cy)
            val a = (alpha * strength).coerceIn(0f, 1f)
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

        // Indigo — top-left
        blob(
            color = palette.blobA,
            cx = w * (0.10f + 0.07f * sin(t)),
            cy = h * (0.15f + 0.055f * cos(t)),
            radius = w * 0.82f,
            alpha = 0.72f,
        )
        // Sky — upper right
        blob(
            color = palette.blobB,
            cx = w * (0.93f + 0.06f * cos(t + 1.1f)),
            cy = h * (0.31f + 0.07f * sin(t + 0.6f)),
            radius = w * 0.72f,
            alpha = 0.58f,
        )
        // Teal — lower left
        blob(
            color = palette.blobC,
            cx = w * (0.16f + 0.07f * sin(t + 2.1f)),
            cy = h * (0.78f + 0.05f * cos(t + 1.4f)),
            radius = w * 0.80f,
            alpha = 0.50f,
        )
        // Rose — lower right
        blob(
            color = palette.blobD,
            cx = w * (0.90f + 0.06f * cos(t + 0.4f)),
            cy = h * (0.87f + 0.05f * sin(t + 2.6f)),
            radius = w * 0.62f,
            alpha = 0.52f,
        )
        // A soft indigo/sky blend drifting through the middle
        blob(
            color = lerp(palette.blobB, palette.blobA, 0.5f),
            cx = w * (0.52f + 0.08f * sin(t + 2.2f)),
            cy = h * (0.50f + 0.06f * cos(t + 0.7f)),
            radius = w * 0.66f,
            alpha = 0.30f,
        )
    }
}
