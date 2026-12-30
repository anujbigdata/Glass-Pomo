# Changelog

All notable changes to **Glass Pomo** will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [0.1.1] - 2026-12-30

### Changed
- **Dynamic Inter Typography (SIL OFL 1.1)**: Switched app, Material3, LiquidDroid, and widget typography to **Inter** fetched dynamically via Android Downloadable Fonts (`com.google.android.gms.fonts`), removing all bundled font binaries from the APK.
- **Home Screen Widget & Service**: Added non-blocking `WidgetInterTextRenderer` (`FontsContractCompat.requestFont`) with tabular numerals (`tnum, case`), system sans-serif fallback, and `preloaded_fonts` manifest prefetching.
- **Versioning**: Bumped release version to `0.1.1` (`versionCode = 2`).

## [0.1.0] - 2026-12-30

### Added
- **Stopwatch**: Drift-free monotonic stopwatch (`HH:MM:SS`) with `Start`, `Pause`, `Resume`, `Reset`, and `End` actions; runs of 1 second or longer are persisted to Room.
- **Sessions Sheet**: Quick-access bottom sheet from the Stopwatch tab displaying today's summary and saved sessions.
- **Foreground Service & Home Screen Widget**: Live ongoing notification (`StopwatchService`) and an interactive Clear Liquid Glass home screen widget (`StopwatchWidgetProvider`) rendered with dynamically fetched **Inter** bitmaps (`tnum, case`).
- **Stats & Insights**: Daily, Weekly, Monthly, Yearly, and All-Time analytics with interactive bar chart bucket inspection, average/longest KPI cards, yearly activity heatmap, and long-press session duration editing/deletion with 5-second undo.
- **JSON Backup (v2)**: Export and import full session history, profile name, and theme/glass preferences via Storage Access Framework (`glasspomo-backup` v2, backwards-compatible with v1 backups).
- **Liquid Glass & Themes**: Vendored LiquidDroid / Glasmio UI shell with `CarouselTabHost` transitions, `LiquidDock`, 11 themes (`Aurora`, `Obsidian`, `Moonwalker`, `Terminal`, `Ember`, `Volt`, `Citrus`, `Sunset`, `Lagoon`, `Iris`, `Cobalt`), Light/Dark/System modes, and live `Liquid Glass`, `Better Performance`, `Progressive Blur`, and `Diffusion` controls.
- **Onboarding**: First-launch `WelcomeScreen` with animated neon-aurora backdrop and persistent local profile name.

### Build & Packaging
- Set initial release version to `0.1.0` (`versionCode = 1`) targeting `arm64-v8a` on Android 12+ (`minSdk = 31`, `compileSdk = 37` minor 2).
- **Typography**: Uses **Inter** (SIL Open Font License 1.1) fetched dynamically at runtime via Android Downloadable Fonts (`com.google.android.gms.fonts`) with zero font files bundled in the APK.
- Enabled R8 minification and resource shrinking for release builds.
