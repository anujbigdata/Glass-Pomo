# AGENTS.md — Glass Pomo

Guide for any coding agent (or human) joining this repository.

## What this project is

**Glass Pomo** is a native Android stopwatch app built with **Kotlin + Jetpack Compose (MVI)** in a
clean multi-module Gradle architecture on top of **Room** (session history), **DataStore** (live
stopwatch + theme/glass settings), **Koin** DI, and **type-safe Compose Navigation**. Its signature
is a **liquid-glass UI** rendered with Android `RenderEffect` + AGSL `RuntimeShader` (vendored
Apache-2.0 `Kyant0/backdrop` sources), paired with a **C++17 native core** (`libglasspomo_glass.so`,
NDK + CMake + JNI) that solves glass optics, spring physics, and a frame-time performance governor.

- Application ID: `com.glasspomo.app`
- `minSdk 31` (Android 12), `targetSdk`/`compileSdk 37` (minor 2)
- Built with CLI / VS Code only (no Android Studio, no emulator; physical Galaxy S24 FE over USB)
- Multi-module architecture with `:build-logic:convention` plugins & Koin DI
- Dual themes: **Aurora Glass** (System / Light / Dark) and **Obsidian** (OLED dark midnight-violet glow)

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

Use PowerShell from the repo root (`C:\Users\anuj\Documents\Default Project\Glass Pomo`).

```powershell
# Build debug APK (also compiles the C++ native library via CMake/NDK)
.\gradlew.bat :app:assembleDebug

# Run all JUnit5 unit tests across every module
.\gradlew.bat :core:domain:test :core:presentation:testDebugUnitTest :core:design-system:testDebugUnitTest :feature:stopwatch:domain:test :feature:stopwatch:presentation:testDebugUnitTest :feature:stats:domain:test :feature:stats:data:testDebugUnitTest :feature:stats:presentation:testDebugUnitTest :app:testDebugUnitTest

# Install on the connected phone (USB debugging)
adb install -r app\build\outputs\apk\debug\app-debug.apk

# Logs
adb logcat --pid=$(adb shell pidof -s com.glasspomo.app)
```

- `JAVA_HOME`: Oracle JDK 25 at `C:\Program Files\Java\jdk-25.0.5.1`.
- Android SDK: `C:\Users\anuj\AppData\Local\Android\Sdk` (referenced by untracked `local.properties`).
- SDK packages installed: `platforms/android-37.0`, `build-tools/37.0.0`, `ndk/30.0.16248370`,
  `cmake/3.31.6`, `platform-tools/37.0.3`.
- Gradle 9.9.4 wrapper is checked in; do not use a system Gradle.

## Repo layout

```
Glass Pomo/
├── AGENTS.md · PROGRESS.md · README.md · .gitignore
├── settings.gradle.kts · build.gradle.kts · gradle.properties · local.properties (untracked)
├── gradle/libs.versions.toml · gradle/wrapper/ · gradlew(.bat)
├── third_party/                          # Apache-2.0 license text for vendored backdrop
├── build-logic/convention/               # Gradle convention plugins (application, library, feature, domain, compose, koin, room, serialization)
├── core/
│   ├── domain/                           # Pure Kotlin models, TimeSource, DataSource interfaces, Result/DataError, use cases
│   ├── database/                         # Room GlassPomoDatabase, SessionEntity, SessionDao, CoreDatabaseModule
│   ├── data/                             # AndroidTimeSource, PrefsDataStore, RoomSessionDataSource, DataStoreSettingsDataSource, CoreDataModule
│   ├── presentation/                     # UiText, ObserveAsEvents, DataErrorToUiText, TimeFormat (HH:MM:SS), GlassPomoHaptics
│   └── design-system/                    # C++17 native core (src/main/cpp/), JNI (glassnative/), vendored Apache-2.0 backdrop/, Theme, GlassPalette, LiquidGlass, Glass components
├── feature/
│   ├── stopwatch/
│   │   ├── domain/                       # ActiveStopwatch state machine + ActiveStopwatchLocalDataSource
│   │   ├── data/                         # DataStoreActiveStopwatchDataSource + StopwatchDataModule
│   │   └── presentation/                 # StopwatchContract/ViewModel/Root/Screen + StopwatchRoute + StopwatchPresentationModule
│   └── stats/
│       ├── domain/                       # BackupError, BackupStorageDataSource, SessionBackupUseCase
│       ├── data/                         # ContentResolverBackupDataSource (bounded 5 MB SAF reader) + StatsDataModule
│       └── presentation/                 # StatsContract/ViewModel/Root/Screen, StatsBarChart, StatsUiModels + StatsRoute + StatsPresentationModule
└── app/                                  # GlassPomoApplication (startKoin), MainActivity, GlassPomoRoot (nav & backdrop shell), AppShellViewModel, AppPresentationModule
```

Dependency rule: `:app` wires `:core:*` and `:feature:*:*`; `presentation → domain ← data`;
`:feature:*` modules never depend on other features; `:core:domain` and `:feature:*:domain` are
pure Kotlin/JVM modules with no Android framework dependencies.

## Architecture rules

- **MVI**: each feature exposes immutable `@Stable` `State`, sealed `Action`, and sealed `Event`
  in `*Contract.kt`; ViewModels manage `StateFlow<State>` and `Channel<Event>` (`onAction(action)`),
  wired via `*Root` (which collects lifecycle-aware state and `ObserveAsEvents`) + stateless
  `*Screen(state, onAction, ...)`.
- **Error handling**: domain/data boundaries return `Result<D, E>` / `EmptyResult<E>` (`DataError`,
  `BackupError`), mapped to `UiText` in presentation (`DataErrorToUiText`, `BackupErrorToUiText`).
- **DI**: Koin modules per layer (`coreDatabaseModule`, `coreDataModule`, `stopwatchDataModule`,
  `stopwatchPresentationModule`, `statsDataModule`, `statsPresentationModule`, `appPresentationModule`)
  started in `GlassPomoApplication`. ViewModels are injected via `koinViewModel()`.
- **Navigation**: Type-safe Navigation Compose with `@Serializable` `StopwatchRoute` and `StatsRoute`
  and `NavGraphBuilder.stopwatchGraph(...)` / `statsGraph(...)` extension functions.
- **Stopwatch is stopwatch-only** — no Pomodoro timer, **no lap tracking**.
- **Timing** is monotonic and drift-free: `elapsed = accumulatedMs + (elapsedRealtime() -
  runningSinceElapsedMs)` while running; wall clock only for session timestamps. Ticker is display-only.
  Reboot detection: persisted `runningSinceElapsedMs > elapsedRealtime()` → restore as paused.
- **Saving**: a session is inserted into Room on **End** if its duration is at least 1000 ms; shorter
  runs are silently discarded. **Reset** only clears to Idle without saving. Sessions are bucketed by **start time**.
- **Stats periods**: Daily (24 hourly buckets), Weekly (Mon–Sun, 7 day buckets, ISO), Monthly (days of
  month), Yearly (12 months), All-time (monthly buckets + hero total). Range math uses `java.time` with
  an explicit `ZoneId` parameter.
- **Units**: timer displays 6 digits `HH:MM:SS` (`formatStopwatch`); stats show human-readable durations.

## Liquid glass — how it works and how to touch it

- `core/design-system/src/main/java/com/glasspomo/app/core/glass/backdrop/` is **vendored from
  Kyant0/backdrop v2.0.0** (Apache-2.0, see headers and `third_party/LICENSE-APACHE-2.0.txt`). Keep headers intact.
- Dual-layer backdrop topology in `GlassPomoRoot`:
  - `ambientBackdrop`: records `AmbientBackground` only; sampled by interior glass elements (`TimerDisc`, cards, controls, segmented thumb) so they never self-sample.
  - `contentBackdrop`: wraps the full screen layer (`AmbientBackground` + `NavHost`); sampled by floating overlay chrome (`GlassNavBar`, `GlassPomoTopBar`, `TopProgressiveBlur`, `GlassMenuPopover`) so scrolled cards/charts visibly blur and refract underneath.
  - `GlassNavBar` is a compact centered pill capsule (does **not** collapse/minimize on scroll) with a spring-animated chromatic lens pill powered by `rememberCombinedBackdrop(pageBackdrop, barGlassBackdrop, tabsLayerBackdrop)`.
- `Modifier.liquidGlass(shape, style, tint, backdrop)` (in `core/design-system/.../glass/LiquidGlass.kt`):
  - samples `backdrop`, runs C++ optics solver (`GlassNativeEngine.computeOptics`), applies vibrancy (`colorControls`), `blur` (clamped at 40% minDim so 16dp Frost works cleanly on 60dp capsules), and Full-tier AGSL `lens` refraction + dispersion (API 33+).
  - User toggles in the top-right (`⋮`) liquid-glass menu (persisted in DataStore `glasspomo_prefs`):
    `Liquid Glass` (default on), `Better Performance for Glass` (default off; forces Frost blur without lens shader), and `Progressive Blur` (default on; top status-bar blur fade).

## Licensing / references

- `C:\Users\anuj\Documents\Default Project\_references\` holds study-only references (BitChord is
  **GPL-3.0** — do not copy code from it; only Apache-2.0 `Kyant0/backdrop` + original code belong here).
