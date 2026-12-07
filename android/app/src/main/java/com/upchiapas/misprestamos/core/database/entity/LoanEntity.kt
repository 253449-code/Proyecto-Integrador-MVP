package com.upchiapas.misprestamos.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "loans")
data class LoanEntity(
    @PrimaryKey
    val id: String,
    val itemName: String,
    val description: String,
    val lenderId: String,
    val lenderName: String,
    val borrowerId: String?,
    val borrowerName: String,
    val borrowerEmail: String,
    val loanDateIso: String,
    val promisedReturnDateIso: String,
    val actualReturnDateIso: String?,
    val photoUri: String?,
    val latitude: Double?,
    val longitude: Double?,
    val returnLatitude: Double? = null,
    val returnLongitude: Double? = null,
    val lenderRating: Int? = null,
    val borrowerRating: Int? = null,
    val notes: String,
    val createdAtMillis: Long
)
