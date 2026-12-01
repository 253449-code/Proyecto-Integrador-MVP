package com.upchiapas.misprestamos.features.loans.domain.usecase

import com.upchiapas.misprestamos.core.network.NetworkResult
import com.upchiapas.misprestamos.features.loans.domain.model.Loan
import com.upchiapas.misprestamos.features.loans.domain.repository.LoanRepository
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import javax.inject.Inject

class ObserveCachedLoansUseCase @Inject constructor(
    private val loanRepository: LoanRepository
) {
    operator fun invoke(): Flow<List<Loan>> = loanRepository.observeCachedLoans()
}

class SyncLoansUseCase @Inject constructor(
    private val loanRepository: LoanRepository
) {
    suspend operator fun invoke(): NetworkResult<List<Loan>> = loanRepository.syncLoans()
}

class GetLoanByIdUseCase @Inject constructor(
    private val loanRepository: LoanRepository
) {
    suspend operator fun invoke(id: String): NetworkResult<Loan> = loanRepository.getLoanById(id)
}

class CreateLoanUseCase @Inject constructor(
    private val loanRepository: LoanRepository
) {
    suspend operator fun invoke(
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
    ): NetworkResult<Loan> {
        return loanRepository.createLoan(
            itemName = itemName,
            description = description,
            borrowerName = borrowerName,
            borrowerEmail = borrowerEmail,
            loanDate = loanDate,
            promisedReturnDate = promisedReturnDate,
            photoUri = photoUri,
            latitude = latitude,
            longitude = longitude,
            notes = notes
        )
    }
}

class UpdateLoanUseCase @Inject constructor(
    private val loanRepository: LoanRepository
) {
    suspend operator fun invoke(
        id: String,
        itemName: String,
        description: String,
        borrowerName: String,
        borrowerEmail: String,
        promisedReturnDate: LocalDate,
        notes: String
    ): NetworkResult<Loan> {
        return loanRepository.updateLoan(
            id = id,
            itemName = itemName,
            description = description,
            borrowerName = borrowerName,
            borrowerEmail = borrowerEmail,
            promisedReturnDate = promisedReturnDate,
            notes = notes
        )
    }
}

class MarkLoanReturnedUseCase @Inject constructor(
    private val loanRepository: LoanRepository
) {
    suspend operator fun invoke(
        id: String,
        actualReturnDate: LocalDate = LocalDate.now(),
        latitude: Double? = null,
        longitude: Double? = null
    ): NetworkResult<Loan> {
        return loanRepository.markAsReturned(
            id = id,
            actualReturnDate = actualReturnDate,
            latitude = latitude,
            longitude = longitude
        )
    }
}

class DeleteLoanUseCase @Inject constructor(
    private val loanRepository: LoanRepository
) {
    suspend operator fun invoke(id: String): NetworkResult<Unit> = loanRepository.deleteLoan(id)
}
