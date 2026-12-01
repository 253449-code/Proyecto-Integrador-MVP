package com.upchiapas.misprestamos.core.hardware.camera.di

import com.upchiapas.misprestamos.core.hardware.camera.data.AndroidCameraRepository
import com.upchiapas.misprestamos.core.hardware.camera.domain.repository.CameraRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class CameraModule {

    @Binds
    @Singleton
    abstract fun bindCameraRepository(
        impl: AndroidCameraRepository
    ): CameraRepository
}
