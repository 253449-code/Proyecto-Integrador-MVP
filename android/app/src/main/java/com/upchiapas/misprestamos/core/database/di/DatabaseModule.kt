package com.upchiapas.misprestamos.core.database.di

import android.content.Context
import androidx.room.Room
import com.upchiapas.misprestamos.core.database.MisPrestamosDatabase
import com.upchiapas.misprestamos.core.database.dao.LoanDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context
    ): MisPrestamosDatabase {
        return Room.databaseBuilder(
            context,
            MisPrestamosDatabase::class.java,
            "mis_prestamos_db"
        )
            .fallbackToDestructiveMigration()
            .build()
    }

    @Provides
    @Singleton
    fun provideLoanDao(database: MisPrestamosDatabase): LoanDao {
        return database.loanDao()
    }
}
