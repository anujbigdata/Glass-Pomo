package com.glasspomo.core.database.di

import com.glasspomo.core.database.GlassPomoDatabase
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

val coreDatabaseModule = module {
    single { GlassPomoDatabase.create(androidContext()) }
    single { get<GlassPomoDatabase>().sessionDao() }
}
