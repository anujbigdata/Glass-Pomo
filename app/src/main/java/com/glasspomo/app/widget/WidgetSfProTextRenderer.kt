package com.glasspomo.app.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.glasspomo.core.designsystem.R as DesignR
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.ceil

/**
 * Renders home screen widget text into crisp bitmaps using the bundled Apple SF Pro variable
 * font (`R.font.sf_pro`) so launcher hosts (which ignore custom XML font families in
 * RemoteViews) display genuine SF Pro Display/Text glyphs with tabular numerals (`tnum, case`).
 */
internal object WidgetSfProTextRenderer {

    @Volatile
    private var cachedBaseTypeface: Typeface? = null
    private val buttonLabelCache = ConcurrentHashMap<String, Bitmap>()

    fun renderTimerBitmap(context: Context, text: String): Bitmap {
        val paint = createPaint(
            context = context,
            textSizePx = 112f,
            variationSettings = "'wght' 500, 'opsz' 28",
            letterSpacingEm = -0.025f,
            featureSettings = "tnum, case",
        )
        return drawCrispTextBitmap(
            text = text,
            paint = paint,
            shadowRadius = 14f,
            shadowDy = 2.5f,
            shadowAlpha = 132,
        )
    }

    fun renderButtonLabelBitmap(context: Context, label: String): Bitmap =
        buttonLabelCache.getOrPut(label) {
            val paint = createPaint(
                context = context,
                textSizePx = 46f,
                variationSettings = "'wght' 600, 'opsz' 17",
                letterSpacingEm = -0.01f,
                featureSettings = "kern",
            )
            drawCrispTextBitmap(
                text = label,
                paint = paint,
                shadowRadius = 9f,
                shadowDy = 1.5f,
                shadowAlpha = 128,
            )
        }

    private fun createPaint(
        context: Context,
        textSizePx: Float,
        variationSettings: String,
        letterSpacingEm: Float,
        featureSettings: String,
    ): Paint {
        val typeface = cachedBaseTypeface ?: synchronized(this) {
            cachedBaseTypeface ?: ResourcesCompat.getFont(
                context.applicationContext,
                DesignR.font.sf_pro,
            )?.also { cachedBaseTypeface = it } ?: Typeface.DEFAULT
        }
        return Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            this.typeface = typeface
            this.textSize = textSizePx
            this.color = Color.WHITE
            this.letterSpacing = letterSpacingEm
            this.fontFeatureSettings = featureSettings
            this.fontVariationSettings = variationSettings
        }
    }

    private fun drawCrispTextBitmap(
        text: String,
        paint: Paint,
        shadowRadius: Float,
        shadowDy: Float,
        shadowAlpha: Int,
    ): Bitmap {
        val pad = ceil(shadowRadius + shadowDy + 2f).toInt()
        val metrics = paint.fontMetrics
        val textWidth = ceil(paint.measureText(text)).toInt().coerceAtLeast(1)
        val textHeight = ceil(metrics.descent - metrics.ascent).toInt().coerceAtLeast(1)

        val width = textWidth + pad * 2
        val height = textHeight + pad * 2
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val baseline = pad - metrics.ascent

        paint.setShadowLayer(shadowRadius, 0f, shadowDy, Color.argb(shadowAlpha, 0, 0, 0))
        canvas.drawText(text, pad.toFloat(), baseline, paint)

        paint.clearShadowLayer()
        canvas.drawText(text, pad.toFloat(), baseline, paint)
        return bitmap
    }
}
