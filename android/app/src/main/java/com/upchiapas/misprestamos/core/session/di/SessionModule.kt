package com.upchiapas.misprestamos.core.session.di

import com.upchiapas.misprestamos.core.session.data.SessionRepositoryImpl
import com.upchiapas.misprestamos.core.session.domain.repository.SessionRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class SessionModule {

    @Binds
    @Singleton
    abstract fun bindSessionRepository(
        impl: SessionRepositoryImpl
    ): SessionRepository
}
