# Glass Pomo progress

## Latest change (2026-12-30, Release v0.1.1)

- **Versioning (`app/build.gradle.kts`, `CHANGELOG.md`)**: Bumped to `versionName = "0.1.1"` (`versionCode = 2`) and added `[0.1.1]` changelog entry for dynamically fetched **Inter** (SIL OFL 1.1) typography via Android Downloadable Fonts (`com.google.android.gms.fonts`).
- **Verification & Build**:
  - Verified **11** JUnit5 test suites (**82** tests passed, `0` failed, `0` errors, `0` skipped), `:app:lintVitalRelease`, and `:app:assembleRelease` (`BUILD SUCCESSFUL`).
  - Aligned (`zipalign -f -p 4`) and signed (`apksigner`, v3 scheme) `app/build/outputs/apk/release/GlassPomo-v0.1.1-arm64-v8a-release.apk` (`6,076,798` bytes, `0` bundled `.ttf`/`.otf` files, SHA-256 `19518598c53d688a597a254eafb4451836eaa19aa5484b8444225b98402a3fb8`, signed with local debug cert for sideloading; not run on a physical device in this session).
- **Next step**: Tag `v0.1.1` and publish GitHub Release `Glass Pomo v0.1.1` with `GlassPomo-v0.1.1-arm64-v8a-release.apk`.

## Previous change (2026-12-30, Replace SF Pro with dynamically fetched Inter font via Downloadable Fonts)

- **Removed proprietary font assets**: Deleted `core/design-system/src/main/res/font/sf_pro.ttf`, `sf_pro_medium.xml`, `sf_pro_regular.xml`, and `WidgetSfProTextRenderer.kt` so zero font binaries are bundled in the APK.
- **Dynamic Inter (SIL OFL 1.1) via Android Downloadable Fonts**:
  - Added `androidx.compose.ui:ui-text-google-fonts` (`libs.versions.toml`, `core/design-system/build.gradle.kts`), Google Fonts provider certificates (`core/design-system/src/main/res/values/font_certs.xml`), preloaded font declarations (`preloaded_fonts.xml` + `AndroidManifest.xml`), and XML downloadable descriptors (`inter_regular.xml`, `inter_medium.xml`, `inter_semibold.xml`).
  - Replaced `SfProTextFontFamily` / `SfProDisplayFontFamily` with `InterFontFamily` (`GoogleFont("Inter")` weights `100..900`) across `Typography.kt`, `Theme.kt`, `SettingsScreen.kt`, `WelcomeScreen.kt`, and `StopwatchScreen.kt`.
  - Replaced `WidgetSfProTextRenderer` with `WidgetInterTextRenderer` using `FontsContractCompat.requestFont` (`name=Inter&weight=500` / `weight=600` with `tnum, case` tabular numerals and system sans-serif fallback) and updated `widget_stopwatch_preview.xml` (`@font/inter_medium`).
- **Documentation**: Updated `README.md` and `CHANGELOG.md` to document **Inter** (SIL OFL 1.1) via Android Downloadable Fonts.
- **Verification & Build**:
  - Verified **11** JUnit5 test suites (**82** tests passed, `0` failed, `0` errors, `0` skipped), `:app:lintVitalRelease`, and `:app:assembleRelease` (`BUILD SUCCESSFUL`).
  - Aligned (`zipalign -f -p 4`) and signed (`apksigner`, v3 scheme) `app/build/outputs/apk/release/GlassPomo-v0.1.0-arm64-v8a-release.apk` (`6,076,798` bytes, `0` bundled `.ttf`/`.otf` files, SHA-256 `bbfa62fb6e654742347b2d2e689ad2c061e885dcec0d3ebb7e0608781155c355`, signed with local debug cert for sideloading; not run on a physical device in this session).
- **Next step**: Optionally commit/push the downloadable Inter font changes and publish/update the GitHub Release or build a Play Store `.aab` once an upload keystore is configured.

## Previous change (2026-12-30, Release v0.1.0 preparation & documentation)

- **Versioning (`app/build.gradle.kts`)**: Set `versionName = "0.1.0"` and `versionCode = 1` for the initial public pre-1.0 release.
- **Documentation (`CHANGELOG.md`, `README.md`)**: Created `CHANGELOG.md` (Keep a Changelog 1.1.0 / SemVer 2.0.0) for `[0.1.0] - 2026-12-30` and updated `README.md` with the current LiquidDroid multi-module architecture, feature summary, build/test commands, and licensing notices.
- **Release APK & Verification**:
  - Verified all **11** JUnit5 test suites (**82** tests passed, `0` failed, `0` errors, `0` skipped), `:app:lintVitalRelease`, and `:app:assembleRelease` (`BUILD SUCCESSFUL`).
  - Aligned (`zipalign -f -p 4`) and signed (`apksigner`, v3 scheme) `app/build/outputs/apk/release/GlassPomo-v0.1.0-arm64-v8a-release.apk` (`6,199,519` bytes, SHA-256 `22D8C2E88291AE6BEC46447F1F23D6D50D3C3AEA106B0456DF3D12DAEBFEAABF`, signed with local debug cert for sideloading; not run on a device in this session).
- **Next step**: Commit/push release changes, create GitHub Release `v0.1.0` (`Glass Pomo v0.1.0`), and upload `GlassPomo-v0.1.0-arm64-v8a-release.apk` once GitHub CLI / GitHub plugin access is connected.

## Previous change (2026-12-29, Stopwatch button positioning & 60%-height edge-padded Sessions sheet)

- **Stopwatch action button positioning (`StopwatchScreen.kt`)**:
  - Updated `StopwatchContent` vertical spacing (`weight(0.98f)` above `00:00:00`, `28.dp` before `TodayChip`, `weight(1.04f)` before the `Reset`/`Start` button row, and `weight(0.16f)` below) so the `00:00:00` readout and `TODAY` pill remain in place while `Reset` and `Start` move down into the lower band cleanly above the bottom dock (`bounds=[79,1732][327,1980]` and `[753,1732][1001,1980]` on 1080×2340).
- **60%-height `Sessions` bottom sheet with 5% horizontal edge padding (`StopwatchScreen.kt`)**:
  - Updated `SessionsSheet` to size dynamically via `LocalWindowInfo.current.containerSize` (with `LocalConfiguration` fallback) and `WindowInsets.navigationBars`: configures `rememberLiquidSheetState(skipPartiallyExpanded = false, initialValue = GlassSheetValue.Medium, mediumHeight = ...)` at ~60% screen height (`(screenHeightDp * 0.60f - navBarBottomDp).coerceAtLeast(180.dp)`) with `prefersScrollingExpandsWhenScrolledToEdge = false`, and passes `Modifier.padding(horizontal = screenWidthDp * 0.05f)` to `LiquidSheet` so the glass sheet renders centered at 90% width with 5% empty margin on both left and right screen edges.
- **Verification & release APK**:
  - Ran all 11 unit test suites (`82` tests passed, `0` failed, `0` errors, `0` skipped), `:app:lintVitalRelease`, and `:app:assembleRelease` (`BUILD SUCCESSFUL`).
  - Aligned and signed `app/build/outputs/apk/release/app-release-local.apk` (`6,199,519` bytes), installed onto connected Samsung Galaxy S24 FE (`SM_S721B`, `RZCY512KZQW`), and verified Stopwatch button bounds, ~60% `Sessions` sheet height (`Sheet grabber` at `y = 972..1026`), 5% left/right edge margins (`Sessions` title at `x = 128`, `Dec 29` right edge at `x = 920`), and empty crash log.

## Previous change (2026-12-29, Transition optimization, SF Pro font subsetting, Welcome & Liquid Glass widget redesign)

- **Minimum-size SF Pro subsetting (`core/design-system/src/main/res/font/sf_pro.ttf`)**:
  - Audited why the release APK grew from `6.00 MB` to `9.21 MB` (`9,213,833` bytes): the unsubsetted Apple `SF-Pro.ttf` (`14,826` glyphs, `6,110,460` bytes raw / `3,191,138` bytes compressed in `res/uC.ttf`) added `~3.21 MB` on top of the baseline `classes.dex` (`4.66 MB`), Glasmio SF Symbols atlas `0.sfc` (`868 KB`), `resources.arsc` (`172 KB`), and native `arm64-v8a` libs (`134 KB`).
  - Subsetted `sf_pro.ttf` via `fonttools.subset` to `579` glyphs covering ASCII + Latin Extended-A/B + typography punctuation/arrows/minus (`U+0020-007E, U+00A0-024F, U+2010-2027, U+2030-2044, U+2190-2194, U+2212`) with `kern, liga, calt, tnum, case` features and full `fvar`/`gvar` variable `opsz` (`17..28`) + `wght` (`1..1000`) axes (`244,260` bytes raw / `124,065` bytes compressed, cutting **3.01 MB** off the final signed APK).
- **Welcome / Login UI redesign (`app/src/main/java/com/glasspomo/app/app/WelcomeScreen.kt`)**:
  - Rebuilt the first-run welcome screen with an animated deep bluish aurora canvas (`#020715`, `#061B44`, `#0A2A6A`) layered with deep purple (`#7C3AED`, `#A855F7`) and warm orange (`#FF5E1A`, `#FF9248`) neon glows, frosted liquid-glass name input box (`LiquidPane` with `GlassRecipe.RegularLarge` + specular rim), glossy frosted liquid-glass `Continue` capsule pill, and SF Pro typography.
- **Screen-switching smoothness (`CarouselTabHost.kt`, `SettingsScreen.kt`, `GlassPomoRoot.kt`, `StopwatchScreen.kt`)**:
  - Removed the temporary un-R8ed debug build installed during preview testing and deployed the signed R8 release APK.
  - Gated `SettingsScreen`'s full-screen `settingsPageBackdrop` `.glassBackdropSource` / `.trackBackdropPosition` offscreen capture behind `expandedPopup != null || showClearDialog` (`needsPopupBackdrop`) and memoized `popupGlassSettings` and `onAction`.
  - Changed `CarouselTabHost` content lambdas from `(key, active)` to `(key)` with `isActiveProvider = { selectedTab == AppTab.STOPWATCH }` + `snapshotFlow` in `StopwatchRoot` so tabs do not recompose during tab switches, and changed warmup `LaunchedEffect(prepare)` so it runs once instead of cancelling/restarting per tap.
- **Home screen widget redesign (`widget_stopwatch.xml`, `widget_stopwatch_preview.xml`, `WidgetSfProTextRenderer.kt`, `StopwatchWidgetProvider.kt`, `stopwatch_widget_info.xml`, `strings.xml`, `res/drawable*/widget_*`)**:
  - Removed the `"Ready"` / status text view and replaced opaque/blue-tinted shapes with 100% achromatic **Clear Liquid Glass** (`R = G = B`, zero blue/purple wash) card and Capsule button 9-patch textures (`widget_glass_card.9.png`, `widget_glass_button_idle.9.png`, `widget_glass_button_running.9.png`) featuring opposing top-left & bottom-right white Fresnel rim highlights, perimeter meniscus depth, and crystal-clear interior transparency so the wallpaper shows through cleanly.
  - Added `WidgetSfProTextRenderer` to render genuine bundled Apple `SF Pro` (`R.font.sf_pro` with `'wght' 500, 'opsz' 28` + `tnum, case` for the timer and `'wght' 600, 'opsz' 17` for `Start` / `Pause` / `Resume`) into crisp `ImageView` bitmaps so launcher hosts cannot fall back to system fonts, paired with cutout circle Play/Pause icons (`ic_widget_play.xml`, `ic_widget_pause.xml`).
  - Added `onAppWidgetOptionsChanged` refresh handling and `widget_stopwatch_preview.xml` for Android 12+ widget picker previews.
- **Verification**: All **82 / 82** unit tests across all modules, `:app:lintVitalRelease`, `:app:assembleRelease`, and `apksigner verify` (v3) passed cleanly (`app-release-local.apk` = **6,195,423 bytes** / **6.20 MB**). Verified live on Galaxy S24 FE (`SM_S721B`, `RZCY512KZQW`) across idle (`00:00:00` + Clear `▶ Start`), running (`00:00:03` + Clear `⏸ Pause`), and paused (`00:00:04` + Clear `▶ Resume`) states with zero `Glass Pomo` crashes.

## Previous change (2026-12-29, Replace app & LiquidDroid typography with Apple SF Pro)

- **Bundled variable SF Pro (`core/design-system/src/main/res/font/sf_pro.ttf`)**: Added Apple's `SF-Pro.ttf` variable TrueType font (6.11 MB raw / ~3.18 MB compressed, supporting variable weights `wght` `1..1000`, optical sizing `opsz` `17..28`, plus `tnum` & `case` OpenType features) along with `sf_pro_regular.xml` (`wght=400, opsz=17`) and `sf_pro_medium.xml` (`wght=500, opsz=28`).
- **Compose Material3 & LiquidDroid/Glasmio typography (`Typography.kt`, `Theme.kt`)**:
  - Defined `SfProTextFontFamily` (`opsz = 17f`) and `SfProDisplayFontFamily` (`opsz = 28f`) mapping all 9 font weights (`Thin` through `Black`) via `FontVariation.Settings`.
  - Updated `GlassPomoTypography` (`SfProDisplayFontFamily` with `tnum, case` on `display*`/`headline*`; `SfProTextFontFamily` on `title*`/`body*`/`label*`).
  - Wrapped `LiquidDroidApp` inside `LiquidGlassTheme(settings = effectiveSettings, font = SfProTextFontFamily)` in `Theme.kt` so `LiquidDock`, `LiquidSegments`, `LiquidButton`, `LiquidSlider`, `LiquidMenu`, `LiquidAlert`, and `DiffusionSettingsCard` inherit SF Pro cleanly.
- **Standalone style & widget updates (`StopwatchScreen.kt`, `SettingsScreen.kt`, `StatsScreen.kt`, `widget_stopwatch.xml`)**:
  - Switched `TimerDisplayStyle` to `SfProDisplayFontFamily` with `"tnum, case"` (centered colons, fixed-width digits), `SettingsRowTextStyle` to `SfProTextFontFamily`, and `widget_stopwatch.xml` views to `@font/sf_pro_regular` / `@font/sf_pro_medium`.
  - Refined `StatsScreen` `RangeNavigator` date-range sizing (`14.sp`, `-0.3.sp` tracking) after on-device visual inspection caught truncation on year-spanning weeks (`Dec 28, 2026 – Jan 3, 2027`).
- **Verification**: All **82 / 82** unit tests passed, `:app:lintVitalRelease` and `:app:assembleRelease` succeeded, `apksigner verify` passed (v3), and `app-release-local.apk` (9,213,833 bytes, SHA-256 `2FFB5FCA02D168DCE14BB0DF46473043C346432DB9A41080A162510ACB05B268`) was installed and visually verified via screenshots across Stopwatch, Stats, and Settings on `SM_S721B` (`RZCY512KZQW`) with zero crashes.
- **License note**: Apple's SF Pro font license restricts distribution to Apple platforms/design mockups; swap to an SIL-licensed typeface (such as Inter) before public Play Store distribution.

## Previous change (2026-12-29, Telegram-style horizontal carousel tab transitions & 120Hz optimization)

- **Root cause (`LiquidTabHost` crossfade overlap + cold DisplayList stall)**: `LiquidTabHost` rendered `current` and `previous` stacked at `(0, 0)` while fading `alpha` (`0f -> 1f`) over `~350–450 ms`, producing double-text/glass crossover and overlapping full-screen render passes while leaving unvisited tabs' DisplayLists/shaders unrecorded (`75.04 ms` first frame / `35.43 ms` `draw_to_sync` on `Stopwatch -> Stats`).
- **Carousel implementation (`CarouselTabHost.kt`, `GlassPomoRoot.kt`, `StopwatchScreen.kt`, `SettingsScreen.kt`)**:
  - Replaced `LiquidTabHost` with `CarouselTabHost` using ordered left-to-right slide directions (`Stopwatch` -> `Stats` -> `Settings`), opaque (`alpha = 1f`) side-by-side layout, and Telegram's quintic ease-out curve (`260 ms`, `CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)`) read strictly inside `placeWithLayer { translationX = ... }` for zero-recomposition, zero-relayout animation frames, plus exact-pixel mid-flight reversal.
  - Added 1-frame near-zero-alpha (`0.004f`) idle warmup for prepared tabs before unplacing, stabilized page gate modifiers (`carouselPageGate`) and static Settings backdrop modifiers, separated `StopwatchRoot` active-tab visibility updates from `LifecycleEventObserver` registration, and added `WindowInsets.statusBars.union(WindowInsets.displayCutout)` into `AppShell` `topPadding` so `Stats` and `Settings` titles clear the status bar cleanly.
- **Verification**:
  - **82 / 82** unit tests passed (including 5 new transition state tests in `CarouselTabHostTest`), `:app:assembleRelease` succeeded, and `app-release-local.apk` (`apksigner` v3 verified) was installed directly onto the connected Samsung Galaxy S24 FE (`SM_S721B`, serial `RZCY512KZQW`).
  - **120 Hz `gfxinfo framestats` (`tab_switch.py`)** on `SM_S721B`: cold `Stopwatch -> Stats` first frame dropped **`75.04 ms -> 33.44 ms`** (`draw_to_sync` `35.43 ms -> 5.34 ms`); cold `Stats -> Settings` dropped **`50.05 ms -> 33.28 ms`** (`gpu` `26.61 ms -> 4.46 ms`); median first-frame latency improved **`41.73 ms -> 33.36 ms`**, with **0 over-budget intervals** (`8.65–8.90 ms` max gap, locked 120 Hz) across `Settings -> Stats`, `Stopwatch -> Settings`, and `Settings -> Stopwatch`. Visual screen recording confirmed zero crossover and proper status-bar clearance.

## Previous change (2026-12-29, Fix startup Koin ViewModel crash & verify on Galaxy S24 FE)

- **Root cause (`StopwatchPresentationModule.kt`)**: Adding `defaultDispatcher: CoroutineDispatcher = Dispatchers.Default` to `StopwatchViewModel` caused `viewModelOf(::StopwatchViewModel)` to attempt Koin resolution for `CoroutineDispatcher` at runtime (`NoDefinitionFoundException` in the release build on first screen measure).
- **Fix**: Switched `stopwatchPresentationModule` in `StopwatchPresentationModule.kt` to explicit `viewModel { StopwatchViewModel(dataSource = get(), sessionDataSource = get(), timeSource = get(), saveSession = get(), observeStats = get(), background = get()) }` so `defaultDispatcher` uses its Kotlin default, matching `StatsPresentationModule.kt`, `CoreDataModule.kt`, and `StatsDataModule.kt`.
- **Prevention (`KoinModulesTest.kt`)**: Added an `:app` unit test loading all 7 production Koin modules (`coreDatabaseModule`, `coreDataModule`, `stopwatchDataModule`, `stopwatchPresentationModule`, `statsDataModule`, `statsPresentationModule`, `appPresentationModule`) with domain boundary overrides and instantiating every UseCase and ViewModel (`AppShellViewModel`, `StopwatchViewModel`, `StatsViewModel`).
- **Verification**: All unit test suites (`77 / 77` passed, `0` failed, `0` skipped), `:app:lintVitalRelease`, `:app:assembleDebug`, and `:app:assembleRelease` succeeded (`apksigner` v3 verified). Installed `app-release-local.apk` directly onto the connected Samsung Galaxy S24 FE (`SM_S721B`, serial `RZCY512KZQW`) and verified cold launch (`171ms`), running stopwatch + ongoing notification, session save (`End`) and deletion via `SessionEditorDialog`, all Stats period tabs, Settings Diffusion slider + `Default`, and zero crashes in `logcat -b crash`.

## Previous change (2026-12-29, Full codebase audit, PL-Coding compliance, bug fixes & APK size optimization)

- **APK size optimization (~23.6 MB -> ~6.0 MB release)**: Excluded unused native Rust/Rune renderer `libliquiddroid_glass.so` (37.6 MB uncompressed / 17.8 MB compressed) in `app/build.gradle.kts` after verifying via vendor AAR bytecode inspection that `dev.liquiddroid:compose` and `io.github.neoruaa.glasmio:*` never load it. Removed dead `.cxx` CMake build cache (`core/design-system/.cxx`), legacy database schemas (`AmarPomoDatabase`, `OpenPomoDatabase`), unused launcher vector/source PNG resources, unused strings, and unused Gradle dependencies/plugins (`core:presentation` Koin plugin, `core:design-system` `activity-compose`).
- **Stopwatch reliability & performance (`StopwatchViewModel`, `StopwatchScreen`, `DataStoreActiveStopwatchDataSource`)**:
  - Fixed data loss bug in `StopwatchViewModel.end()` where state & DataStore were wiped to `Idle` before `saveSession` succeeded; now pauses while saving and preserves accumulated time if DB persistence fails.
  - Replaced 62.5 Hz (16 ms) main-thread ticker loop with second-aligned updates (`<= 1 Hz` only when the displayed second changes) and paused the UI ticker when the Stopwatch tab is inactive or backgrounded (`setUiVisible`).
  - Moved session list UI mapping off the main thread onto `Dispatchers.Default`; fixed atomic `DataStore.edit` sanitization in `DataStoreActiveStopwatchDataSource.load()`.
  - Fixed `SessionsSheet` content insets consistency; replaced `@Composable Modifier.liquidBounce()` with a non-composable `LiquidBounceContainer` without `mutableStateOf<Job?>`; removed unused `latestSessionDurationFormatted`.
- **Stats & backup fixes (`StatsViewModel`, `StatsUiModels`, `StatsBarChart`, `StatsScreen`, `SessionBackupUseCase`, `ContentResolverBackupDataSource`)**:
  - Switched `StatsViewModel.state` from `SharingStarted.Eagerly` to `WhileSubscribed(5_000L)`, added in-flight mutation guards to `clearAllHistory()` and `undoLastAction()`, and kept `endedAtEpochMs` intact on `SessionUi.toDomain()`.
  - Moved yearly heatmap grouping/intensity math out of `StatsScreen` into `StatsUiModels` mapped on `Dispatchers.Default`, and hoisted `Path()` out of `StatsBarChart`'s per-frame draw loop.
  - Moved JSON encode/decode onto `Dispatchers.Default` in `SessionBackupUseCase`, removed CRUD pass-through methods from backup use case into `StatsViewModel` -> `SessionLocalDataSource`, and added cooperative cancellation + capacity pre-sizing in `ContentResolverBackupDataSource`.
- **Shell, Settings, Service, Widget & Core fixes**:
  - Fixed `GlassPomoRoot` throwing away `LiquidScaffold` `PaddingValues` (which caused snackbars/undo banners and bottom list items to overlap `LiquidDock`) and switched tab switching to `LiquidTabHost` (preserving scroll state & removing duplicate `statusBarsPadding()`).
  - Fixed `SettingsScreen` Diffusion card so the `Default` preview button uses `LiquidWallpaperLayer` + `LiquidGlassTheme` with live drag diffusion and `LiquidSlider` samples `rememberCanvasBackdrop(colors.card)`, fixed `"Collection name"` -> `"Edit name"`, and migrated `WelcomeScreen` `BasicTextField` to `TextFieldState` + `InputTransformation.maxLengthTrim`.
  - Added `android.permission.VIBRATE` to `AndroidManifest.xml` for LiquidDroid `strongHaptics`; aligned `StopwatchService` loop to whole-second boundaries with a cached `PendingIntent`; added `withTimeoutOrNull(8_000L)` in `StopwatchWidgetProvider`.
  - Removed dead `DataError.Network` and dangerous default no-op implementations on domain `DataSource` interfaces; fixed `UiText.StringResource` `equals`/`hashCode`, `ObserveStatsUseCase` dynamic `ZoneId`, `StatsCalculator` `ShortDateFormatter` reuse, and `formatSessionTimeRange` multi-day `(+N)` span.
- **Validation**: Ran all 9 unit test suites (`76` tests passed, `0` failed, `0` skipped), `:app:lintVitalRelease`, `:app:assembleDebug`, and `:app:assembleRelease`. Verified and signed release APK (`app/build/outputs/apk/release/app-release-local.apk`). Not verified on a physical device in this session.
- **Next step**: Install `app/build/outputs/apk/release/app-release-local.apk` on smartphone and manually verify Stopwatch, Stats, Settings Diffusion live preview, Backup export/import, Notification, and Widget.

## Previous change (2026-12-28, Glass Pomo rebrand and launcher logo)

- Rebranded the app to **Glass Pomo**: app label, `com.glasspomo.app` application ID and namespace, all module namespaces, convention plugin/group IDs, source package declarations/imports/directories, app-owned classes, resource theme, README, and agent docs. New backups export `glasspomo-backup`; imports continue to accept legacy backup formats.
- Gradle's internal root project name is `GlassPomo`; typed project accessors do not permit spaces in the root project name.
- Added the provided `check.png` as the launcher logo. The original is at `app/src/main/res/drawable-nodpi/glasspomo_logo_source.png`; the adaptive icon uses a centered safe-area foreground and black background.
- Ran all module unit-test tasks and built from the renamed project path: all tests passed; `:app:assembleDebug` and `:app:assembleRelease` succeeded. APK identity verified as package `com.glasspomo.app`, label `Glass Pomo`; debug APK signature verifies. No device verification was run. Debug APK: 35,271,326 bytes, SHA-256 `F78B753E79876CC61FACD4A81E7D2B8A5F27B783F71FA69E7364B2AC5AF1AFD1`. Release output is unsigned: 23,643,581 bytes, SHA-256 `3052BD443F20E22CB10423FA3DA5526C54B189606D62A565C6CB3B9BC129F89D`.
- Renamed the project directory to `C:\Users\anuj\Documents\Default Project\Glass Pomo`; the final build and tests passed from this location.
- Package ID changes create a separate Android app install; existing private app data won't migrate automatically. Export/import the old backup to carry sessions and settings across.
- Files changed: app and module package trees, Gradle/plugin configuration, docs, app theme/strings/manifest, launcher icon resources, backup format compatibility, and tests.
- Next step: optionally install the debug APK and visually check the Glass Pomo launcher icon on the phone.

## Previous change (2026-12-28, remove bottom-size/floating timer, release size and transitions)

- Removed the Bottom bar size card and its state, action, DataStore keys, and backup fields. The dock stays expanded and centered.
- Removed the floating timer setting, overlay controller and Compose overlay file, foreground tracking, overlay permission, and obsolete strings. `StopwatchService` continues to run the notification and update the home screen widget. Old backup JSON remains readable because the decoder ignores unknown fields.
- Replaced the two-stage moving screen slide with a short one-page opacity handoff (55 ms fade down to 90%, then 90 ms fade in). This avoids translating the full glass page and its backdrop consumers during navigation.
- APK size root cause: the 50 MB artifact is `app-debug.apk`. A debuggable Android build skips R8 even when `isMinifyEnabled` is set; its `classes.dex` is 15.17 MB versus 4.48 MB in release. The LiquidDroid glass native engine remains the largest required payload at 17.80 MB compressed.
- Rebuilt `:app:assembleRelease` and ran the project unit-test tasks: 74 tests passed, 0 failures. The signed local release APK is `app/build/outputs/apk/release/app-release-local.apk` (23,652,316 bytes / 23.65 MB, SHA-256 `A0BBC711CC30D030D988441D2266E82CFFB1918A8517B77BCC5EA08A3F7D8B65`); `apksigner verify` and `zipalign` passed. No physical-device visual check was run during this rebuild.
- Files changed: `SettingsScreen.kt`, `GlassPomoRoot.kt`, `AppShellViewModel.kt`, `MainActivity.kt`, `StopwatchService.kt`, `AndroidManifest.xml`, `strings.xml`, settings model/data/backup paths, related test fakes, and removed `FloatingTimerOverlay.kt` + `AppForegroundState.kt`.
- Next step: optionally install the optimized release APK for an on-device transition check.

## Latest change (2026-12-28, restored tab motion and RenderThread crash fix)

- Restored a clear directional screen transition: the outgoing page slides away, the next page enters with a spring settle, and both stages fade slightly. The transition uses a 14% page-width offset; animation state is read during placement/layer updates to avoid recomposing the screen each frame.
- The connected Galaxy S24 FE log showed the crash as a native `SIGSEGV` on Android's `RenderThread`, with a stack overflow from repeated `RenderNode::prepareTreeImpl` / `SkiaDisplayList::prepareListAndChildren` calls. Navigation still composes one glass-heavy page at a time. The full-page Settings `LiquidGlassHost` was removed; its diffusion preview also no longer nests another host.
- Kept the separate service lifecycle fix: `FloatingTimerOverlayController` is created in `StopwatchService.onCreate()` after Android attaches the service Context. This was a real ordering hazard, though not the observed RenderThread SIGSEGV.
- Device checks on the optimized release: cold launch; repeated Stopwatch, Stats, and Settings switches with the restored animation; and Start -> Reset. The app process stayed alive and the crash buffer remained empty. A short Start -> End check also stayed alive and did not add a history record.
- Validation: `:app:assembleDebug` and `:app:assembleRelease` succeeded; the updated APK passed `apksigner verify --verbose` and installed on the connected phone.
- APK: `app/build/outputs/apk/release/app-release-local.apk` (23,635,932 bytes, SHA-256 `ADFFAD28228D407DD5883633C02225E24D0A3F5C114875B2FE6845A3733C5D8B`). It is signed with the local Android debug certificate for sideloading.

## Previous change (2026-12-28, Diffusion slider, nav size slider, floating timer overlay)

- **Diffusion**: Settings card like LiquidDroid's Diffusion card (preview banner with centered `Default` glass button, `Diffusion <n>%` row, `LiquidSlider` with Clear/Default/Tinted ticks, hint text). Controls glass diffusion of app/bottom nav bar; enabled only when Liquid Glass is on. Preview is local to the card; `Default` commits 0.5f. Persisted via `GlassPreferences.glassDiffusion` / DataStore key `glass_diffusion`, clamped 0..1.
- **Nav size slider**: Settings card with Expanded/Compact value row and `LiquidSlider` driving `LiquidDock(compactProgress=...)` live while dragging, committing on release. Hardcoded minimum-width floor at `1f` (Compact, three 44dp `CompactBottomControlSize` controls). Nav preview lifted to `AppShell` state and cleared on commit/expand.
- **Floating timer**: `SYSTEM_ALERT_WINDOW` permission + `TYPE_APPLICATION_OVERLAY` ComposeView hosted by `StopwatchService`. Shows expanded card (purple timer icon, `mm:ss.cc` elapsed, "Stopwatch running" subtitle, `Reset`/`End` row) when floating timer enabled + stopwatch running + app not foreground; auto-collapses to tiny pill after ~3s; tap expands; body tap opens app; draggable. `AppForegroundState` toggled in `MainActivity.onStart/onStop`. Reset clears without saving; End saves session if ≥1000ms. Preference `floating_timer_enabled` persisted and backed up.
- **Tests**: Updated `AppShellViewModelTest` fake with `floatingTimerEnabled`/`setGlassDiffusion`/`setNavigationCompactness`/`setFloatingTimerEnabled`; added diffusion/clamp/navigation clamp tests. Updated `SessionBackupUseCaseTest` fake and added v2 round-trip with new fields + v1 legacy defaults test. Updated `StopwatchViewModelTest` to pass `sessionDataSource`.
- Build: `:app:assembleDebug` succeeds; all module unit tests pass (72+ across 9 suites). Not checked on a device (no phone attached).
- APK: `app/build/outputs/apk/debug/app-debug.apk` (129,941,352 bytes, SHA-256 `63B0126256EA39459A6D7DCFBEC23925A46EF7237E002F7E0249630EADF082C0`).

## Previous change (2026-12-27, alert removal, Start/End single button, settings glass alert, stats collapse)

- Alert feature removed end-to-end: `alertTargetMs` / `OnCycleAlertClick` / `ALERT_STEPS_MIN` /
  DataStore `ALERT_TARGET_MS`, service alarm channel/sound/vibration, widget "25 min" quick button
  and `widget_quick` layout, alert strings, and `VIBRATE` + `RECEIVE_BOOT_COMPLETED` permissions.
  `StopwatchLiveState` now only holds live stopwatch state.
- Stopwatch screen: removed READY/status row, "The stopwatch is running.", blinking dot, "Counting
  up", separate End capsule and ALERT chip. Timer -> Today chip -> Reset + primary circle row.
  Primary button is `Start` (idle) -> `End` (running, saves session via `SaveSessionUseCase`) and
  `Resume` (paused). Contract actions are now `OnStartClick` / `OnEndClick` / `OnResetClick`.
- Stopwatch data/background: `ActiveStopwatchLocalDataSource` kept `load`/`save` + `activeStopwatch`,
  added atomic `update(...)`; `StopwatchBackgroundController.sync(stopwatch)` no longer takes an
  alert target. `StopwatchService` validates foreground start, tracks notification/widget seconds
  separately, uses coroutine `isActive`, stops foreground + self when not running. Widget uses a
  shared IO scope, atomic toggle (running -> pause, else start), and catches FGS start denial when
  syncing from background (state still persisted).
- `StopwatchViewModel` restored state + external DataStore updates (widget toggle) with write
  suppression; Start handles idle start and paused resume; End saves qualifying runs; Reset clears.
- Stats: session list collapses to the latest 3 sessions with a glass `Show all N sessions` /
  `Show fewer` toggle (resets on period/anchor change); edit/delete double-tap guard while a
  mutation is in flight; clearing empty history cancels pending undo dismiss.
- Settings: Clear-history now uses LiquidDroid `LiquidAlert` inside the `LiquidGlassHost` content
  slot with `GlassAlertRole.Cancel` + `GlassAlertRole.Destructive` (red); custom `ConfirmDialog`
  removed. `EditNameDialog` and Stats `SessionEditorDialog` remain Material3 dialogs.
- Tests: all module unit tests pass (`72` total, `0` failures/errors): `StopwatchViewModelTest` 13,
  `StatsViewModelTest` 13, `AppShellViewModelTest` 4, plus core/domain/data tests. Added Stats edit,
  delete, clear/undo tests and paused-resume / Start-End stopwatch tests.
- `:app:assembleDebug` passed; APK `app/build/outputs/apk/debug/app-debug.apk` (129,558,876 bytes,
  SHA-256 `B8591D02BEBA286A2447723938F07C09529F63CD5AD7546E9ECE918BD4AEBF25`). Not checked on a
  device (no phone attached); on-device verification still pending.

## Previous change (2026-12-27, alarm/service, history editing, widget, settings + glass End)

- Alarm + background service: `StopwatchService` (foreground service, `specialUse`) shows a live
  ongoing notification with the elapsed time and rings/vibrates when the alert target is reached.
  Stopwatch screen has a new glass `ALERT` chip (cycles Off, 5, 15, 25, 45, 60 min). Target is saved
  in the stopwatch DataStore. `StopwatchBackgroundController` interface (stopwatch domain) is
  implemented in `:app` and starts/stops the service. `POST_NOTIFICATIONS` is requested in
  `MainActivity`; new channels `stopwatch_running` (silent) and `stopwatch_alarm` (sound + vibration).
- Persistence: timer state and alert target live in DataStore; the service reloads them after a
  process restart (`START_STICKY`). Reboot still restores a running stopwatch as paused.
- Stats history editing: long-press a session row opens an edit dialog (duration -5m/-1m/+1m/+5m,
  Delete, Save). Delete/edit/clear show a 5-second glass Undo banner. New `StatsUndo` state and
  actions in `StatsContract`; `SessionDao`/`SessionLocalDataSource`/`SessionBackupUseCase` gained
  delete/update/clear/restore methods. `SessionRow` uses `LiquidPane(onLongClick)`.
- Settings: Profile row opens a flat Change name dialog (saves through `OnSaveUserName`); new
  Clear history card row with a flat confirm dialog and an Undo bar for 5 seconds; Theme popup now
  shows a gradient color swatch next to each theme name (via `LiquidMenuItem(icon = ...)`).
- Start screen: added the one-line hint "Start and pause the timer. Track your time in Stats."
- Stopwatch End button: replaced the destructive `LiquidButton` with a pure glass capsule
  `LiquidPane` (destructive-coloured label, same glass as Today chip and Alert chip).
- Home screen widget: `StopwatchWidgetProvider` with `widget_stopwatch.xml` layout (status, elapsed
  time, Start/Pause, "25 min" quick alert start). Live state shared via `StopwatchLiveState`.
- `:app:assembleDebug` passed. Not checked on a device.

## Previous change (2026-12-27, stopwatch glass circles + transition cache removal)

- `StopwatchScreen.kt`: moved the two action buttons directly beneath the middle timer readout (`34.dp` below the caption, centered together with the timer), spaced left/right (`Arrangement.SpaceBetween`, `widthIn(max = 360.dp)`), switched both to pure liquid glass `88.dp` circles (`LiquidIconButton`, `prominent = false`) with crisp text labels (`Reset`, `Start`/`Pause`/`Resume`) matching the reference button layout/shape without top controls or alarm note, and moved `TodayChip` plus a fixed-height `End` slot below the circles.
- `GlassPomoRoot.kt`, `StopwatchScreen.kt`, `StatsScreen.kt`, `SettingsScreen.kt`: removed the cross-visit `TabCaptureCache`, `prewarmTab` startup layer captures, `visualKey` invalidation, and `onContentChanged` `SideEffect` hooks. Transitions now record `fromLayer` and `toLayer` fresh for each active slide (discarded on settle, with `transitionState` snapshot reads inside draw scope) while keeping quiet composition warmup (`warmedTabs`) and per-slide `Offscreen` blits so moving `Stats` glass panes never re-blur per frame and scrolled `Stats`/`Settings` views never show an old snapshot.
- Verified `:app:assembleDebug` passed (APK `app/build/outputs/apk/debug/app-debug.apk`, 129,791,014 bytes, `27-12-2026 21:10:18`) and all module unit tests ran and passed (`AppShellViewModelTest`: 4, `StatsViewModelTest`: 10, `StopwatchViewModelTest`: 13; `0` failures/errors/skipped). Not checked on a device or emulator.

## Previous change (2026-12-27, smooth screen switching)

- Root causes found from comparing the Telegram and GlassPomo recordings (`25-42 ms` / `24-40 FPS` drops vs Telegram's `16-17 ms` cadence): per-frame backdrop invalidation from `AmbientBackground` bypassing `SharedBackdropMipCache`, translating live multi-pane glass trees (`RenderEffect` blur + AGSL lens refraction) plus `SettingsScreen`'s nested `LiquidGlassHost` and `LiquidScaffold(edgeBlur = true)` on every slide frame, destroying/recreating `AmbientBackground` on Settings switches (causing flashes), slow ~430 ms 0..2 paging across Stats, Room teardown (`WhileSubscribed(5_000L)` + lifecycle `CREATED`), and 371 `Box` + 53 `Column` heatmap nodes.
- `GlassPomoRoot.kt`: switched `AppShell` to `LiquidWallpaperLayer` with static `AmbientBackground(animated = false)` (enabling `SharedBackdropMipCache`), added `Modifier.preferredFrameRate(FrameRateCategory.High)`, kept `AmbientBackground` alive behind transitions while flat Settings renders in its own surface + `GlasmioBackdropProvider` fallback backdrop, replaced `TabPage` strip with `DirectTabHost` (faster `TabSlideSpring` `stiffness = 1250f`, direct `A -> B` slides with cached `LayerCompositingStrategy.Offscreen` `GraphicsLayer` blits and mid-flight scratch recording), added startup pre-warm (`warmedTabs` / `prewarmTab`), and kept Stats/Settings lifecycles active while pausing hidden Stopwatch.
- `StatsViewModel.kt`: changed `SharingStarted.WhileSubscribed(5_000L)` to `SharingStarted.Eagerly`.
- `StatsScreen.kt`, `StopwatchScreen.kt`, `SettingsScreen.kt`: added `onContentChanged` (`SideEffect`) cache-invalidation hook; `YearlyHeatmapCard` redrawn with one `Canvas` (`drawRoundRect`); `SettingsScreen` caches `themeChoices` with `remember`.
- `Theme.kt`: moved system bar update from `SideEffect` to `LaunchedEffect(view, effectiveDark)`.
- Verified `:app:assembleDebug` passed (APK `app/build/outputs/apk/debug/app-debug.apk`, 129,791,014 bytes) and unit tests passed (`AppShellViewModelTest`: 4, `StatsViewModelTest`: 10, `StopwatchViewModelTest`: 13; `:core:design-system:testDebugUnitTest` NO-SOURCE). Not checked on a device or emulator.

## Previous change (2026-12-27, Stats rebuilt with liquid glass)

- Stats screen rebuilt from scratch with true LiquidDroid glass (`LiquidPane` `RegularLarge` /
  `RegularMedium` with `ContinuousRoundedRectangle` shapes): headline total card, AVG SESSION and
  LONGEST glass tiles, glass activity chart card, glass yearly heatmap card (tile colour now uses
  the theme accent instead of hardcoded green), and glass session rows. Period segments, range
  navigator, tap-to-inspect bucket, empty state and chart logic stay. Removed the flat
  `StatsCard` / `statsCardBackground` helpers.
- Start screen (WelcomeScreen) and Stopwatch screen are unchanged from the previous change.
- `:app:assembleDebug` passed. Not checked on a device.

## Previous change (2026-12-27, theme rename + 9 new gradient themes)

- Renamed the two themes to one word: `Aurora Glass` -> `Aurora`, `Obsidian OLED` -> `Obsidian`.
- Added 9 themes in `AppThemeStyle`, `GlassPomoThemeStyle`, palettes, Material color schemes and the
  Settings Theme popup: Moonwalker (#152331 -> #000000), Terminal (#000000 -> #0F9B0F),
  Ember (#8E0E00 -> #1F1C18), Volt (#FFE600 -> #111111), Citrus (#FFD93D -> #FF8C42),
  Sunset (#FFB86B -> #FF5FA2), Lagoon (#5FD3A6 -> #0E8F8F), Iris (#8B5CF6 -> #EC4899),
  Cobalt (#4F7FD9 -> #1B2A6B). Each has a dark palette and a light palette.
- Saved values `aurora` / `obsidian` stay the same, so old settings and backups still work.
- `adaptiveColor` is now on for every theme except Obsidian.
- `:app:assembleDebug` passed. Not checked on a device.

## Previous change (2026-12-27, stopwatch restored + new start screen)

- Stopwatch restored to the previous layout (large timer, Today chip, End button, 88 dp Reset and
  Start/Pause circle buttons, raised row, drag bounce, no title or greeting). The dashboard hero
  card and KPI tiles were removed. New dashboard strings removed.
- Start screen (`WelcomeScreen`, first-run name entry) rebuilt from scratch with true LiquidDroid
  glass: brand line, one hero `LiquidPane` card (question, short description, uppercase label,
  glass name field, privacy note), and one prominent `LiquidButton` Continue. Overscroll bounce
  on the card, `imePadding` for the keyboard. New strings: `welcome_brand`, `welcome_privacy_note`;
  `welcome_name_label` is now uppercase.
- Settings separation from the theme background is unchanged from the previous change.
- `:app:assembleDebug` passed. Not checked on a device.

## Previous change (2026-12-27, stopwatch dashboard + separate settings)

- Stopwatch rebuilt as a dashboard (inspired by Inspireca dashboard principles: one headline figure,
  a few labelled tiles, one clear action): LiquidPane hero glass card (state pill, 54 sp timer,
  caption), two LiquidPane KPI tiles (TODAY total, SESSIONS count with caption), and one row of
  glass actions (Reset 60 dp icon, prominent Start/Pause/Resume LiquidButton, End 60 dp stop icon).
  Drag bounce kept. New strings: `sessions_label`, `today_total_caption`, `cd_end_stopwatch`.
- Settings is now its own screen: in `GlassPomoRoot` the backdrop switches from `AmbientBackground`
  to a plain solid settings ground colour (light `#F2F2F7` / dark `#000000`) when Settings is settled,
  so the theme gradient is not composed or drawn behind Settings. The nested settings
  `LiquidGlassHost` still samples the settings page for the popups.
- `:app:assembleDebug` passed. Not checked on a device.

## Previous change (2026-12-27, stopwatch + stats polish)

- Removed the glass top toolbar from the shell (all tabs). Stopwatch has no "Stopwatch" title and
  no "Welcome back, name" greeting; content uses `statusBarsPadding`.
- Stopwatch Reset/Start row moved up: lower spacer weight 1.35 -> 0.9 and bottom padding +40 dp.
- Stats: big bold "Stats" heading, flat translucent cards with a 1 dp hairline border instead of
  glass panes, and rounded session rows with a clock badge. Kept period segments, range navigator,
  hero total, avg/longest tiles, activity chart, yearly heatmap and backup popups.
- `:app:assembleDebug` passed. Not checked on a device.

## Previous change (2026-12-27, LiquidDroid popups restored)

- Settings Theme and Import & export rows use LiquidDroid `LiquidMenu` / `LiquidMenuItem` again
  (the hardcoded Material `DropdownMenu` is removed). The popups follow the LiquidDroid glass
  appearance (light/dark and the selected theme). The flat Settings page and Dark mode switch
  row are unchanged.
- `:app:assembleDebug` passed. Not checked on a device.

## Previous change (2026-12-27, dark mode row + sky-blue Aurora)

- Settings: removed the System/Light/Dark segmented control. The first card is now Profile, Theme,
  Dark mode; Dark mode is a green/gray switch row like the glass switches. The stored `SYSTEM`
  value still works until the switch is first used.
- Stopwatch: Aurora and Obsidian now share one clean layout (large timer text, Today chip, End
  button, 88 dp Reset and Start/Pause circle buttons, drag bounce). The big Aurora timer disc,
  ring and Today card are gone.
- Aurora palette is now sky blue (`DarkGlassPalette` navy/sky, `LightGlassPalette` light sky), and
  `AmbientBackground` draws Aurora as the same centered drifting aura as Obsidian. Obsidian stays
  purple. Stats and Welcome share the Aurora background.
- `:app:assembleDebug` passed. Not checked on a device.

## Previous change (2026-12-27, settings + bounce)

- Settings: removed the top-right round light/dark button (the System/Light/Dark segments are the
  only appearance control now).
- Settings: Theme and Import & export popups now use a flat Material3 `DropdownMenu` with the same
  neutral card colours, 22 dp radius, hairline border, check mark and icons as the page. They no
  longer use the old purple glass `LiquidMenu`.
- Bounce: Compose 1.13 `verticalScroll` uses the platform overscroll, not `LocalOverscrollFactory`.
  Stopwatch (Aurora) and Settings now pass `rememberOverscrollEffect()` to `verticalScroll`, so they
  get the same rubber-band bounce as Stats. Stopwatch (Obsidian, no scroll range) got a local
  `obsidianBounce()` drag with rubber-band pull and spring release.
- `:app:assembleDebug` passed. Not checked on a device.

## Previous change (2026-12-27, tab switching)

- Removed the NavHost tab routing in `GlassPomoRoot`. The three tabs now live in one keep-alive
  sliding strip (`TabPage`): all pages are composed once (others pre-built 300 ms after start) and
  switch with one `Animatable` float read only in the draw phase (no per-frame recomposition).
- Hidden pages are not drawn (`drawWithContent` guard), get a paused synthetic lifecycle (stops
  `collectAsStateWithLifecycle` and event collection), and the ambient background animation pauses
  during a slide and while Settings is open.
- Tab selection is local `rememberSaveable` state; system Back on Stats or Settings slides to
  Stopwatch. ViewModels are now activity-scoped (Stats keeps its period and bucket selection).
- `:app:assembleDebug` passed. Not checked on a device.

## Previous change (2026-12-27)

- Settings is now a flat, minimal LiquidDroid-style page that ignores the glass theme: neutral
  background (light `#F2F2F7`, dark `#000000`), rounded white/dark cards, inset hairline dividers,
  bold heading, top-right round light/dark button, System/Light/Dark segmented control, and custom
  green/gray switches with white thumb. It draws an opaque background over the ambient backdrop.
- Theme selection and Import/Export still open the existing LiquidDroid popups. Theme choice is now
  a row in the first card; Appearance is the segmented control. `appearance_system` now reads
  "System".
- `:app:assembleDebug` passed after this change. Not checked on a device.

## Status

LiquidDroid UI migration, first-run name onboarding, and the reference-style Settings layout are
in place. Theme appearance now works independently for both Aurora and Obsidian, backups include
profile/settings and the full session history, Stats has an annual day heatmap, and Stopwatch greets
the saved profile name. The crash fix and optimized release APK were built and verified on the
connected device.

## Completed

- Replaced the old custom glass shell with LiquidDroid's scaffold, toolbar, three-item dock, menu,
  icon buttons, and glass controls.
- Added first-launch name entry with a LiquidDroid glass input surface and prominent Continue
  button. The name is persisted in DataStore.
- Added a Settings destination and moved the theme switch and overflow menu off Stopwatch and Stats
  so they appear only on Settings.
- Restyled Settings as compact LiquidDroid glass groups. Removed the profile/description cards and
  top-right actions; Appearance and Theme open LiquidDroid popups, while dark mode and glass options
  use green-on/gray-off switches.
- Made Settings a reference-style page with a large heading and grouped rows. Moved Import/Export
  out of Stats into a LiquidDroid popup below Progressive Blur; both file actions still use the
  existing JSON backup flow and success/error snackbars.
- Added short spring-assisted horizontal page transitions and a shared rubber-band overscroll
  effect for Compose scroll containers.
- Replaced the long spring page slide with a shorter eased slide/fade to reduce transition work.
- Made Light/Dark/System independent from Aurora/Obsidian and added a light Obsidian palette and
  ambient background. Settings shows the saved profile name; Stopwatch shows a greeting and latest
  saved session duration.
- Bumped the JSON backup format to v2 to include profile name, theme and glass preferences, and all
  session records. Version 1 backups remain importable; the bounded import size is now 50 MB.
- Added a yearly per-day activity heatmap alongside the yearly monthly bar chart.
- Kept Stopwatch and Stats navigation, saved sessions, theme settings, and the app's existing
  stopwatch and statistics features.
- Removed the old custom glass engine and unused icon resolver. LiquidDroid's icon catalog now
  resolves named symbols; chart taps use Compose's built-in haptic feedback.
- Kept LiquidDroid artifacts and their license notices under `vendor/liquiddroid`.

## Validation

- `:app:assembleDebug` passed after the latest Settings, backup, navigation, and overscroll changes
  on 2026-12-27.
- `:feature:stats:domain:test`, `:app:testDebugUnitTest`,
  `:feature:stopwatch:presentation:testDebugUnitTest`, and
  `:feature:stats:presentation:testDebugUnitTest` passed after the backup/theme/UI changes.
- No device or emulator run has been done.

## APK

`app\build\outputs\apk\debug\app-debug.apk`
