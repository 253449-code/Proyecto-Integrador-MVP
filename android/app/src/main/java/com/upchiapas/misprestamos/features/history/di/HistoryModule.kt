package com.upchiapas.misprestamos.features.history.di

import com.upchiapas.misprestamos.core.di.MisPrestamosRetrofit
import com.upchiapas.misprestamos.features.history.data.remote.api.HistoryApi
import com.upchiapas.misprestamos.features.history.data.repository.HistoryRepositoryImpl
import com.upchiapas.misprestamos.features.history.domain.repository.HistoryRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class HistoryModule {

    @Binds
    @Singleton
    abstract fun bindHistoryRepository(impl: HistoryRepositoryImpl): HistoryRepository

    companion object {
        @Provides
        @Singleton
        fun provideHistoryApi(@MisPrestamosRetrofit retrofit: Retrofit): HistoryApi {
            return retrofit.create(HistoryApi::class.java)
        }
    }
}
