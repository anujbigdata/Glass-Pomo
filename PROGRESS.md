# PROGRESS.md — Amar Pomo

> Keep this file short and current. New agents: read `AGENTS.md` first, then follow its start-here protocol.

## Status: all requested fixes implemented; 82 JVM unit tests pass; debug build succeeds; **not yet run on a device** (no phone attached)

## Done

- Full app source (single `:app` module, pure Kotlin + Compose MVI):
  - `core/design`, `core/ui` (`AmarTopBar` now subtitle + theme toggle only; brand block + sparkle glass toggle removed), `core/glass` (glass always on; `LocalGlassEnabled` removed; governor resumed-only; transparency/tint/rim overhauled; brighter nav bar & segmented thumb), vendored Apache-2.0 backdrop under `core/glass/backdrop/`, `core/glassnative` (JNI + Kotlin fallbacks).
  - `domain`, `data` (Room + `replaceAll`/`loadAll` for import, DataStore settings without `glass_enabled`), `AppContainer` (added `sessionBackup`).
  - `feature/stopwatch`: `End` finishes/saves (≥1 s, emits `SessionSaved`); `Reset` only clears to Idle, no save, no effect; red End button right of Pause when RUNNING; Today card copy "end to save".
  - `feature/stats`: import/export via versioned JSON (`amarpomo-backup` v1) + SAF (`CreateDocument`/`OpenDocument`), `StatsEffect.ExportReady/Imported/Failure`, `BackupCard` at bottom of stats list.
  - `app` shell (`AmarPomoRoot`, `AppShell` with NavHost + glass bottom nav); theme toggle only in top bar.
- C++17 native core (`app/src/main/cpp/`): unchanged optics/spring/governor; 11 JNI symbols verified.
- **JVM tests: 82 passed, 0 failed** (`.\gradlew.bat :app:testDebugUnitTest`):
  `TimeFormatTest` 5, `ActiveStopwatchTest` 10, `StatsCalculatorTest` 17, `StatsViewModelTest` 14 (+3 backup),
  `StopwatchViewModelTest` 14 (+3 end/reset, −4 old reset-save), `GlassNativeEngineFallbackTest` 11,
  `SessionBackupUseCaseTest` 6.
- **Debug build succeeds**: `.\gradlew.bat :app:assembleDebug` →
  `app/build/outputs/apk/debug/app-debug.apk` (38,333,143 bytes, `arm64-v8a` only, contains
  `lib/arm64-v8a/libamarpomo_glass.so`), SHA-256 `DC5821CBE55FFA7E3EE8F78F7CBC941385182B0CE341A01EB36BFE1B498C2219`.
- Git: initial commit `528b004` on `main`; working tree had the fix changes above (committed below).

## Not done / blocked

- **No on-device verification yet**: `adb devices -l` shows no attached device, so the APK has never been
  installed or launched. Unverified at runtime: app startup, native `.so` loading on Android, liquid-glass
  rendering/blur/lens and governor tiers, End/Reset behavior, Today card, Stats navigation/chart, import/export
  via SAF, haptics, back/edge-to-edge.

## Files changed (this session)

- `app/build.gradle.kts` (+1): `testImplementation(libs.json)`
- `gradle/libs.versions.toml` (+2): `json` version + library
- `app/src/main/java/…/app/AmarPomoRoot.kt`: removed glassEnabled collection, glass always on
- `app/src/main/java/…/app/AppShell.kt`: removed glassEnabled/onToggleGlass plumbing
- `app/src/main/java/…/core/ui/AmarTopBar.kt`: stripped brand block + sparkle toggle; theme toggle only
- `app/src/main/java/…/core/glass/*`: `LocalGlassEnabled` removed, `LiquidGlass` always-on, `GlassMotion` resumed-only,
  `GlassTokens` retuned presets + rim, `GlassNavBar`/`GlassSegmentedControl` brighter pill
- `app/src/main/java/…/core/design/GlassPalette.kt`: translucent neutral-white tint, stronger rim
- `app/src/main/java/…/feature/stopwatch/Contract/ViewModel/Screen`: End vs Reset semantics, red End button
- `app/src/main/java/…/feature/stats/Contract/ViewModel/Screen`: import/export intents/effects, SAF, BackupCard
- `app/src/main/java/…/data/local/SessionDao.kt`: `insertAll`, `deleteAll`, `loadAll`, `replaceAll`
- `app/src/main/java/…/data/repository/SessionRepositoryImpl.kt`: export + replace impl
- `app/src/main/java/…/domain/repository/{SessionRepository,SettingsRepository}.kt`: replaced/removed glass setting
- `app/src/main/java/…/data/store/DataStoreSettingsRepository.kt`: removed glass_enabled
- `app/src/main/java/…/domain/usecase/SessionBackupUseCase.kt` (new): JSON backup v1, replace-on-import
- `app/src/test/…`: StopwatchViewModelTest (end/reset), StatsViewModelTest (backup), SessionBackupUseCaseTest (new)

## Decisions

- Glass is always on; the `glass_enabled` DataStore key and top-bar toggle were removed. Stale persisted
  `glass_enabled=false` is ignored (key no longer read). The governor still degrades Full → Frost → Lightweight
  based on frame time.
- `End` saves the run (≥1 s inclusive, same as prior Reset rule) and emits `SessionSaved`; `Reset` discards
  without saving or emitting. Short runs (< 1 s) are silently discarded on End.
- Backup format: versioned JSON (`{"format":"amarpomo-backup","version":1,"exportedAt":...,"sessions":[...]}`),
  written/read via SAF. Import replaces the entire session table so an exported file restores exactly itself.
- `org.json` added as a test dependency for JSON parsing in backup tests.

## Next step

1. Connect the Galaxy S24 FE (USB debugging authorised), confirm with `adb devices -l`.
2. `adb install -r app\build\outputs\apk\debug\app-debug.apk`; launch `com.amarpomo.app`.
3. Smoke-test: theme toggle, Start/Pause/Resume, End (≥1 s → snackbar + Today card; <1 s → discarded),
   Reset (clears, no save), Stats periods / nav / chart, Export data + Import data round-trip, rotation.
   Watch `adb logcat --pid=$(adb shell pidof -s com.amarpomo.app)` for `UnsatisfiedLinkError`,
   `RenderEffect`/shader failures or crashes; record results here.
