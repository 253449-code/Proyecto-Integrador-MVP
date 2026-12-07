package com.upchiapas.misprestamos.core.database.di

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.upchiapas.misprestamos.core.database.MisPrestamosDatabase
import com.upchiapas.misprestamos.core.database.dao.CatalogDao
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

    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE loans ADD COLUMN returnLatitude REAL")
            db.execSQL("ALTER TABLE loans ADD COLUMN returnLongitude REAL")
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `catalog_items` (
                    `id` TEXT NOT NULL,
                    `title` TEXT NOT NULL,
                    `category` TEXT NOT NULL,
                    `condition` TEXT NOT NULL,
                    `specifications` TEXT NOT NULL,
                    `ownerId` TEXT NOT NULL,
                    `ownerName` TEXT NOT NULL,
                    `ownerEmail` TEXT NOT NULL,
                    `photoUri` TEXT,
                    `locationLabel` TEXT,
                    `latitude` REAL,
                    `longitude` REAL,
                    `availability` TEXT NOT NULL,
                    `requestedById` TEXT,
                    `requestedByEmail` TEXT,
                    `receptionStatus` TEXT NOT NULL,
                    `createdAtMillis` INTEGER NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
        }
    }

    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE loans ADD COLUMN lenderRating INTEGER")
            db.execSQL("ALTER TABLE loans ADD COLUMN borrowerRating INTEGER")
        }
    }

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
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
            .fallbackToDestructiveMigration()
            .build()
    }

    @Provides
    @Singleton
    fun provideLoanDao(database: MisPrestamosDatabase): LoanDao {
        return database.loanDao()
    }

    @Provides
    @Singleton
    fun provideCatalogDao(database: MisPrestamosDatabase): CatalogDao {
        return database.catalogDao()
    }
}
