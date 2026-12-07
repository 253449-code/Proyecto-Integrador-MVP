package com.upchiapas.misprestamos.features.loans.domain.model

import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class Loan(
    val id: String,
    val itemName: String,
    val description: String,
    val lenderId: String,
    val lenderName: String,
    val borrowerId: String?,
    val borrowerName: String,
    val borrowerEmail: String,
    val loanDate: LocalDate,
    val promisedReturnDate: LocalDate,
    val actualReturnDate: LocalDate?,
    val photoUri: String?,
    val latitude: Double?,
    val longitude: Double?,
    val notes: String,
    val createdAtMillis: Long,
    val returnLatitude: Double? = null,
    val returnLongitude: Double? = null,
    val lenderRating: Int? = null,
    val borrowerRating: Int? = null
) {
    fun status(referenceDate: LocalDate = LocalDate.now()): LoanStatus {
        return when {
            actualReturnDate != null -> LoanStatus.DEVUELTO
            promisedReturnDate.isBefore(referenceDate) -> LoanStatus.VENCIDO
            else -> LoanStatus.ACTIVO
        }
    }

    fun daysRemaining(referenceDate: LocalDate = LocalDate.now()): Long {
        return ChronoUnit.DAYS.between(referenceDate, promisedReturnDate)
    }
}
