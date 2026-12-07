package com.upchiapas.misprestamos.features.catalog.domain.model

enum class CatalogAvailability(val raw: String, val label: String) {
    AVAILABLE("AVAILABLE", "Disponible"),
    REQUESTED("REQUESTED", "Solicitado"),
    ON_LOAN("ON_LOAN", "En prestamo");

    companion object {
        fun fromRaw(value: String?): CatalogAvailability =
            entries.firstOrNull { it.raw.equals(value, ignoreCase = true) } ?: AVAILABLE
    }
}

enum class ReceptionStatus(val raw: String, val label: String) {
    PENDING("PENDING", "Recepcion pendiente"),
    CONFIRMED("CONFIRMED", "Recepcion confirmada");

    companion object {
        fun fromRaw(value: String?): ReceptionStatus =
            entries.firstOrNull { it.raw.equals(value, ignoreCase = true) } ?: PENDING
    }
}

data class CatalogItem(
    val id: String,
    val title: String,
    val category: String,
    val condition: String,
    val specifications: String,
    val ownerName: String,
    val ownerEmail: String,
    val photoUri: String? = null,
    val locationLabel: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val availability: CatalogAvailability = CatalogAvailability.AVAILABLE,
    val requestedByEmail: String? = null,
    val receptionStatus: ReceptionStatus = ReceptionStatus.PENDING,
    val ownerId: String = "",
    val requestedById: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    fun canBeRequestedBy(currentUserEmail: String?): Boolean {
        val normalizedUser = currentUserEmail?.trim()?.lowercase() ?: return false
        val normalizedOwner = ownerEmail.trim().lowercase()
        return availability == CatalogAvailability.AVAILABLE && normalizedUser != normalizedOwner
    }

    fun canConfirmReceptionBy(currentUserEmail: String?): Boolean {
        val normalizedUser = currentUserEmail?.trim()?.lowercase() ?: return false
        val requester = requestedByEmail?.trim()?.lowercase() ?: return false
        return availability == CatalogAvailability.ON_LOAN &&
            receptionStatus == ReceptionStatus.PENDING &&
            normalizedUser == requester
    }
}
