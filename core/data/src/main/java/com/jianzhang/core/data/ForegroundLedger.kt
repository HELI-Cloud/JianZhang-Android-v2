package com.jianzhang.core.data

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Qualifier

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ForegroundLedger

// Each new screen captures the current repository. In-flight writes never change target.
@Module
@InstallIn(SingletonComponent::class)
object ForegroundModule {
    @Provides @ForegroundLedger
    fun current(main:LedgerRepository,books:SeparateBooks):LedgerRepository = books.foreground() ?: main
}
