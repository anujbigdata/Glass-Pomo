package com.glasspomo.feature.stats.presentation.di

import com.glasspomo.feature.stats.presentation.StatsViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val statsPresentationModule = module {
    viewModel {
        StatsViewModel(
            observeStats = get(),
            sessionDataSource = get(),
            sessionBackup = get(),
        )
    }
}
