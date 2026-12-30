# Glass Pomo

**Glass Pomo** (`com.glasspomo.app`) is a native Android stopwatch and session-tracking application built with Kotlin, Jetpack Compose, MVI, and a vendored LiquidDroid / Glasmio liquid-glass design system.

## Features

- **Monotonic Stopwatch**: Drift-free elapsed time (`HH:MM:SS`) backed by `SystemClock.elapsedRealtime()` and DataStore persistence across process restarts and device reboots.
- **Session Persistence & Quick Sheet**: Completed runs (`>= 1s`) are saved to Room on `End` and surfaced in a 60%-height `Sessions` bottom sheet as well as the Stats dashboard.
- **Background Notification & Home Widget**: `StopwatchService` maintains a silent foreground timer notification while running, and `StopwatchWidgetProvider` provides a Clear Liquid Glass home screen widget with one-tap `Start` / `Pause` / `Resume`.
- **Statistics & Heatmap**: Daily, Weekly, Monthly, Yearly, and All-Time aggregations with interactive bar charts, average/longest session metrics, a yearly activity heatmap, and long-press session editing/deletion with undo.
- **Backup & Restore**: Versioned JSON export/import (`glasspomo-backup` v2, compatible with legacy v1) for sessions, profile name, and theme/glass preferences.
- **Themes & Liquid Glass Controls**: 11 color themes (`Aurora`, `Obsidian`, `Moonwalker`, `Terminal`, `Ember`, `Volt`, `Citrus`, `Sunset`, `Lagoon`, `Iris`, `Cobalt`), Light/Dark/System appearance, `Liquid Glass`, `Better Performance for Glass`, `Progressive Blur`, and a live `Diffusion` slider.
- **First-Run Onboarding**: Local profile name setup on `WelcomeScreen` with an animated deep-blue/purple/orange aurora backdrop.

## Architecture

Glass Pomo follows a multi-module Clean Architecture + MVI structure with Koin DI and Gradle convention plugins (`build-logic/convention`):

| Layer / Module | Responsibility |
| --- | --- |
| `:app` | Application entry point, Koin graph, `CarouselTabHost` shell, `WelcomeScreen`, `SettingsScreen`, `StopwatchService`, `StopwatchWidgetProvider` |
| `:core:domain` | Pure Kotlin domain models, `TimeSource`, datasource contracts, `Result`/`DataError`, `ObserveStatsUseCase`, `SaveSessionUseCase`, `StatsCalculator` |
| `:core:database` | Room database (`GlassPomoDatabase`), `SessionEntity`, `SessionDao`, exported schemas |
| `:core:data` | `DataStoreSettingsDataSource`, `RoomSessionDataSource`, `AndroidTimeSource` |
| `:core:presentation` | `UiText`, `ObserveAsEvents`, `TimeFormat`, error mappers |
| `:core:design-system` | 11 `GlassPalette` themes, `AmbientBackground`, downloadable **Inter** (SIL OFL 1.1) typography, LiquidDroid/Glasmio integration |
| `:feature:stopwatch:*` | `domain`, `data`, and `presentation` for live stopwatch state machine and UI |
| `:feature:stats:*` | `domain`, `data`, and `presentation` for period stats, chart/heatmap UI, and SAF JSON backup |
| `vendor/liquiddroid` | Local Maven artifacts (`dev.liquiddroid`, `io.github.neoruaa.glasmio`) and attribution/license notices |

## Requirements

- **Android**: Android 12+ (`minSdk = 31`, `targetSdk = 37`, `arm64-v8a`)
- **Tooling**: JDK 17+ (built with JDK 25), Android SDK (`platforms/android-37.2`, `build-tools/37.0.0`), Gradle wrapper (`9.9.4`)

## Build & Test

Run from the repository root in PowerShell:

```powershell
# Run all unit tests
.\gradlew.bat testDebugUnitTest :core:domain:test :feature:stopwatch:domain:test :feature:stats:domain:test

# Build debug APK
.\gradlew.bat :app:assembleDebug

# Build minified release APK (unsigned unless a signing config is provided)
.\gradlew.bat :app:assembleRelease
```

Release builds output to `app\build\outputs\apk\release\` with R8 code shrinking and resource shrinking enabled.

## Licensing & Notices

- Vendored LiquidDroid / Glasmio libraries and third-party license notices are located in `vendor/liquiddroid/` and `third_party/LICENSE-APACHE-2.0.txt`.
- App and widget typography use **Inter** (licensed under the **SIL Open Font License 1.1**), fetched dynamically at runtime via Android Downloadable Fonts (`com.google.android.gms.fonts`) with no bundled font binaries in the APK/AAB (falling back to the system sans-serif font when offline before initial cache).
