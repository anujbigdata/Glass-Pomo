#include "glass_spring.h"

#include <algorithm>
#include <cmath>

namespace amarpomo {
namespace {

constexpr float kMaxFrameSeconds = 0.05f;        // never integrate more than 50 ms at once
constexpr float kMaxSubstepSeconds = 1.0f / 240.0f;
constexpr float kPositionEpsilon = 0.0004f;
constexpr float kVelocityEpsilon = 0.0004f;

}  // namespace

void SpringInit(SpringState& state, float stiffness, float dampingRatio, float initialValue) {
    state.stiffness = std::max(stiffness, 1.0f);
    state.dampingRatio = std::max(dampingRatio, 0.0f);
    state.mass = 1.0f;
    state.value = initialValue;
    state.velocity = 0.0f;
    state.target = initialValue;
}

void SpringRetarget(SpringState& state, float target) {
    state.target = target;
}

float SpringStep(SpringState& state, float dtSeconds) {
    const float dt = std::min(std::max(dtSeconds, 0.0f), kMaxFrameSeconds);
    if (dt <= 0.0f) {
        return state.value;
    }

    const float k = state.stiffness;
    const float c = 2.0f * state.dampingRatio * std::sqrt(k * state.mass);

    // Fixed upper bound on the sub-step keeps the explicit integrator stable
    // even when a frame arrives late (e.g. a 120 Hz -> 60 Hz jank spike).
    const int steps = std::max(1, static_cast<int>(std::ceil(dt / kMaxSubstepSeconds)));
    const float h = dt / static_cast<float>(steps);
    for (int i = 0; i < steps; ++i) {
        const float displacement = state.value - state.target;
        const float acceleration = (-k * displacement - c * state.velocity) / state.mass;
        state.velocity += acceleration * h;
        state.value += state.velocity * h;
    }

    if (SpringIsSettled(state)) {
        state.value = state.target;
        state.velocity = 0.0f;
    }
    return state.value;
}

bool SpringIsSettled(const SpringState& state) {
    return std::fabs(state.velocity) < kVelocityEpsilon &&
           std::fabs(state.value - state.target) < kPositionEpsilon;
}

}  // namespace amarpomo
