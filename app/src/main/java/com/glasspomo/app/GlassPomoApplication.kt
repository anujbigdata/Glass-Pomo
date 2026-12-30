package com.glasspomo.app

import android.app.Application
import com.glasspomo.app.di.appPresentationModule
import com.glasspomo.core.data.di.coreDataModule
import com.glasspomo.core.database.di.coreDatabaseModule
import com.glasspomo.feature.stats.data.di.statsDataModule
import com.glasspomo.feature.stats.presentation.di.statsPresentationModule
import com.glasspomo.feature.stopwatch.data.di.stopwatchDataModule
import com.glasspomo.feature.stopwatch.presentation.di.stopwatchPresentationModule
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class GlassPomoApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@GlassPomoApplication)
            modules(
                coreDatabaseModule,
                coreDataModule,
                stopwatchDataModule,
                stopwatchPresentationModule,
                statsDataModule,
                statsPresentationModule,
                appPresentationModule,
            )
        }
    }
}
