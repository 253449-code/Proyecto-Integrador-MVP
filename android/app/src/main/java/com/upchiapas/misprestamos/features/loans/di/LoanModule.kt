package com.upchiapas.misprestamos.features.loans.di

import com.upchiapas.misprestamos.core.di.MisPrestamosRetrofit
import com.upchiapas.misprestamos.features.loans.data.remote.api.LoanApi
import com.upchiapas.misprestamos.features.loans.data.repository.LoanRepositoryImpl
import com.upchiapas.misprestamos.features.loans.domain.repository.LoanRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class LoanModule {

    @Binds
    @Singleton
    abstract fun bindLoanRepository(impl: LoanRepositoryImpl): LoanRepository

    companion object {
        @Provides
        @Singleton
        fun provideLoanApi(@MisPrestamosRetrofit retrofit: Retrofit): LoanApi {
            return retrofit.create(LoanApi::class.java)
        }
    }
}
