package com.upchiapas.misprestamos.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.upchiapas.misprestamos.core.database.dao.CatalogDao
import com.upchiapas.misprestamos.core.database.dao.LoanDao
import com.upchiapas.misprestamos.core.database.entity.CatalogItemEntity
import com.upchiapas.misprestamos.core.database.entity.LoanEntity

@Database(
    entities = [LoanEntity::class, CatalogItemEntity::class],
    version = 2,
    exportSchema = false
)
abstract class MisPrestamosDatabase : RoomDatabase() {
    abstract fun loanDao(): LoanDao
    abstract fun catalogDao(): CatalogDao
}
