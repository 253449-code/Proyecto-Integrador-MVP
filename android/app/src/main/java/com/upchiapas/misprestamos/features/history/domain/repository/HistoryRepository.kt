package com.upchiapas.misprestamos.features.history.domain.repository

import com.upchiapas.misprestamos.core.network.NetworkResult
import com.upchiapas.misprestamos.features.history.domain.model.LoanStatistics
import com.upchiapas.misprestamos.features.loans.domain.model.Loan
import kotlinx.coroutines.flow.Flow

interface HistoryRepository {
    fun observeReturnedLoans(): Flow<List<Loan>>
    suspend fun syncHistory(): NetworkResult<List<Loan>>
    suspend fun getStatistics(): NetworkResult<LoanStatistics>
}
