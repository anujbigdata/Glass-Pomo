package com.glasspomo.feature.stats.data.di

import com.glasspomo.feature.stats.data.ContentResolverBackupDataSource
import com.glasspomo.feature.stats.domain.datasource.BackupStorageDataSource
import com.glasspomo.feature.stats.domain.usecase.SessionBackupUseCase
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

val statsDataModule = module {
    single<BackupStorageDataSource> { ContentResolverBackupDataSource(androidContext()) }
    factory { SessionBackupUseCase(get(), get(), get(), get()) }
}
