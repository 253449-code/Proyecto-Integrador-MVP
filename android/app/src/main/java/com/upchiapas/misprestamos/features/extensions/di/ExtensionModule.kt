package com.upchiapas.misprestamos.features.extensions.di

import com.upchiapas.misprestamos.core.di.MisPrestamosRetrofit
import com.upchiapas.misprestamos.features.extensions.data.remote.api.ExtensionApi
import com.upchiapas.misprestamos.features.extensions.data.repository.ExtensionRepositoryImpl
import com.upchiapas.misprestamos.features.extensions.domain.repository.ExtensionRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class ExtensionModule {

    @Binds
    @Singleton
    abstract fun bindExtensionRepository(impl: ExtensionRepositoryImpl): ExtensionRepository

    companion object {
        @Provides
        @Singleton
        fun provideExtensionApi(@MisPrestamosRetrofit retrofit: Retrofit): ExtensionApi {
            return retrofit.create(ExtensionApi::class.java)
        }
    }
}
