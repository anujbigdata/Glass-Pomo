package com.glasspomo.app.di

import assertk.assertThat
import assertk.assertions.isNotNull
import com.glasspomo.app.app.AppShellViewModel
import com.glasspomo.core.data.di.coreDataModule
import com.glasspomo.core.database.di.coreDatabaseModule
import com.glasspomo.core.domain.TimeSource
import com.glasspomo.core.domain.datasource.SessionLocalDataSource
import com.glasspomo.core.domain.datasource.SettingsLocalDataSource
import com.glasspomo.core.domain.model.AppSettingsSnapshot
import com.glasspomo.core.domain.model.AppThemeStyle
import com.glasspomo.core.domain.model.GlassPreferences
import com.glasspomo.core.domain.model.StopwatchSession
import com.glasspomo.core.domain.model.ThemeMode
import com.glasspomo.core.domain.usecase.ObserveStatsUseCase
import com.glasspomo.core.domain.usecase.SaveSessionUseCase
import com.glasspomo.core.domain.util.DataError
import com.glasspomo.core.domain.util.EmptyResult
import com.glasspomo.core.domain.util.Result
import com.glasspomo.feature.stats.data.di.statsDataModule
import com.glasspomo.feature.stats.domain.datasource.BackupStorageDataSource
import com.glasspomo.feature.stats.domain.error.BackupError
import com.glasspomo.feature.stats.domain.usecase.SessionBackupUseCase
import com.glasspomo.feature.stats.presentation.StatsViewModel
import com.glasspomo.feature.stats.presentation.di.statsPresentationModule
import com.glasspomo.feature.stopwatch.data.di.stopwatchDataModule
import com.glasspomo.feature.stopwatch.domain.background.StopwatchBackgroundController
import com.glasspomo.feature.stopwatch.domain.datasource.ActiveStopwatchLocalDataSource
import com.glasspomo.feature.stopwatch.domain.model.ActiveStopwatch
import com.glasspomo.feature.stopwatch.presentation.StopwatchViewModel
import com.glasspomo.feature.stopwatch.presentation.di.stopwatchPresentationModule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.koin.dsl.koinApplication
import org.koin.dsl.module

@OptIn(ExperimentalCoroutinesApi::class)
class KoinModulesTest {

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `all domain and presentation definitions resolve without missing bindings`() {
        val androidBoundaryOverrides = module {
            single<TimeSource> { FakeTimeSource() }
            single<SessionLocalDataSource> { FakeSessionLocalDataSource() }
            single<SettingsLocalDataSource> { FakeSettingsLocalDataSource() }
            single<ActiveStopwatchLocalDataSource> { FakeActiveStopwatchLocalDataSource() }
            single<BackupStorageDataSource> { NoOpBackupStorageDataSource() }
            single<StopwatchBackgroundController> { StopwatchBackgroundController.NoOp }
        }

        val app = koinApplication {
            allowOverride(true)
            modules(
                coreDatabaseModule,
                coreDataModule,
                stopwatchDataModule,
                stopwatchPresentationModule,
                statsDataModule,
                statsPresentationModule,
                appPresentationModule,
                androidBoundaryOverrides,
            )
        }

        try {
            val koin = app.koin
            assertThat(koin.get<SaveSessionUseCase>()).isNotNull()
            assertThat(koin.get<ObserveStatsUseCase>()).isNotNull()
            assertThat(koin.get<SessionBackupUseCase>()).isNotNull()
            assertThat(koin.get<AppShellViewModel>()).isNotNull()
            assertThat(koin.get<StopwatchViewModel>()).isNotNull()
            assertThat(koin.get<StatsViewModel>()).isNotNull()
        } finally {
            app.close()
        }
    }

    private class FakeTimeSource : TimeSource {
        override fun elapsedRealtime(): Long = 1_000L
        override fun currentTimeMillis(): Long = 1_700_000_000_000L
    }

    private class FakeSessionLocalDataSource : SessionLocalDataSource {
        private val items = MutableStateFlow<List<StopwatchSession>>(emptyList())
        override fun observeSessionsInRange(startEpochMs: Long, endEpochMs: Long): Flow<List<StopwatchSession>> = items
        override fun observeAllSessions(): Flow<List<StopwatchSession>> = items
        override suspend fun insertSession(session: StopwatchSession): Result<Long, DataError.Local> = Result.Success(1L)
        override suspend fun getAllSessions(): Result<List<StopwatchSession>, DataError.Local> = Result.Success(emptyList())
        override suspend fun replaceAllSessions(sessions: List<StopwatchSession>): EmptyResult<DataError.Local> = Result.Success(Unit)
        override suspend fun deleteSession(id: Long): EmptyResult<DataError.Local> = Result.Success(Unit)
        override suspend fun updateSession(session: StopwatchSession): EmptyResult<DataError.Local> = Result.Success(Unit)
    }

    private class FakeSettingsLocalDataSource : SettingsLocalDataSource {
        override val themeMode: Flow<ThemeMode> = MutableStateFlow(ThemeMode.SYSTEM)
        override val themeStyle: Flow<AppThemeStyle> = MutableStateFlow(AppThemeStyle.AURORA)
        override val glassPreferences: Flow<GlassPreferences> = MutableStateFlow(GlassPreferences())
        override val userName: Flow<String?> = MutableStateFlow(null)
        override suspend fun setThemeMode(mode: ThemeMode): EmptyResult<DataError.Local> = Result.Success(Unit)
        override suspend fun setThemeStyle(style: AppThemeStyle): EmptyResult<DataError.Local> = Result.Success(Unit)
        override suspend fun setLiquidGlassEnabled(enabled: Boolean): EmptyResult<DataError.Local> = Result.Success(Unit)
        override suspend fun setBetterPerformanceForGlass(enabled: Boolean): EmptyResult<DataError.Local> = Result.Success(Unit)
        override suspend fun setProgressiveBlurEnabled(enabled: Boolean): EmptyResult<DataError.Local> = Result.Success(Unit)
        override suspend fun setGlassDiffusion(diffusion: Float): EmptyResult<DataError.Local> = Result.Success(Unit)
        override suspend fun setUserName(name: String): EmptyResult<DataError.Local> = Result.Success(Unit)
        override suspend fun restoreBackupSettings(snapshot: AppSettingsSnapshot): EmptyResult<DataError.Local> = Result.Success(Unit)
    }

    private class FakeActiveStopwatchLocalDataSource : ActiveStopwatchLocalDataSource {
        private val state = MutableStateFlow(ActiveStopwatch.Idle)
        override val activeStopwatch: Flow<ActiveStopwatch> = state
        override suspend fun load(nowElapsedMs: Long, nowEpochMs: Long): Result<ActiveStopwatch, DataError.Local> =
            Result.Success(state.value)
        override suspend fun save(stopwatch: ActiveStopwatch): EmptyResult<DataError.Local> {
            state.value = stopwatch
            return Result.Success(Unit)
        }
        override suspend fun update(
            nowElapsedMs: Long,
            nowEpochMs: Long,
            transform: (current: ActiveStopwatch) -> ActiveStopwatch,
        ): Result<ActiveStopwatch, DataError.Local> {
            val next = transform(state.value)
            state.value = next
            return Result.Success(next)
        }
    }

    private class NoOpBackupStorageDataSource : BackupStorageDataSource {
        override suspend fun writeText(uriString: String, content: String): EmptyResult<BackupError> =
            Result.Success(Unit)
        override suspend fun readText(uriString: String): Result<String, BackupError> =
            Result.Error(BackupError.INVALID_FORMAT)
    }
}
