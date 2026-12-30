package com.glasspomo.feature.stopwatch.presentation.di

import com.glasspomo.feature.stopwatch.presentation.StopwatchViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val stopwatchPresentationModule = module {
    viewModel {
        StopwatchViewModel(
            dataSource = get(),
            sessionDataSource = get(),
            timeSource = get(),
            saveSession = get(),
            observeStats = get(),
            background = get(),
        )
    }
}
