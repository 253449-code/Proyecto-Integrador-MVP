package com.upchiapas.misprestamos.features.catalog.data.remote.mapper

import com.upchiapas.misprestamos.core.database.entity.CatalogItemEntity
import com.upchiapas.misprestamos.core.network.JsonParsers
import com.upchiapas.misprestamos.features.catalog.data.remote.dto.CatalogItemDto
import com.upchiapas.misprestamos.features.catalog.domain.model.CatalogAvailability
import com.upchiapas.misprestamos.features.catalog.domain.model.CatalogItem
import com.upchiapas.misprestamos.features.catalog.domain.model.ReceptionStatus

fun CatalogItemDto.toDomain(): CatalogItem {
    return CatalogItem(
        id = id,
        title = title,
        category = category,
        condition = condition,
        specifications = specifications,
        ownerId = ownerId,
        ownerName = ownerName,
        ownerEmail = ownerEmail,
        photoUri = JsonParsers.resolveMediaUrl(photoUri),
        locationLabel = locationLabel,
        latitude = latitude,
        longitude = longitude,
        availability = CatalogAvailability.fromRaw(availability),
        requestedById = requestedById,
        requestedByEmail = requestedByEmail,
        receptionStatus = ReceptionStatus.fromRaw(receptionStatus),
        createdAtMillis = JsonParsers.parseTimestampMillis(createdAt, createdAtMillis)
    )
}

fun CatalogItem.toEntity(): CatalogItemEntity {
    return CatalogItemEntity(
        id = id,
        title = title,
        category = category,
        condition = condition,
        specifications = specifications,
        ownerId = ownerId,
        ownerName = ownerName,
        ownerEmail = ownerEmail,
        photoUri = JsonParsers.resolveMediaUrl(photoUri),
        locationLabel = locationLabel,
        latitude = latitude,
        longitude = longitude,
        availability = availability.raw,
        requestedById = requestedById,
        requestedByEmail = requestedByEmail,
        receptionStatus = receptionStatus.raw,
        createdAtMillis = createdAtMillis
    )
}

fun CatalogItemEntity.toDomain(): CatalogItem {
    return CatalogItem(
        id = id,
        title = title,
        category = category,
        condition = condition,
        specifications = specifications,
        ownerId = ownerId,
        ownerName = ownerName,
        ownerEmail = ownerEmail,
        photoUri = JsonParsers.resolveMediaUrl(photoUri),
        locationLabel = locationLabel,
        latitude = latitude,
        longitude = longitude,
        availability = CatalogAvailability.fromRaw(availability),
        requestedById = requestedById,
        requestedByEmail = requestedByEmail,
        receptionStatus = ReceptionStatus.fromRaw(receptionStatus),
        createdAtMillis = createdAtMillis
    )
}
