package com.upchiapas.misprestamos.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "catalog_items")
data class CatalogItemEntity(
    @PrimaryKey
    val id: String,
    val title: String,
    val category: String,
    val condition: String,
    val specifications: String,
    val ownerId: String,
    val ownerName: String,
    val ownerEmail: String,
    val photoUri: String?,
    val locationLabel: String?,
    val latitude: Double?,
    val longitude: Double?,
    val availability: String,
    val requestedById: String?,
    val requestedByEmail: String?,
    val receptionStatus: String,
    val createdAtMillis: Long
)
