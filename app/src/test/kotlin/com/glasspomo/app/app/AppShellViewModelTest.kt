package com.glasspomo.app.app

import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import com.glasspomo.core.domain.datasource.SettingsLocalDataSource
import com.glasspomo.core.domain.model.AppSettingsSnapshot
import com.glasspomo.core.domain.model.AppThemeStyle
import com.glasspomo.core.domain.model.GlassPreferences
import com.glasspomo.core.domain.model.ThemeMode
import com.glasspomo.core.domain.util.DataError
import com.glasspomo.core.domain.util.EmptyResult
import com.glasspomo.core.domain.util.Result
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AppShellViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var settings: FakeSettingsLocalDataSource

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        settings = FakeSettingsLocalDataSource()
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial state mirrors persisted settings defaults`() = runTest {
        val vm = AppShellViewModel(settings)
        vm.state.test {
            val initial = awaitItem()
            assertThat(initial.themeMode).isEqualTo(ThemeMode.SYSTEM)
            assertThat(initial.themeStyle).isEqualTo(AppThemeStyle.AURORA)
            assertThat(initial.glassPreferences).isEqualTo(GlassPreferences())
        }
    }

    @Test
    fun `selecting Obsidian and appearance updates shell state`() = runTest {
        val vm = AppShellViewModel(settings)
        vm.state.test {
            awaitItem()

            vm.onAction(AppShellAction.OnSelectThemeStyle(AppThemeStyle.OBSIDIAN))
            assertThat(awaitItem().themeStyle).isEqualTo(AppThemeStyle.OBSIDIAN)

            vm.onAction(AppShellAction.OnSelectThemeMode(ThemeMode.DARK))
            assertThat(awaitItem().themeMode).isEqualTo(ThemeMode.DARK)

            vm.onAction(AppShellAction.OnSelectThemeStyle(AppThemeStyle.AURORA))
            assertThat(awaitItem().themeStyle).isEqualTo(AppThemeStyle.AURORA)
        }
    }

    @Test
    fun `toggling liquid glass performance and progressive blur updates glassPreferences`() = runTest {
        val vm = AppShellViewModel(settings)
        vm.state.test {
            awaitItem()

            vm.onAction(AppShellAction.OnToggleLiquidGlass(false))
            assertThat(awaitItem().glassPreferences.liquidGlassEnabled).isFalse()

            vm.onAction(AppShellAction.OnToggleBetterPerformance(true))
            assertThat(awaitItem().glassPreferences.betterPerformanceForGlass).isTrue()

            vm.onAction(AppShellAction.OnToggleProgressiveBlur(false))
            assertThat(awaitItem().glassPreferences.progressiveBlurEnabled).isFalse()
        }
    }

    @Test
    fun `appearance mode changes leave the selected theme style unchanged`() = runTest {
        val vm = AppShellViewModel(settings)
        vm.state.test {
            awaitItem()

            vm.onAction(AppShellAction.OnToggleDarkLightMode(currentlyDark = false))
            assertThat(awaitItem().themeMode).isEqualTo(ThemeMode.DARK)

            vm.onAction(AppShellAction.OnSelectThemeStyle(AppThemeStyle.OBSIDIAN))
            assertThat(awaitItem().themeStyle).isEqualTo(AppThemeStyle.OBSIDIAN)

            vm.onAction(AppShellAction.OnToggleDarkLightMode(currentlyDark = true))
            val updated = expectMostRecentItem()
            assertThat(updated.themeStyle).isEqualTo(AppThemeStyle.OBSIDIAN)
            assertThat(updated.themeMode).isEqualTo(ThemeMode.LIGHT)
        }
    }

    @Test
    fun `changing glass diffusion clamps to 0-to-1 and persists`() = runTest {
        val vm = AppShellViewModel(settings)
        vm.state.test {
            awaitItem()

            vm.onAction(AppShellAction.OnChangeGlassDiffusion(-0.2f))
            assertThat(awaitItem().glassPreferences.glassDiffusion).isEqualTo(0f)

            vm.onAction(AppShellAction.OnChangeGlassDiffusion(1.3f))
            assertThat(awaitItem().glassPreferences.glassDiffusion).isEqualTo(1f)

            vm.onAction(AppShellAction.OnChangeGlassDiffusion(0.75f))
            assertThat(awaitItem().glassPreferences.glassDiffusion).isEqualTo(0.75f)
        }
    }

    private class FakeSettingsLocalDataSource : SettingsLocalDataSource {
        private val _themeMode = MutableStateFlow(ThemeMode.SYSTEM)
        private val _themeStyle = MutableStateFlow(AppThemeStyle.AURORA)
        private val _glassPreferences = MutableStateFlow(GlassPreferences())
        private val _userName = MutableStateFlow<String?>(null)

        override val themeMode: Flow<ThemeMode> = _themeMode
        override val themeStyle: Flow<AppThemeStyle> = _themeStyle
        override val glassPreferences: Flow<GlassPreferences> = _glassPreferences
        override val userName: Flow<String?> = _userName

        override suspend fun setThemeMode(mode: ThemeMode): EmptyResult<DataError.Local> {
            _themeMode.value = mode
            return Result.Success(Unit)
        }

        override suspend fun setThemeStyle(style: AppThemeStyle): EmptyResult<DataError.Local> {
            _themeStyle.value = style
            return Result.Success(Unit)
        }

        override suspend fun setLiquidGlassEnabled(enabled: Boolean): EmptyResult<DataError.Local> {
            _glassPreferences.value = _glassPreferences.value.copy(liquidGlassEnabled = enabled)
            return Result.Success(Unit)
        }

        override suspend fun setBetterPerformanceForGlass(enabled: Boolean): EmptyResult<DataError.Local> {
            _glassPreferences.value = _glassPreferences.value.copy(betterPerformanceForGlass = enabled)
            return Result.Success(Unit)
        }

        override suspend fun setProgressiveBlurEnabled(enabled: Boolean): EmptyResult<DataError.Local> {
            _glassPreferences.value = _glassPreferences.value.copy(progressiveBlurEnabled = enabled)
            return Result.Success(Unit)
        }

        override suspend fun setGlassDiffusion(diffusion: Float): EmptyResult<DataError.Local> {
            _glassPreferences.value = _glassPreferences.value.copy(glassDiffusion = diffusion)
            return Result.Success(Unit)
        }

        override suspend fun setUserName(name: String): EmptyResult<DataError.Local> {
            _userName.value = name.trim().takeIf(String::isNotEmpty)
            return Result.Success(Unit)
        }

        override suspend fun restoreBackupSettings(snapshot: AppSettingsSnapshot): EmptyResult<DataError.Local> {
            _themeMode.value = snapshot.themeMode
            _themeStyle.value = snapshot.themeStyle
            _glassPreferences.value = snapshot.glassPreferences
            _userName.value = snapshot.userName?.trim()?.takeIf(String::isNotEmpty)
            return Result.Success(Unit)
        }

    }
}
