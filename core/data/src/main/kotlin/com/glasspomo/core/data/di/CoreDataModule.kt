package com.glasspomo.core.data.di

import com.glasspomo.core.data.AndroidTimeSource
import com.glasspomo.core.data.datasource.DataStoreSettingsDataSource
import com.glasspomo.core.data.datasource.RoomSessionDataSource
import com.glasspomo.core.data.store.prefsDataStore
import com.glasspomo.core.domain.TimeSource
import com.glasspomo.core.domain.datasource.SessionLocalDataSource
import com.glasspomo.core.domain.datasource.SettingsLocalDataSource
import com.glasspomo.core.domain.usecase.ObserveStatsUseCase
import com.glasspomo.core.domain.usecase.SaveSessionUseCase
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.bind
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module

val coreDataModule = module {
    single { androidContext().prefsDataStore }
    single<TimeSource> { AndroidTimeSource }
    singleOf(::RoomSessionDataSource) { bind<SessionLocalDataSource>() }
    singleOf(::DataStoreSettingsDataSource) { bind<SettingsLocalDataSource>() }
    factoryOf(::SaveSessionUseCase)
    factory { ObserveStatsUseCase(sessionDataSource = get()) }
}
