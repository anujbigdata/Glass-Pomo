# AGENTS.md — Amar Pomo

Guide for any coding agent (or human) joining this repository.

## What this project is

**Amar Pomo** is a native Android stopwatch app built with **Kotlin + Jetpack Compose (MVI)** on top of
a local **Room** database (session history) and **DataStore** (live stopwatch + settings). Its signature
is a **liquid-glass UI** rendered with Android `RenderEffect` + AGSL `RuntimeShader` (vendored Apache-2.0
`Kyant0/backdrop` sources), paired with a small **C++17 native core** (`libamarpomo_glass.so`, NDK + CMake
+ JNI) that solves glass optics, spring physics, and a frame-time performance governor.

- Application ID: `com.amarpomo.app`
- `minSdk 31` (Android 12), `targetSdk`/`compileSdk 37`
- Built with VS Code + CLI only (no Android Studio, no emulator; physical Galaxy S24 FE over USB)
- Single Gradle module `:app`, manual DI (`AppContainer`), no Hilt
- Dark **and** light theme

## Start-here protocol (required)

Every new agent session must, **before changing anything**:

1. Read `AGENTS.md` and `PROGRESS.md` in full.
2. Run `git status` and inspect the last 3 commits: `git log -3 --oneline --stat`.
3. Reply with **exactly 3 bullet points** summarizing where the project stands and what you intend to do next.
4. **Wait for the user's confirmation** before continuing work.

When you finish a work session, update `PROGRESS.md` (concise — no essays) with:

- What finished / what is in progress
- Files changed (or `git diff --stat` summary)
- Decisions made (and why, if non-obvious)
- The exact next step for the next agent

Do not lie about build/test status. If something was not run on a device, say so.

## Build, test, install

Use PowerShell from the repo root (`C:\Users\anuj\Documents\Default Project\Amarpomo`).

```powershell
# Build debug APK (also compiles the C++ native library via CMake/NDK)
.\gradlew.bat :app:assembleDebug

# Unit tests (stats range math, DST/midnight bucketing, formatting, stopwatch reducer logic)
.\gradlew.bat :app:testDebugUnitTest

# Install on the connected phone (USB debugging)
adb install -r app\build\outputs\apk\debug\app-debug.apk

# Logs
adb logcat --pid=$(adb shell pidof -s com.amarpomo.app)
```

- `JAVA_HOME`: Oracle JDK 25 at `C:\Program Files\Java\jdk-25.0.5.1` (if Gradle/AGP rejects it, install
  Temurin 21 and pin `org.gradle.java.home` in `gradle.properties`).
- Android SDK: `C:\Users\anuj\AppData\Local\Android\Sdk` (referenced by untracked `local.properties`).
- SDK packages installed: `platforms/android-37.0`, `build-tools/37.0.0`, `ndk/30.0.16248370`,
  `cmake/3.31.6`, `platform-tools/37.0.3`. Install more with
  `android.exe sdk install <package>` from `cmdline-tools\latest\bin`.
- Gradle 9.9.4 wrapper is checked in; do not use a system Gradle.
- VS Code extensions: `fwcd.kotlin`, `vscjava.vscode-gradle`, `redhat.vscode-xml`, `ms-vscode.cpptools`.

## Repo layout

```
Amarpomo/
├── AGENTS.md · PROGRESS.md · README.md · .gitignore
├── settings.gradle.kts · build.gradle.kts · gradle.properties · local.properties (untracked)
├── gradle/libs.versions.toml · gradle/wrapper/ · gradlew(.bat)
├── third_party/                  # Apache-2.0 license text for vendored backdrop
└── app/
    ├── build.gradle.kts · proguard-rules.pro
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml
        │   ├── cpp/              # C++17 native core + JNI (CMakeLists.txt, glass_*.cpp/h, jni_bridge.cpp)
        │   ├── java/com/amarpomo/app/
        │   │   ├── AmarPomoApplication.kt · MainActivity.kt · AppContainer.kt
        │   │   ├── app/          # root composable, navigation shell, glass bottom nav
        │   │   ├── core/
        │   │   │   ├── design/   # theme, palette, typography, ambient background
        │   │   │   ├── ui/       # shared composables, formatters, haptics, icons
        │   │   │   ├── glass/    # vendored backdrop (Apache-2.0) + LiquidGlass.kt + glass components
        │   │   │   └── glassnative/  # JNI bridge, NativeGlassEngine, Kotlin fallback, spring/governor handles
        │   │   ├── domain/       # model · repository interfaces · usecases (pure Kotlin, no Android UI)
        │   │   ├── data/         # local (Room) · store (DataStore) · repository impl · mapper
        │   │   └── feature/
        │   │       ├── stopwatch/  # Contract · ViewModel (MVI) · Screen
        │   │       └── stats/      # Contract · ViewModel (MVI) · Screen · chart components
        │   └── res/              # values, drawable (adaptive icon), mipmap-anydpi-v26
        └── test/java/com/amarpomo/app/   # JVM unit tests
```

Dependency rule: `feature → domain ← data`; `core` never depends on features. Everything is in one Gradle
module, so `internal` is module-wide.

## Architecture rules

- **MVI**: each feature has `Contract.kt` (`State` data class, sealed `Intent`, sealed `Effect`),
  a `ViewModel` (`MutableStateFlow<State>` + `Channel<Effect>`, `onIntent(intent)`), and a stateless
  `Screen(state, onIntent, ...)`. Screens collect with `collectAsStateWithLifecycle()`; effects via
  `LaunchedEffect` + `collect`.
- **DI**: manual `AppContainer` on `AmarPomoApplication`; ViewModels get dependencies via
  `viewModelFactory { initializer { ... } }` reading `APPLICATION_KEY`.
- **Stopwatch is stopwatch-only** — no Pomodoro timer, **no lap tracking**.
- **Timing** is monotonic and drift-free: `elapsed = accumulatedMs + (SystemClock.elapsedRealtime() -
  runningSinceElapsedMs)` while running; wall clock only for session timestamps. Ticker is display-only.
  Reboot detection: persisted `runningSinceElapsedMs > elapsedRealtime()` → restore as paused.
- **Saving**: a session is inserted into Room on **Reset** if its duration is at least 1000 ms; shorter
  runs are silently discarded. Sessions are bucketed by **start time**.
- **Stats periods**: Daily (24 hourly buckets), Weekly (Mon–Sun, 7 day buckets, ISO), Monthly (days of
  month), Yearly (12 months), All-time (monthly buckets + hero total). Range math uses `java.time` with
  an explicit `ZoneId` parameter (tests use fixed zones for DST/midnight edges).
- **Units**: timer displays `HH:MM:SS.cc`; stats show human-readable durations.

## Liquid glass — how it works and how to touch it

- `core/glass/backdrop/` is **vendored from Kyant0/backdrop v2.0.0** (Apache-2.0, see headers and
  `third_party/`), package renamed to `com.amarpomo.app.core.glass.backdrop`. Keep the license headers.
- The app root records **only the ambient background** into a `LayerBackdrop` (`Modifier.layerBackdrop`).
  All liquid-glass surfaces are siblings drawn **above** that layer and sample it via `LocalAppBackdrop`
  — never put a glass surface inside the recorded layer (that would self-sample).
- `Modifier.liquidGlass(shape, style, tint)` (in `core/glass/LiquidGlass.kt`):
  - samples `LocalAppBackdrop`, runs `effects`: saturation via `colorControls`, `blur`, and (Full tier
    only, API 33+) `lens` refraction + dispersion; draws tint in `onDrawSurface`; adds `Highlight` rim
    and `Shadow`.
  - tier selection from `LocalGlassTier` (frame-time governor): Full (blur 8dp + lens, scale ~0.36),
    Frost (blur 16dp, scale ~0.26, no lens), Lightweight (no backdrop sampling: tint + rim + shadow).
    Liquid glass is always on; there is no glass-off toggle. The governor may degrade to Lightweight
    based on frame time, but the user cannot disable glass.
  - API 31–32: starts at Frost (no AGSL runtime shader).
  - Optics (blur px, refraction height/amount px, dispersion, saturation, tint alpha, etc.) come from
    the **C++ solver** via `GlassNativeEngine.computeOptics(...)`; the Kotlin fallback mirrors the same
    math and is used automatically if `libamarpomo_glass.so` fails to load.
- `core/glassnative/`: `GlassNativeBridge` (`@JvmStatic external fun`s, JNI symbol prefix
  `Java_com_amarpomo_app_core_glassnative_GlassNativeBridge_`), `GlassNativeEngine` (public API, never
  throws), native + fallback implementations of `GlassSpring` (semi-implicit Euler damped spring) and
  `GlassGovernor` (frame-time EMA tier state machine).
- `core/glass/LiquidGlass.kt` also exposes `Modifier.lightweightGlass(...)` for the no-sampling fallback.
- Glass style constants live in `core/glass/GlassTokens.kt` / `GlassStyle`.
- JNI C++ functions must stay in sync with `GlassNativeBridge` names and array layout
  `amarpomo::OpticsIndex` ↔ `GlassOptics` in Kotlin.

## Feature behavior notes

- **Settings** persisted in DataStore (`amarpomo_prefs`): `theme_mode` (`system`/`light`/`dark`, default `system`).
  Theme toggle lives in the top bar as a glass icon button. Liquid glass is always on; there is no glass-off toggle.
- **Stopwatch screen** shows: top bar (subtitle + theme toggle), large circular liquid-glass timer disc
  (`HH:MM:SS.cc`, status label), rotating accent ring while running, controls (Reset secondary, Start /
  Pause / Resume primary pill, red **End** button to the right of Pause when running), and a "Today"
  glass summary card (total + sessions today, live from Room).
  - **End**: finishes the run, saves it to Room if ≥ 1 s, shows "Session saved" snackbar, clears to Idle.
  - **Reset**: clears the stopwatch to Idle only — never saves, never emits an effect.
- **Stats screen**: glass segmented control (Day / Week / Month / Year / All), range navigator
  (‹ › + jump-to-now, hidden/disabled for All-time), total hero + average/longest cards, tappable bar
  chart (selected-bucket details + best marker; bars animate on data change), session list rows, and a
  bottom "Import & export" card (Export data / Import data via the system file picker).
- Navigation: Navigation Compose, two destinations (`stopwatch`, `stats`), floating glass bottom nav bar
  with an animated traveling glass selection pill. Haptics via `LocalView.performHapticFeedback`.

## Licensing / references

- `C:\Users\anuj\Documents\Default Project\_references\` holds study-only references (BitChord is
  **GPL-3.0** — do not copy code from it; backdrop sources are Apache-2.0). Keep the app free of GPL code
  unless the user explicitly relicenses the project.
- When updating vendored backdrop, keep the `Vendored from Kyant0/backdrop` header comments intact.
