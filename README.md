# Amar Pomo

A native Android **stopwatch** with a **liquid-glass** interface. Pure Kotlin + Jetpack Compose
(MVI), Room for session history, DataStore for live state and settings, and a small C++17 native
core (NDK + CMake + JNI) that drives the glass optics, spring physics and frame-time performance
governor.

Stopwatch only — no Pomodoro timer, no lap tracking.

## Highlights

- **Liquid glass everywhere** — timer disc, buttons, cards, segmented control, bottom navigation and
  snackbar are real surfaces: they blur and refract the animated aurora background behind them using
  Android `RenderEffect` and AGSL `RuntimeShader` (via vendored Apache-2.0
  [Kyant0/backdrop](https://github.com/Kyant0/backdrop) sources).
- **Adaptive quality governor** — per-frame timings from the C++ core pick between three tiers:
  Full (blur + lens refraction, API 33+, 0.36× recording scale), Frost (blur only, 0.26×, API 31–32
  or after a downgrade) and Lightweight (tint + rim + shadow, no backdrop sampling).
- **C++17 native core** (`libamarpomo_glass.so`) — optics solver, damped-spring integrator and EMA
  tier state machine over JNI. Every call falls back to a pure-Kotlin mirror if the library cannot
  load, so glass never crashes the app.
- **Drift-free stopwatch** — elapsed time is always derived from `SystemClock.elapsedRealtime()`
  (`accumulated + now - runningSince`); the 16 ms ticker only publishes display snapshots. Live
  state survives rotation, process death and reboot (the latter restores a running stopwatch as
  paused).
- **Session history** — Reset writes the run to Room when it lasted at least 1 s (shorter runs are
  discarded silently) and shows a "Session saved" snackbar.
- **Stats** — Day (24 hourly buckets), Week (Mon–Sun), Month, Year and All-time (monthly buckets) with
  range navigation, hero total, average/longest tiles, a tappable animated bar chart with best-bucket
  marker, and the session list. All range math uses `java.time` with an explicit `ZoneId` (DST and
  midnight edges are unit-tested).
- **Dark + light themes** — toggle in the top bar (persisted), or follow the system before the first
  toggle. A top-bar sparkle button switches liquid glass on/off (falls back to the lightweight tier).
- **Material You-free, dependency-light** — single `:app` module, manual DI, hand-drawn vector icons,
  no Hilt, no icon pack.

## Requirements

- Android 12+ (API 31), `minSdk 31`, `targetSdk`/`compileSdk` 37 (minor 2)
- JDK 17+ (developed and built with Oracle JDK 25)
- Android SDK with platform `android-37.2`, build-tools 37.0.0, NDK 30.0.16248370, CMake 3.31.6
- The Gradle wrapper (9.9.4) is checked in — no system Gradle needed
- Device: developed against a Samsung Galaxy S24 FE (`arm64-v8a`) over USB debugging; no emulator
  is used

## Build, test, install

Run from the repository root in PowerShell:

```powershell
# Debug APK (also compiles libamarpomo_glass.so via CMake/NDK)
.\gradlew.bat :app:assembleDebug

# JVM unit tests (stats range math, DST/midnight bucketing, formatting, stopwatch logic,
# ViewModels, native-engine fallbacks)
.\gradlew.bat :app:testDebugUnitTest

# Install on a connected device
adb install -r app\build\outputs\apk\debug\app-debug.apk

# Logs from the app process
adb logcat --pid=$(adb shell pidof -s com.amarpomo.app)
```

If Gradle cannot find the JDK, set `JAVA_HOME` (for example
`$env:JAVA_HOME = 'C:\Program Files\Java\jdk-25.0.5.1'`). The Android SDK location lives in the
untracked `local.properties`.

The APK is written to `app/build/outputs/apk/debug/app-debug.apk` (~38 MB, arm64-v8a only).

## Project layout

```
Amarpomo/
├── AGENTS.md · PROGRESS.md · README.md · .gitignore
├── settings.gradle.kts · build.gradle.kts · gradle.properties · (local.properties, untracked)
├── gradle/libs.versions.toml · gradle/wrapper/ · gradlew(.bat)
├── third_party/                  # Apache-2.0 license text for vendored backdrop
└── app/
    ├── build.gradle.kts · proguard-rules.pro
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml
        │   ├── cpp/              # glass_types.h · glass_optics.cpp · glass_spring.* · glass_governor.* · jni_bridge.cpp
        │   ├── java/com/amarpomo/app/
        │   │   ├── AmarPomoApplication.kt · MainActivity.kt · AppContainer.kt
        │   │   ├── app/          # AmarPomoRoot (theme + backdrop layer) · AppShell (nav + bottom bar)
        │   │   ├── core/
        │   │   │   ├── design/   # Theme, GlassPalette, Typography, AmbientBackground
        │   │   │   ├── ui/       # AmarTopBar, TimeFormat, Haptics, AppIcons
        │   │   │   ├── glass/    # LiquidGlass, GlassTokens, GlassMotion, components/, backdrop/ (vendored)
        │   │   │   └── glassnative/  # GlassNativeBridge, GlassNativeEngine, GlassOptics
        │   │   ├── domain/       # model · repository interfaces · usecases (pure Kotlin)
        │   │   ├── data/         # Room (local) · DataStore (store) · repository · mapper
        │   │   └── feature/
        │   │       ├── stopwatch/  # Contract · ViewModel · Screen
        │   │       └── stats/      # Contract · ViewModel · Screen · StatsBarChart
        │   └── res/              # values, adaptive launcher icon
        └── test/java/com/amarpomo/app/   # JVM unit tests
```

Dependency direction: `feature → domain ← data`; `core` never depends on features.

## Architecture

- **MVI per feature** — `Contract.kt` (immutable `State`, sealed `Intent` / `Effect`),
  `ViewModel` (`MutableStateFlow<State>` + `Channel<Effect>`, `onIntent`), stateless `Screen`.
  Screens collect state with `collectAsStateWithLifecycle()`; effects are collected in
  `LaunchedEffect`.
- **Manual DI** — `AppContainer` is created by `AmarPomoApplication`; ViewModels get dependencies via
  `viewModelFactory { initializer { … } }`. Both ViewModels are Activity-scoped in `AppShell` so the
  stopwatch keeps running while the Stats tab is open.
- **Persistence** — Room table `sessions` (`startedAtEpochMs`, `endedAtEpochMs`, `durationMs`),
  queried by start-time range. Live stopwatch state and settings (`glass_enabled`, `theme_mode`) live
  in one Preferences DataStore (`amarpomo_prefs`). Store writes from the stopwatch ViewModel are
  serialized so quick Start/Pause/Reset transitions persist in order.
- **Timing rules** — elapsed = `accumulatedMs + (elapsedRealtime - runningSinceElapsedMs)` while
  running; wall clock only stamps start/end. On restore, a `runningSinceElapsedMs` greater than the
  current monotonic clock (reboot) restores as paused with the banked time intact.
- **Stats periods** — Daily (24 hourly buckets), Weekly (ISO Mon–Sun, 7 day buckets), Monthly (days
  of month), Yearly (12 months), All-time (monthly buckets from first to last session). Sessions are
  bucketed by start time in the requested `ZoneId`.

## Liquid glass pipeline

1. `AmarPomoRoot` records **only** `AmbientBackground` (five drifting aurora blobs) into a vendored
   `LayerBackdrop` via `Modifier.layerBackdrop(backdrop)`. No glass surface is ever placed inside
   that layer, so surfaces never sample themselves.
2. `LocalAppBackdrop` exposes the recorded layer. Every glass surface (`Modifier.liquidGlass(shape,
   style)`) is a later sibling that calls `drawBackdrop(...)`:
   - C++ `GlassNativeEngine.computeOptics(...)` turns dp style values and the surface size into
     pixel parameters in the recorded layer's reduced resolution (blur radius, lens height and
     displacement, dispersion, tint/highlight alpha, rim width, saturation, falloff exponent).
   - Effects chain: `colorControls(saturation)` → `blur(blurRadiusPx)` → `lens(refractionHeight,
     refractionAmount, depthEffect, chromaticAberration)` on Full tier.
   - Then the tint fill, `Highlight` rim and `Shadow` are drawn sharp.
3. `rememberGlassGovernor` feeds frame times to the C++ governor while the screen is RESUMED and
   glass is on. Sustained slow frames (EMA > 18.5 ms for 36 frames) step down one tier; fast frames
   (EMA < 12.5 ms) step back up (420 frames, or 600 frames after having reached Lightweight).
4. When glass is disabled, the governor is at Lightweight, or the API lacks `RenderEffect` (below
   31), surfaces use `lightweightGlass` (tint, gradient rim, hairline border, shadow) and the
   backdrop layer is not recorded at all.

`core/glass/backdrop/` is vendored from Kyant0/backdrop v2.0.0 with the package renamed to
`com.amarpomo.app.core.glass.backdrop`; the license headers are kept. Local additions are limited to
a recording-resolution scale and avoiding double recording/compositing (marked `Vendored change` /
`Vendored addition` in the source comments).

### Native core (`app/src/main/cpp/`)

| File | Contents |
| --- | --- |
| `glass_types.h` | Shared `GlassShapeInput`, `GlassStyleInput`, `OpticsIndex` (19-float output layout) |
| `glass_optics.cpp` | `ComputeGlassOptics` — clamps geometry to safe bounds, scales by density × recording scale |
| `glass_spring.h/.cpp` | Sub-stepped semi-implicit Euler damped spring with settle detection |
| `glass_governor.h/.cpp` | Frame-time EMA performance governor (`GlassTier`: Lightweight / Frost / Full) |
| `jni_bridge.cpp` | JNI entry points matching `GlassNativeBridge` (`Java_com_amarpomo_app_core_glassnative_GlassNativeBridge_*`) |

`GlassNativeEngine` wraps every native call in `runCatching` and falls back to Kotlin mirrors that
implement the same math, so the JVM unit tests exercise the same contract without the `.so`.

## Testing

```powershell
.\gradlew.bat :app:testDebugUnitTest
```

JVM tests cover:

- `ActiveStopwatchTest` — state transitions, pause/resume, sanitize rules including reboot handling
- `TimeFormatTest` — stopwatch/duration formatting, compact durations, session time ranges, calendar
  formatters across zones
- `StatsCalculatorTest` — period bounds, bucketing, aggregates, navigation guards, DST transitions,
  year boundaries, All-time buckets
- `StatsViewModelTest` — period switching, range navigation guards, bucket selection, live updates
- `StopwatchViewModelTest` — restore/sanitize, start/pause/resume persistence order, reset saving
  threshold, snackbar effects, Today card updates
- `GlassNativeEngineFallbackTest` — optics bounds, spring convergence, governor thresholds,
  downgrade/upgrade windows

No instrumentation tests or emulator are used. UI behaviour on the physical device is verified
manually; see `PROGRESS.md` for the latest on-device status.

## Licensing

- App code: original work written for this project.
- `core/glass/backdrop/` — vendored from Kyant0/backdrop, **Apache License 2.0**; see the file
  headers and `third_party/LICENSE-APACHE-2.0.txt`.
- `_references/` (outside this repository) contains study-only material and is not part of the app.

## Agent / contributor notes

`AGENTS.md` holds the start-here protocol, architecture rules and commands; `PROGRESS.md` is the
rolling status log (what is done, what is in progress, and the exact next step).
