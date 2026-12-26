#include "glass_governor.h"

#include <algorithm>

namespace amarpomo {
namespace {

// Frame budget thresholds in milliseconds. 60 fps = 16.67 ms, 120 fps = 8.33 ms.
// Slow: EMA above 18.5 ms means we are missing the 60 fps deadline.
// Fast: EMA below 12.5 ms means comfortable headroom.
constexpr float kEmaAlpha = 0.06f;
constexpr float kSlowThresholdMs = 18.5f;
constexpr float kFastThresholdMs = 12.5f;
constexpr int kSlowFramesBeforeDowngrade = 36;   // ~0.6 s at 60 fps
constexpr int kFastFramesBeforeUpgrade = 420;    // ~7 s at 60 fps
constexpr int kFastFramesAfterDrop = 600;        // slower recovery after a drop
constexpr float kResolutionFull = 0.36f;
constexpr float kResolutionFrost = 0.26f;

}  // namespace

void GovernorInit(GovernorState& governor, int startingTier) {
    governor.emaFrameMs = 16.6f;
    governor.tier = std::clamp(
        startingTier,
        static_cast<int>(kTierLightweight),
        static_cast<int>(kTierFull));
    governor.slowFrames = 0;
    governor.fastFrames = 0;
    governor.framesReported = 0;
}

int GovernorReport(GovernorState& governor, float frameMs, bool glassEnabled) {
    // Ignore bogus samples and long stalls (app backgrounded, GC pause, etc.).
    if (!(frameMs > 0.0f) || frameMs > 250.0f) {
        return governor.tier;
    }
    ++governor.framesReported;

    if (!glassEnabled) {
        // Glass is off: nothing to govern. Let the EMA settle to the current
        // cadence so re-enabling starts from a fair baseline.
        governor.emaFrameMs += kEmaAlpha * (frameMs - governor.emaFrameMs);
        return governor.tier;
    }

    governor.emaFrameMs += kEmaAlpha * (frameMs - governor.emaFrameMs);

    if (governor.emaFrameMs > kSlowThresholdMs) {
        ++governor.slowFrames;
        governor.fastFrames = 0;
    } else {
        governor.slowFrames = 0;
        if (governor.emaFrameMs < kFastThresholdMs) {
            ++governor.fastFrames;
        } else {
            governor.fastFrames = 0;
        }
    }

    if (governor.slowFrames >= kSlowFramesBeforeDowngrade && governor.tier > kTierLightweight) {
        governor.tier -= 1;
        governor.slowFrames = 0;
        governor.fastFrames = 0;
        return governor.tier;
    }

    const int framesNeeded =
        (governor.tier == kTierLightweight) ? kFastFramesAfterDrop : kFastFramesBeforeUpgrade;
    if (governor.fastFrames >= framesNeeded && governor.tier < kTierFull) {
        governor.tier += 1;
        governor.slowFrames = 0;
        governor.fastFrames = 0;
    }
    return governor.tier;
}

float GovernorResolutionScale(int tier) {
    switch (tier) {
        case kTierFull:
            return kResolutionFull;
        case kTierFrost:
            return kResolutionFrost;
        default:
            return 0.0f;
    }
}

}  // namespace amarpomo
