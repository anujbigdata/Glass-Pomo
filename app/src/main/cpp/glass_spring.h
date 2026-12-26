#pragma once

namespace amarpomo {

// Damped spring: a = (-k * (x - target) - c * v) / m with m = 1 and
// c = 2 * zeta * sqrt(k * m). Integrated with sub-stepped semi-implicit Euler.
struct SpringState {
    float value = 0.0f;
    float velocity = 0.0f;
    float target = 0.0f;
    float stiffness = 420.0f;
    float dampingRatio = 0.72f;
    float mass = 1.0f;
};

void SpringInit(SpringState& state, float stiffness, float dampingRatio, float initialValue);
void SpringRetarget(SpringState& state, float target);
float SpringStep(SpringState& state, float dtSeconds);
bool SpringIsSettled(const SpringState& state);

}  // namespace amarpomo
