package com.amarpomo.app.core.glassnative

/**
 * Raw JNI surface of `libamarpomo_glass.so` (see `app/src/main/cpp/jni_bridge.cpp`).
 *
 * Everything here is wrapped by [GlassNativeEngine]: if the library fails to load or a
 * call throws (UnsatisfiedLinkError, etc.) the engine transparently falls back to the
 * pure-Kotlin implementation of the same math, so glass never crashes the app.
 */
internal object GlassNativeBridge {

    private val loadResult: Result<Unit> = runCatching {
        System.loadLibrary("amarpomo_glass")
    }

    val isAvailable: Boolean
        get() = loadResult.isSuccess

    val loadError: Throwable?
        get() = loadResult.exceptionOrNull()

    @JvmStatic
    external fun nativeComputeOptics(
        widthPx: Float,
        heightPx: Float,
        cornerRadiusPx: Float,
        densityScaled: Float,
        styleValues: FloatArray,
        resolutionScale: Float,
    ): FloatArray?

    @JvmStatic
    external fun nativeSpringCreate(stiffness: Float, dampingRatio: Float, initialValue: Float): Long

    @JvmStatic
    external fun nativeSpringStep(handle: Long, target: Float, dtSeconds: Float): Float

    @JvmStatic
    external fun nativeSpringValue(handle: Long): Float

    @JvmStatic
    external fun nativeSpringIsSettled(handle: Long, target: Float): Boolean

    @JvmStatic
    external fun nativeSpringDestroy(handle: Long)

    @JvmStatic
    external fun nativeGovernorCreate(startingTier: Int): Long

    @JvmStatic
    external fun nativeGovernorReport(handle: Long, frameMs: Float, glassEnabled: Boolean): Int

    @JvmStatic
    external fun nativeGovernorScale(handle: Long): Float

    @JvmStatic
    external fun nativeGovernorDestroy(handle: Long)
}
