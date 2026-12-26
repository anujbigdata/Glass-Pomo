#include <jni.h>

#include <cstdint>
#include <memory>
#include <mutex>
#include <unordered_map>

#include "glass_governor.h"
#include "glass_spring.h"
#include "glass_types.h"

namespace {

// Handle registries are tiny and accessed from the UI thread only, but a
// mutex keeps them safe against accidental cross-thread calls.
std::mutex gRegistryMutex;
std::unordered_map<jlong, std::unique_ptr<amarpomo::SpringState>> gSprings;
std::unordered_map<jlong, std::unique_ptr<amarpomo::GovernorState>> gGovernors;
jlong gNextHandle = 1;

jlong nextHandleLocked() {
    return gNextHandle++;
}

}  // namespace

extern "C" {

JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM* /*vm*/, void* /*reserved*/) {
    return JNI_VERSION_1_6;
}

// ---------------------------------------------------------------------------
// Optics solver
// ---------------------------------------------------------------------------

JNIEXPORT jfloatArray JNICALL
Java_com_amarpomo_app_core_glassnative_GlassNativeBridge_nativeComputeOptics(
    JNIEnv* env,
    jobject /*thiz*/,
    jfloat widthPx,
    jfloat heightPx,
    jfloat cornerRadiusPx,
    jfloat densityScaled,
    jfloatArray styleValues,
    jfloat resolutionScale) {
    constexpr jsize kStyleValueCount = 10;
    if (styleValues == nullptr || env->GetArrayLength(styleValues) < kStyleValueCount) {
        return nullptr;
    }

    jfloat styleRaw[kStyleValueCount];
    env->GetFloatArrayRegion(styleValues, 0, kStyleValueCount, styleRaw);

    amarpomo::GlassShapeInput shape{};
    shape.widthPx = widthPx;
    shape.heightPx = heightPx;
    shape.cornerRadiusPx = cornerRadiusPx;
    shape.densityScaled = densityScaled;

    amarpomo::GlassStyleInput style{};
    style.blurRadiusDp = styleRaw[0];
    style.refractionHeight = styleRaw[1];
    style.refractionAmount = styleRaw[2];
    style.lensMaxDp = styleRaw[3];
    style.surfaceOpacity = styleRaw[4];
    style.dispersion = styleRaw[5];
    style.vibrancy = styleRaw[6];
    style.highlightAlpha = styleRaw[7];
    style.rimWidthDp = styleRaw[8];
    style.maxCornerFraction = styleRaw[9];

    float out[amarpomo::kOpticsFloatCount];
    amarpomo::ComputeGlassOptics(shape, style, resolutionScale, out);

    jfloatArray result = env->NewFloatArray(amarpomo::kOpticsFloatCount);
    if (result == nullptr) {
        return nullptr;
    }
    env->SetFloatArrayRegion(result, 0, amarpomo::kOpticsFloatCount, out);
    return result;
}

// ---------------------------------------------------------------------------
// Spring physics
// ---------------------------------------------------------------------------

JNIEXPORT jlong JNICALL
Java_com_amarpomo_app_core_glassnative_GlassNativeBridge_nativeSpringCreate(
    JNIEnv* /*env*/,
    jobject /*thiz*/,
    jfloat stiffness,
    jfloat dampingRatio,
    jfloat initialValue) {
    auto spring = std::make_unique<amarpomo::SpringState>();
    amarpomo::SpringInit(*spring, stiffness, dampingRatio, initialValue);

    std::lock_guard<std::mutex> lock(gRegistryMutex);
    const jlong handle = nextHandleLocked();
    gSprings.emplace(handle, std::move(spring));
    return handle;
}

JNIEXPORT jfloat JNICALL
Java_com_amarpomo_app_core_glassnative_GlassNativeBridge_nativeSpringStep(
    JNIEnv* /*env*/,
    jobject /*thiz*/,
    jlong handle,
    jfloat target,
    jfloat dtSeconds) {
    std::lock_guard<std::mutex> lock(gRegistryMutex);
    auto it = gSprings.find(handle);
    if (it == gSprings.end()) {
        return 0.0f;
    }
    amarpomo::SpringRetarget(*it->second, target);
    return amarpomo::SpringStep(*it->second, dtSeconds);
}

JNIEXPORT jfloat JNICALL
Java_com_amarpomo_app_core_glassnative_GlassNativeBridge_nativeSpringValue(
    JNIEnv* /*env*/,
    jobject /*thiz*/,
    jlong handle) {
    std::lock_guard<std::mutex> lock(gRegistryMutex);
    auto it = gSprings.find(handle);
    if (it == gSprings.end()) {
        return 0.0f;
    }
    return it->second->value;
}

JNIEXPORT jboolean JNICALL
Java_com_amarpomo_app_core_glassnative_GlassNativeBridge_nativeSpringIsSettled(
    JNIEnv* /*env*/,
    jobject /*thiz*/,
    jlong handle,
    jfloat target) {
    std::lock_guard<std::mutex> lock(gRegistryMutex);
    auto it = gSprings.find(handle);
    if (it == gSprings.end()) {
        return JNI_TRUE;
    }
    amarpomo::SpringState snapshot = *it->second;
    snapshot.target = target;
    return amarpomo::SpringIsSettled(snapshot) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_amarpomo_app_core_glassnative_GlassNativeBridge_nativeSpringDestroy(
    JNIEnv* /*env*/,
    jobject /*thiz*/,
    jlong handle) {
    std::lock_guard<std::mutex> lock(gRegistryMutex);
    gSprings.erase(handle);
}

// ---------------------------------------------------------------------------
// Performance governor
// ---------------------------------------------------------------------------

JNIEXPORT jlong JNICALL
Java_com_amarpomo_app_core_glassnative_GlassNativeBridge_nativeGovernorCreate(
    JNIEnv* /*env*/,
    jobject /*thiz*/,
    jint startingTier) {
    auto governor = std::make_unique<amarpomo::GovernorState>();
    amarpomo::GovernorInit(*governor, startingTier);

    std::lock_guard<std::mutex> lock(gRegistryMutex);
    const jlong handle = nextHandleLocked();
    gGovernors.emplace(handle, std::move(governor));
    return handle;
}

JNIEXPORT jint JNICALL
Java_com_amarpomo_app_core_glassnative_GlassNativeBridge_nativeGovernorReport(
    JNIEnv* /*env*/,
    jobject /*thiz*/,
    jlong handle,
    jfloat frameMs,
    jboolean glassEnabled) {
    std::lock_guard<std::mutex> lock(gRegistryMutex);
    auto it = gGovernors.find(handle);
    if (it == gGovernors.end()) {
        return amarpomo::kTierFull;
    }
    return amarpomo::GovernorReport(*it->second, frameMs, glassEnabled == JNI_TRUE);
}

JNIEXPORT jfloat JNICALL
Java_com_amarpomo_app_core_glassnative_GlassNativeBridge_nativeGovernorScale(
    JNIEnv* /*env*/,
    jobject /*thiz*/,
    jlong handle) {
    std::lock_guard<std::mutex> lock(gRegistryMutex);
    auto it = gGovernors.find(handle);
    if (it == gGovernors.end()) {
        return 0.0f;
    }
    return amarpomo::GovernorResolutionScale(it->second->tier);
}

JNIEXPORT void JNICALL
Java_com_amarpomo_app_core_glassnative_GlassNativeBridge_nativeGovernorDestroy(
    JNIEnv* /*env*/,
    jobject /*thiz*/,
    jlong handle) {
    std::lock_guard<std::mutex> lock(gRegistryMutex);
    gGovernors.erase(handle);
}

}  // extern "C"
