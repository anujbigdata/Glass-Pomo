package com.glasspomo.app.di

import com.glasspomo.app.app.AppShellViewModel
import com.glasspomo.app.service.StopwatchBackgroundControllerImpl
import com.glasspomo.feature.stopwatch.domain.background.StopwatchBackgroundController
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val appPresentationModule = module {
    viewModelOf(::AppShellViewModel)
    single<StopwatchBackgroundController> {
        StopwatchBackgroundControllerImpl(androidContext(), get())
    }
}
