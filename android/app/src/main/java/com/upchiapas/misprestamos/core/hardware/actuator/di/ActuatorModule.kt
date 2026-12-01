package com.upchiapas.misprestamos.core.hardware.actuator.di

import com.upchiapas.misprestamos.core.hardware.actuator.data.AndroidActuatorRepository
import com.upchiapas.misprestamos.core.hardware.actuator.domain.repository.ActuatorRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class ActuatorModule {

    @Binds
    @Singleton
    abstract fun bindActuatorRepository(
        impl: AndroidActuatorRepository
    ): ActuatorRepository
}
