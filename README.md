# Glass Pomo

Glass Pomo is an Android stopwatch and session tracker built with Kotlin and Jetpack Compose. Its
navigation shell and glass controls use LiquidDroid, vendored locally under `vendor/liquiddroid`.
The vendored directory includes the library artifacts, source revision, and license notices.

## Features

- Stopwatch with start, pause, resume, reset, and end actions. Live state survives process restarts.
- Session history and period-based statistics, with JSON import and export from the Stats screen.
- A first-launch welcome screen that saves the user's name on the device.
- A three-item LiquidDroid dock for Stopwatch, Stats, and Settings. Theme and glass controls live
  on the Settings destination.
- Aurora and Obsidian themes, with system, light, and dark appearance settings.

## Project structure

- `app`: app setup, navigation shell, and theme/menu state.
- `core/domain`, `core/data`, `core/database`, `core/presentation`, and `core/design-system`:
  shared models, persistence, presentation helpers, and LiquidDroid theme integration.
- `feature/stopwatch` and `feature/stats`: feature-specific domain, data, and presentation code.
- `vendor/liquiddroid`: the local LiquidDroid/Glasmio artifacts and their attribution files.

## Build

Run from this directory in PowerShell:

```powershell
.\gradlew.bat :app:assembleDebug
```

The debug APK is written to `app\build\outputs\apk\debug\app-debug.apk`.
