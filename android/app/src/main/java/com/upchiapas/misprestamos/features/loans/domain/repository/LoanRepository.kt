package com.upchiapas.misprestamos.features.loans.domain.repository

import com.upchiapas.misprestamos.core.network.NetworkResult
import com.upchiapas.misprestamos.features.loans.domain.model.Loan
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

interface LoanRepository {
    fun observeCachedLoans(): Flow<List<Loan>>
    suspend fun syncLoans(): NetworkResult<List<Loan>>
    suspend fun getLoanById(id: String): NetworkResult<Loan>
    suspend fun createLoan(
        itemName: String,
        description: String,
        borrowerName: String,
        borrowerEmail: String,
        loanDate: LocalDate,
        promisedReturnDate: LocalDate,
        photoUri: String?,
        latitude: Double?,
        longitude: Double?,
        notes: String
    ): NetworkResult<Loan>
    suspend fun updateLoan(
        id: String,
        itemName: String,
        description: String,
        borrowerName: String,
        borrowerEmail: String,
        promisedReturnDate: LocalDate,
        notes: String
    ): NetworkResult<Loan>
    suspend fun markAsReturned(
        id: String,
        actualReturnDate: LocalDate,
        latitude: Double?,
        longitude: Double?
    ): NetworkResult<Loan>
    suspend fun rateLoan(id: String, rating: Int): NetworkResult<Loan>
    suspend fun deleteLoan(id: String): NetworkResult<Unit>
}
