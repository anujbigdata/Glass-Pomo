# PROGRESS.md — Amar Pomo

> Keep this file short and current. New agents: read `AGENTS.md` first, then follow its start-here protocol.

## Status: feature-complete; debug build + 65 JVM unit tests pass; **not yet run on a device** (no phone attached)

## Done

- Full app source written (single `:app` module, pure Kotlin + Compose MVI):
  - `core/design` (theme, glass palette, typography, drifting aurora `AmbientBackground`), `core/ui`
    (`AmarTopBar`, formatting, haptics, vector icons), `core/glass` (`LiquidGlass.kt`, tokens, motion/governor
    wiring, glass components, vendored Apache-2.0 backdrop under `core/glass/backdrop/`), `core/glassnative`
    (JNI bridge, `GlassNativeEngine` + Kotlin fallbacks for optics/spring/governor).
  - `domain` (models, repository interfaces, `SaveSessionUseCase`, `ObserveStatsUseCase`, `StatsCalculator`),
    `data` (Room DB/DAO/repository, DataStore `amarpomo_prefs` store, repository impls), `AppContainer`.
  - `feature/stopwatch` (Contract, ViewModel, Screen) and `feature/stats` (Contract, ViewModel, Screen,
    bar chart); `app` shell (`AmarPomoRoot`, `AppShell` with NavHost + glass bottom nav).
- C++17 native core (`app/src/main/cpp/`): `glass_types.h`, `glass_optics.cpp`, `glass_spring.*`,
  `glass_governor.*`, `jni_bridge.cpp`, `CMakeLists.txt`; all 11 JNI symbols exported and verified in
  `libamarpomo_glass.so` (arm64-v8a): `JNI_OnLoad` + 10 `Java_com_amarpomo_app_core_glassnative_GlassNativeBridge_*`
  functions (compute optics, spring create/step/value/isSettled/destroy, governor create/report/scale/destroy).
- Resources/manifest/launcher icon, `README.md`, `third_party/LICENSE-APACHE-2.0.txt`.
- **JVM tests: 65 passed, 0 failed** (`.\gradlew.bat :app:testDebugUnitTest`, last run after final edits):
  `TimeFormatTest` 5, `ActiveStopwatchTest` 10, `StatsCalculatorTest` 17, `StatsViewModelTest` 11,
  `StopwatchViewModelTest` 11, `GlassNativeEngineFallbackTest` 11.
- **Debug build succeeds**: `.\gradlew.bat :app:assembleDebug` → `app/build/outputs/apk/debug/app-debug.apk`
  (~38 MB, `arm64-v8a` only, contains `lib/arm64-v8a/libamarpomo_glass.so`); no Kotlin compiler warnings.
- Git repository initialized; initial commit contains the source above.

## Not done / blocked

- **No on-device verification yet**: `adb devices -l` shows no attached device, so the APK has never been
  installed or launched. Unverified at runtime: app startup, native `.so` loading on Android, liquid-glass
  rendering/blur/lens and governor tiers, glass + theme toggles, stopwatch persistence across process death
  and reboot, Reset session save + snackbar, Today card refresh, Stats navigation/chart, haptics, back/edge-to-edge.

## Files changed (initial commit)

- All project files are new (no prior git history): `README.md`, `PROGRESS.md` updated; sources under
  `app/src/main/java/com/amarpomo/app/`, `app/src/main/cpp/`, `app/src/test/java/com/amarpomo/app/`,
  Gradle config (`settings.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml`, wrapper),
  `third_party/LICENSE-APACHE-2.0.txt` (see `git show --stat HEAD`).
- Untracked by design: `local.properties`, `build/`, `app/build/`, `.gradle/`, `.kotlin/`.

## Decisions

- Stopwatch only, no lap tracking; session saved on Reset if duration ≥ 1000 ms (shorter runs discarded
  silently); sessions bucketed by start time; elapsed derived from `elapsedRealtime()` with wall clock only
  for timestamps; restore of a running state whose `runningSinceElapsedMs > elapsedRealtime()` (reboot)
  becomes paused.
- Glass samples only the recorded `AmbientBackground` layer (`LayerBackdrop` + `LocalAppBackdrop`); tiers:
  Full (blur 8dp + lens, 0.36 scale, API 33+), Frost (blur 16dp, 0.26 scale, API 31–32), Lightweight
  (tint/rim/shadow, no sampling). Governor tiers are driven by C++ EMA over frame times.
- `StopwatchViewModel` serializes DataStore writes through a `Mutex` and catches `Exception` per write so
  rapid Start/Pause/Reset transitions land in order and a failed write never crashes the timer.
- ViewModel tests cancel viewModelScope via a `ViewModelStore.clear()` in `finally` inside `runTest`
  (20 s timeout): the stopwatch VM's perpetual Today-refresh loop / 16 ms ticker would otherwise make
  `runTest`'s idle drain spin forever; tests never call `advanceUntilIdle()` on the stopwatch VM.
- Debug signing with the default debug keystore; arm64-v8a only (target device is a Galaxy S24 FE).

## Next step

1. Connect the Galaxy S24 FE (USB debugging authorised), confirm with `adb devices -l`.
2. `adb install -r app\build\outputs\apk\debug\app-debug.apk`; launch `com.amarpomo.app`.
3. Smoke-test: glass on/off toggle, dark/light toggle, Start/Pause/Resume/Reset (≥1 s → "Session saved"
   snackbar + Today card increments, <1 s → discarded), kill/relaunch while running, Stats periods /
   prev-next / bucket tap / All-time, rotation. Watch `adb logcat --pid=$(adb shell pidof -s com.amarpomo.app)`
   for `UnsatisfiedLinkError`, `RenderEffect`/shader failures or crashes; record results here.
