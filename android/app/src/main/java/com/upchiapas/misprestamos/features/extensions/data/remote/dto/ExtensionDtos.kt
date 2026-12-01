@file:OptIn(ExperimentalSerializationApi::class)

package com.upchiapas.misprestamos.features.extensions.data.remote.dto

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

@Serializable
data class LoanExtensionDto(
    @JsonNames("_id", "extensionId", "extension_id")
    val id: String = "",
    @JsonNames("loan_id")
    val loanId: String = "",
    @JsonNames("item_name", "loanItemName")
    val itemName: String = "",
    @JsonNames("requester_name", "borrowerName", "borrower_name")
    val requesterName: String = "",
    @JsonNames("requested_date", "newReturnDate", "new_return_date")
    val requestedDate: String = "",
    @JsonNames("motivo")
    val reason: String = "",
    @JsonNames("estado")
    val status: String = "PENDIENTE",
    @JsonNames("response_note", "note")
    val responseNote: String? = null,
    @JsonNames("created_at", "createdAt")
    val createdAt: String? = null,
    @JsonNames("created_at_millis")
    val createdAtMillis: Long? = null
)

@Serializable
data class RequestExtensionDto(
    val loanId: String,
    val requestedDate: String,
    val reason: String
)

@Serializable
data class RespondExtensionDto(
    val approve: Boolean,
    val status: String,
    val responseNote: String? = null
)
