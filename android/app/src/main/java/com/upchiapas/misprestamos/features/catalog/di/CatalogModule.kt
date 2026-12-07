package com.upchiapas.misprestamos.features.catalog.di

import com.upchiapas.misprestamos.core.di.MisPrestamosRetrofit
import com.upchiapas.misprestamos.features.catalog.data.CatalogRepository
import com.upchiapas.misprestamos.features.catalog.data.CatalogRepositoryImpl
import com.upchiapas.misprestamos.features.catalog.data.remote.api.CatalogApi
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class CatalogModule {

    @Binds
    @Singleton
    abstract fun bindCatalogRepository(impl: CatalogRepositoryImpl): CatalogRepository

    companion object {
        @Provides
        @Singleton
        fun provideCatalogApi(@MisPrestamosRetrofit retrofit: Retrofit): CatalogApi {
            return retrofit.create(CatalogApi::class.java)
        }
    }
}
