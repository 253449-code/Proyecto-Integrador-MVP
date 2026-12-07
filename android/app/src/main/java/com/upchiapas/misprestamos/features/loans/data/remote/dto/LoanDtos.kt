@file:OptIn(ExperimentalSerializationApi::class)

package com.upchiapas.misprestamos.features.loans.data.remote.dto

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

@Serializable
data class LoanDto(
    @JsonNames("_id", "loanId", "loan_id")
    val id: String = "",
    @JsonNames("item_name", "objectName", "object_name", "name")
    val itemName: String = "",
    @JsonNames("descripcion")
    val description: String = "",
    @JsonNames("lender_id", "ownerId", "owner_id")
    val lenderId: String = "",
    @JsonNames("lender_name", "ownerName", "owner_name")
    val lenderName: String = "",
    @JsonNames("borrower_id")
    val borrowerId: String? = null,
    @JsonNames("borrower_name")
    val borrowerName: String = "",
    @JsonNames("borrower_email")
    val borrowerEmail: String = "",
    @JsonNames("loan_date")
    val loanDate: String = "",
    @JsonNames("promised_return_date", "dueDate", "due_date", "returnDate")
    val promisedReturnDate: String = "",
    @JsonNames("actual_return_date", "returnedAt", "returned_at")
    val actualReturnDate: String? = null,
    @JsonNames("photo_uri", "photoUrl", "photo_url", "imageUrl")
    val photoUri: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    @JsonNames("return_latitude")
    val returnLatitude: Double? = null,
    @JsonNames("return_longitude")
    val returnLongitude: Double? = null,
    @JsonNames("lender_rating")
    val lenderRating: Int? = null,
    @JsonNames("borrower_rating")
    val borrowerRating: Int? = null,
    @JsonNames("catalog_item_id")
    val catalogItemId: String? = null,
    @JsonNames("notas")
    val notes: String = "",
    @JsonNames("created_at", "createdAt")
    val createdAt: String? = null,
    @JsonNames("created_at_millis")
    val createdAtMillis: Long? = null
)

@Serializable
data class CreateLoanRequestDto(
    val itemName: String,
    val description: String,
    val borrowerName: String,
    val borrowerEmail: String,
    val loanDate: String,
    val promisedReturnDate: String,
    val photoUri: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val notes: String = ""
)

@Serializable
data class UpdateLoanRequestDto(
    val itemName: String,
    val description: String,
    val borrowerName: String,
    val borrowerEmail: String,
    val promisedReturnDate: String,
    val notes: String = ""
)

@Serializable
data class ReturnLoanRequestDto(
    val actualReturnDate: String,
    val latitude: Double? = null,
    val longitude: Double? = null
)

@Serializable
data class RateLoanRequestDto(
    val rating: Int
)
