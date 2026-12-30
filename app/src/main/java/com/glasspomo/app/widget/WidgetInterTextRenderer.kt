package com.glasspomo.app.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.SystemClock
import androidx.core.provider.FontRequest
import androidx.core.provider.FontsContractCompat
import com.glasspomo.core.designsystem.R as DesignR
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executor
import kotlin.coroutines.resume
import kotlin.math.ceil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Renders home screen widget text into crisp bitmaps using **Inter** (SIL OFL 1.1) fetched
 * at runtime via Android Downloadable Fonts (`com.google.android.gms.fonts`), keeping launcher
 * widgets styled with Inter and tabular numerals (`tnum, case`) without bundling font files.
 */
internal object WidgetInterTextRenderer {

    private const val FONT_PROVIDER_AUTHORITY = "com.google.android.gms.fonts"
    private const val FONT_PROVIDER_PACKAGE = "com.google.android.gms"
    private const val TIMER_FONT_QUERY = "name=Inter&weight=500"
    private const val BUTTON_FONT_QUERY = "name=Inter&weight=600"
    private const val FETCH_TIMEOUT_MS = 1_500L
    private const val RETRY_COOLDOWN_MS = 60_000L

    private val ioExecutor: Executor by lazy { Dispatchers.IO.asExecutor() }
    private val directExecutor = Executor { command -> command.run() }
    private val fallbackMediumTypeface by lazy { Typeface.create("sans-serif-medium", Typeface.NORMAL) }
    private val fallbackSemiBoldTypeface by lazy { Typeface.create("sans-serif", Typeface.BOLD) }

    @Volatile
    private var cachedTimerTypeface: Typeface? = null

    @Volatile
    private var cachedButtonTypeface: Typeface? = null

    @Volatile
    private var lastPrefetchAttemptElapsedMs: Long = Long.MIN_VALUE

    private val buttonLabelCache = ConcurrentHashMap<String, Bitmap>()

    /**
     * Fetches Inter weight 500 and 600 typefaces on first run (bounded by [FETCH_TIMEOUT_MS])
     * so initial widget renders display Inter immediately when Google Play Services is available.
     */
    suspend fun ensureLoaded(context: Context) {
        val appContext = context.applicationContext
        if (cachedTimerTypeface == null) {
            withTimeoutOrNull(FETCH_TIMEOUT_MS) {
                fetchTypeface(appContext, TIMER_FONT_QUERY)
            }?.let { typeface ->
                cachedTimerTypeface = typeface
            }
        }
        if (cachedButtonTypeface == null) {
            withTimeoutOrNull(FETCH_TIMEOUT_MS) {
                fetchTypeface(appContext, BUTTON_FONT_QUERY)
            }?.let { typeface ->
                cachedButtonTypeface = typeface
                buttonLabelCache.clear()
            }
        }
    }

    /**
     * Triggers non-blocking font retrieval if not yet cached, throttled by [RETRY_COOLDOWN_MS]
     * so 1 Hz foreground ticks never spam provider queries while offline.
     */
    fun triggerPrefetchIfNeeded(context: Context) {
        if (cachedTimerTypeface != null && cachedButtonTypeface != null) return
        val now = SystemClock.elapsedRealtime()
        val elapsedSinceAttempt = now - lastPrefetchAttemptElapsedMs
        if (lastPrefetchAttemptElapsedMs != Long.MIN_VALUE && elapsedSinceAttempt < RETRY_COOLDOWN_MS) return
        synchronized(this) {
            val current = SystemClock.elapsedRealtime()
            val sinceAttempt = current - lastPrefetchAttemptElapsedMs
            if (lastPrefetchAttemptElapsedMs != Long.MIN_VALUE && sinceAttempt < RETRY_COOLDOWN_MS) return
            lastPrefetchAttemptElapsedMs = current
        }
        val appContext = context.applicationContext
        if (cachedTimerTypeface == null) {
            requestFontAsync(appContext, TIMER_FONT_QUERY) { typeface ->
                if (typeface != null) cachedTimerTypeface = typeface
            }
        }
        if (cachedButtonTypeface == null) {
            requestFontAsync(appContext, BUTTON_FONT_QUERY) { typeface ->
                if (typeface != null) {
                    cachedButtonTypeface = typeface
                    buttonLabelCache.clear()
                }
            }
        }
    }

    fun renderTimerBitmap(context: Context, text: String): Bitmap {
        triggerPrefetchIfNeeded(context)
        val typeface = cachedTimerTypeface ?: fallbackMediumTypeface
        val paint = createPaint(
            typeface = typeface,
            textSizePx = 112f,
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

    fun renderButtonLabelBitmap(context: Context, label: String): Bitmap {
        triggerPrefetchIfNeeded(context)
        return buttonLabelCache.getOrPut(label) {
            val typeface = cachedButtonTypeface ?: fallbackSemiBoldTypeface
            val paint = createPaint(
                typeface = typeface,
                textSizePx = 46f,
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
    }

    private suspend fun fetchTypeface(context: Context, query: String): Typeface? =
        suspendCancellableCoroutine { continuation ->
            requestFontAsync(context, query) { typeface ->
                if (continuation.isActive) {
                    continuation.resume(typeface)
                }
            }
        }

    private fun requestFontAsync(
        context: Context,
        query: String,
        onResult: (Typeface?) -> Unit,
    ) {
        try {
            val request = FontRequest(
                FONT_PROVIDER_AUTHORITY,
                FONT_PROVIDER_PACKAGE,
                query,
                DesignR.array.com_google_android_gms_fonts_certs,
            )
            FontsContractCompat.requestFont(
                context,
                request,
                Typeface.NORMAL,
                ioExecutor,
                directExecutor,
                object : FontsContractCompat.FontRequestCallback() {
                    override fun onTypefaceRetrieved(typeface: Typeface) {
                        onResult(typeface)
                    }

                    override fun onTypefaceRequestFailed(reason: Int) {
                        onResult(null)
                    }
                },
            )
        } catch (_: Throwable) {
            onResult(null)
        }
    }

    private fun createPaint(
        typeface: Typeface,
        textSizePx: Float,
        letterSpacingEm: Float,
        featureSettings: String,
    ): Paint {
        return Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            this.typeface = typeface
            this.textSize = textSizePx
            this.color = Color.WHITE
            this.letterSpacing = letterSpacingEm
            this.fontFeatureSettings = featureSettings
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
