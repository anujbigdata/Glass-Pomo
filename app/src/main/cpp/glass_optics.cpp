#include "glass_types.h"

#include <algorithm>
#include <cmath>

namespace amarpomo {
namespace {

constexpr float kPi = 3.14159265358979323846f;

float clampf(float value, float lo, float hi) {
    return std::max(lo, std::min(value, hi));
}

// Squircle-like corner falloff exponent for the lens profile, derived from the
// shape's aspect ratio: elongated surfaces refract slightly more steeply near
// their edges than square ones.
float falloffExponent(float aspect) {
    return 2.0f + 0.55f * (1.0f - clampf(aspect, 0.0f, 1.0f));
}

}  // namespace

void ComputeGlassOptics(const GlassShapeInput& shape,
                        const GlassStyleInput& style,
                        float resolutionScale,
                        float* out) {
    const float w = std::max(shape.widthPx, 1.0f);
    const float h = std::max(shape.heightPx, 1.0f);
    const float minDim = std::min(w, h);
    const float maxDim = std::max(w, h);
    const float density = std::max(shape.densityScaled, 0.01f);

    // --- Corner radius, clamped to the shape so radii never fold ------------
    const float maxCorner = minDim * clampf(style.maxCornerFraction, 0.0f, 0.5f);
    const float radius = clampf(shape.cornerRadiusPx, 0.0f, maxCorner);

    // --- Lens / refraction geometry -----------------------------------------
    // The lens lives inside the edge band. Cap its height at 45% of the short
    // side or refraction would fold the whole surface in on itself.
    const float lensMaxPx = std::max(style.lensMaxDp, 0.0f) * density;
    const float edgeLimit = minDim * 0.45f;
    const float refractionHeightPx = clampf(style.refractionHeight * lensMaxPx, 0.0f, edgeLimit);

    // Rim displacement is bounded by the requested amount and by the lens band
    // (at least a quarter of the short side when the band is tiny), keeping the
    // UV lookup inside the recorded content.
    const float amountLimit = std::max(refractionHeightPx, minDim * 0.25f);
    const float refractionAmountPx = clampf(style.refractionAmount * lensMaxPx, 0.0f, amountLimit);

    // --- Blur ----------------------------------------------------------------
    // Blur is specified in dp and converted into the recorded pixel grid. Cap
    // at 1/8 of the short side: wider radii smear a card into flat colour.
    const float blurRadiusPx = clampf(style.blurRadiusDp * density, 0.0f, minDim * 0.125f);

    // --- Material parameters -------------------------------------------------
    const float dispersion = clampf(style.dispersion, 0.0f, 1.0f);
    const float tintAlpha = clampf(style.surfaceOpacity, 0.0f, 1.0f);
    const float highlightAlpha = clampf(style.highlightAlpha, 0.0f, 1.0f);
    // Rim width never drops below half a recorded pixel so hairlines survive.
    const float rimWidthPx = std::max(style.rimWidthDp * density, 0.5f);
    const float saturation = 1.0f + 0.5f * clampf(style.vibrancy, 0.0f, 1.0f);
    const float aspect = minDim / maxDim;

    out[kIdxWidth] = w;
    out[kIdxHeight] = h;
    out[kIdxCornerTL] = radius;
    out[kIdxCornerTR] = radius;
    out[kIdxCornerBR] = radius;
    out[kIdxCornerBL] = radius;
    out[kIdxRefractionHeightPx] = refractionHeightPx;
    out[kIdxRefractionAmountPx] = refractionAmountPx;
    out[kIdxBlurRadiusPx] = blurRadiusPx;
    out[kIdxDispersion] = dispersion;
    out[kIdxTintAlpha] = tintAlpha;
    out[kIdxHighlightAlpha] = highlightAlpha;
    out[kIdxHighlightAngleRad] = 45.0f * (kPi / 180.0f);  // light from top-left
    out[kIdxRimWidthPx] = rimWidthPx;
    out[kIdxResolutionScale] = clampf(resolutionScale, 0.05f, 1.0f);
    out[kIdxCornerRadiusPx] = radius;
    out[kIdxAspectRatio] = aspect;
    out[kIdxFalloffExponent] = falloffExponent(aspect);
    out[kIdxSaturation] = saturation;
}

}  // namespace amarpomo
