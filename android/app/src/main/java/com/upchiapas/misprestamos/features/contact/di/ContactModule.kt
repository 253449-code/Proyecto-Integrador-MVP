package com.upchiapas.misprestamos.features.contact.di

import com.upchiapas.misprestamos.core.di.MisPrestamosRetrofit
import com.upchiapas.misprestamos.features.contact.data.remote.api.ContactApi
import com.upchiapas.misprestamos.features.contact.data.repository.ContactRepositoryImpl
import com.upchiapas.misprestamos.features.contact.domain.repository.ContactRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class ContactModule {

    @Binds
    @Singleton
    abstract fun bindContactRepository(impl: ContactRepositoryImpl): ContactRepository

    companion object {
        @Provides
        @Singleton
        fun provideContactApi(@MisPrestamosRetrofit retrofit: Retrofit): ContactApi {
            return retrofit.create(ContactApi::class.java)
        }
    }
}
