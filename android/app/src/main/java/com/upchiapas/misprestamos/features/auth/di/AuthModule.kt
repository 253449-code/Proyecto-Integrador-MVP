package com.upchiapas.misprestamos.features.auth.di

import com.upchiapas.misprestamos.core.di.MisPrestamosRetrofit
import com.upchiapas.misprestamos.features.auth.data.remote.api.AuthApi
import com.upchiapas.misprestamos.features.auth.data.repository.AuthRepositoryImpl
import com.upchiapas.misprestamos.features.auth.domain.repository.AuthRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AuthModule {

    @Binds
    @Singleton
    abstract fun bindAuthRepository(impl: AuthRepositoryImpl): AuthRepository

    companion object {
        @Provides
        @Singleton
        fun provideAuthApi(@MisPrestamosRetrofit retrofit: Retrofit): AuthApi {
            return retrofit.create(AuthApi::class.java)
        }
    }
}
