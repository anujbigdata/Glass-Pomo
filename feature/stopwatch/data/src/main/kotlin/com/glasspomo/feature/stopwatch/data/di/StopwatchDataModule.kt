package com.glasspomo.feature.stopwatch.data.di

import com.glasspomo.feature.stopwatch.data.DataStoreActiveStopwatchDataSource
import com.glasspomo.feature.stopwatch.domain.datasource.ActiveStopwatchLocalDataSource
import org.koin.core.module.dsl.bind
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module

val stopwatchDataModule = module {
    singleOf(::DataStoreActiveStopwatchDataSource) { bind<ActiveStopwatchLocalDataSource>() }
}
