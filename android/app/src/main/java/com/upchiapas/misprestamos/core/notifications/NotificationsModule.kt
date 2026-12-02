package com.upchiapas.misprestamos.core.notifications

import com.upchiapas.misprestamos.core.di.MisPrestamosRetrofit
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class NotificationsModule {

    @Binds
    @Singleton
    abstract fun bindDeviceRepository(impl: DeviceRepositoryImpl): DeviceRepository

    companion object {
        @Provides
        @Singleton
        fun provideDeviceApi(@MisPrestamosRetrofit retrofit: Retrofit): DeviceApi {
            return retrofit.create(DeviceApi::class.java)
        }
    }
}
