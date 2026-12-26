#pragma once

namespace amarpomo {

// Quality tiers for the glass pipeline, from cheapest to richest.
enum GlassTier : int {
    kTierLightweight = 0,  // translucent fill + rim, no backdrop sampling
    kTierFrost = 1,        // backdrop blur + tint, no lens refraction
    kTierFull = 2,         // backdrop blur + lens refraction + dispersion
};

struct GovernorState {
    float emaFrameMs = 16.6f;
    int tier = kTierFull;
    int slowFrames = 0;
    int fastFrames = 0;
    int framesReported = 0;
};

void GovernorInit(GovernorState& governor, int startingTier);

// Feeds one frame time into the governor and returns the (possibly updated)
// tier. Frame times outside (0, 250] ms are ignored.
int GovernorReport(GovernorState& governor, float frameMs, bool glassEnabled);

// Backdrop recording resolution scale for a tier (0 for lightweight).
float GovernorResolutionScale(int tier);

}  // namespace amarpomo
