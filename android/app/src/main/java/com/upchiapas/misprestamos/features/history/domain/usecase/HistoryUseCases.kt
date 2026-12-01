package com.upchiapas.misprestamos.features.history.domain.usecase

import com.upchiapas.misprestamos.core.network.NetworkResult
import com.upchiapas.misprestamos.features.history.domain.model.LoanStatistics
import com.upchiapas.misprestamos.features.history.domain.repository.HistoryRepository
import com.upchiapas.misprestamos.features.loans.domain.model.Loan
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ObserveReturnedLoansUseCase @Inject constructor(
    private val historyRepository: HistoryRepository
) {
    operator fun invoke(): Flow<List<Loan>> = historyRepository.observeReturnedLoans()
}

class SyncHistoryUseCase @Inject constructor(
    private val historyRepository: HistoryRepository
) {
    suspend operator fun invoke(): NetworkResult<List<Loan>> = historyRepository.syncHistory()
}

class GetLoanStatisticsUseCase @Inject constructor(
    private val historyRepository: HistoryRepository
) {
    suspend operator fun invoke(): NetworkResult<LoanStatistics> = historyRepository.getStatistics()
}
