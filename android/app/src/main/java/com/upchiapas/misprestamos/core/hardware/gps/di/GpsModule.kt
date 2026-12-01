package com.upchiapas.misprestamos.core.hardware.gps.di

import com.upchiapas.misprestamos.core.hardware.gps.data.AndroidGpsRepository
import com.upchiapas.misprestamos.core.hardware.gps.domain.repository.GpsRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class GpsModule {

    @Binds
    @Singleton
    abstract fun bindGpsRepository(
        impl: AndroidGpsRepository
    ): GpsRepository
}
