@file:OptIn(ExperimentalSerializationApi::class)

package com.upchiapas.misprestamos.features.catalog.data.remote.dto

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

@Serializable
data class CatalogItemDto(
    @JsonNames("_id", "itemId", "item_id")
    val id: String = "",
    val title: String = "",
    val category: String = "General",
    val condition: String = "Buen estado",
    val specifications: String = "",
    @JsonNames("owner_id")
    val ownerId: String = "",
    @JsonNames("owner_name")
    val ownerName: String = "",
    @JsonNames("owner_email")
    val ownerEmail: String = "",
    @JsonNames("photo_uri", "photoUrl", "photo_url")
    val photoUri: String? = null,
    @JsonNames("location_label")
    val locationLabel: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val availability: String = "AVAILABLE",
    @JsonNames("requested_by_id")
    val requestedById: String? = null,
    @JsonNames("requested_by_email")
    val requestedByEmail: String? = null,
    @JsonNames("reception_status")
    val receptionStatus: String = "PENDING",
    @JsonNames("created_at", "createdAt")
    val createdAt: String? = null,
    @JsonNames("created_at_millis")
    val createdAtMillis: Long? = null
)

@Serializable
data class CreateCatalogItemRequestDto(
    val title: String,
    val category: String,
    val condition: String,
    val specifications: String,
    val photoUri: String? = null,
    val locationLabel: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null
)

@Serializable
data class ApproveCatalogRequestDto(
    val promisedReturnDate: String? = null
)
