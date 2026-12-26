#pragma once

namespace amarpomo {

// Style inputs are expressed in design units (dp / ratios), never pixels, so
// theme values can be passed unchanged. Conversion to the recorded backdrop's
// pixel grid happens here using the scaled density.
struct GlassStyleInput {
    float blurRadiusDp;
    float refractionHeight;   // 0..1 ratio of lensMaxDp
    float refractionAmount;   // 0..1 ratio of lensMaxDp
    float lensMaxDp;
    float surfaceOpacity;     // 0..1 tint alpha
    float dispersion;         // 0..1 chromatic dispersion strength
    float vibrancy;           // 0..1 saturation boost
    float highlightAlpha;     // 0..1 rim highlight strength
    float rimWidthDp;
    float maxCornerFraction;  // corner radius clamp as a fraction of min dimension
};

// Shape geometry already expressed in the recorded layer's pixel grid.
struct GlassShapeInput {
    float widthPx;
    float heightPx;
    float cornerRadiusPx;
    float densityScaled;      // display density * resolution scale
};

// Packed layout of the float array returned by ComputeGlassOptics.
// Keep in sync with core/glassnative/GlassOptics.kt.
enum OpticsIndex : int {
    kIdxWidth = 0,
    kIdxHeight = 1,
    kIdxCornerTL = 2,
    kIdxCornerTR = 3,
    kIdxCornerBR = 4,
    kIdxCornerBL = 5,
    kIdxRefractionHeightPx = 6,
    kIdxRefractionAmountPx = 7,
    kIdxBlurRadiusPx = 8,
    kIdxDispersion = 9,
    kIdxTintAlpha = 10,
    kIdxHighlightAlpha = 11,
    kIdxHighlightAngleRad = 12,
    kIdxRimWidthPx = 13,
    kIdxResolutionScale = 14,
    kIdxCornerRadiusPx = 15,
    kIdxAspectRatio = 16,
    kIdxFalloffExponent = 17,
    kIdxSaturation = 18,
    kOpticsFloatCount = 19
};

// Computes the optical payload for one glass surface.
// `out` must point to at least kOpticsFloatCount floats.
void ComputeGlassOptics(const GlassShapeInput& shape,
                        const GlassStyleInput& style,
                        float resolutionScale,
                        float* out);

}  // namespace amarpomo
