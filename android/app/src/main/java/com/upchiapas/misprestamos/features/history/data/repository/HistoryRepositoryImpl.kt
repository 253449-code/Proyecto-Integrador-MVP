package com.upchiapas.misprestamos.features.history.data.repository

import com.upchiapas.misprestamos.core.database.dao.LoanDao
import com.upchiapas.misprestamos.core.network.ApiErrorMapper
import com.upchiapas.misprestamos.core.network.JsonParsers
import com.upchiapas.misprestamos.core.network.NetworkResult
import com.upchiapas.misprestamos.features.history.data.remote.api.HistoryApi
import com.upchiapas.misprestamos.features.history.data.remote.dto.LoanStatisticsDto
import com.upchiapas.misprestamos.features.history.data.remote.mapper.toDomain
import com.upchiapas.misprestamos.features.history.domain.model.LoanStatistics
import com.upchiapas.misprestamos.features.history.domain.repository.HistoryRepository
import com.upchiapas.misprestamos.features.loans.data.remote.dto.LoanDto
import com.upchiapas.misprestamos.features.loans.data.remote.mapper.toDomain
import com.upchiapas.misprestamos.features.loans.data.remote.mapper.toEntity
import com.upchiapas.misprestamos.features.loans.domain.model.Loan
import com.upchiapas.misprestamos.features.loans.domain.model.LoanStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HistoryRepositoryImpl @Inject constructor(
    private val historyApi: HistoryApi,
    private val loanDao: LoanDao,
    private val apiErrorMapper: ApiErrorMapper,
    private val json: Json
) : HistoryRepository {

    override fun observeReturnedLoans(): Flow<List<Loan>> {
        return loanDao.observeReturnedLoans().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override suspend fun syncHistory(): NetworkResult<List<Loan>> {
        return try {
            val raw = historyApi.getHistory()
            val dtos = JsonParsers.decodeList<LoanDto>(json, raw, "history", "loans", "data")
            val loans = dtos.map { it.toDomain() }
            if (loans.isNotEmpty()) {
                loanDao.upsertAll(loans.map { it.toEntity() })
            }
            NetworkResult.Success(loans)
        } catch (t: Throwable) {
            apiErrorMapper.map(t)
        }
    }

    override suspend fun getStatistics(): NetworkResult<LoanStatistics> {
        return try {
            val raw = historyApi.getStatistics()
            val dto = JsonParsers.decodeObject<LoanStatisticsDto>(json, raw, "stats", "statistics", "data")
            NetworkResult.Success(dto.toDomain())
        } catch (t: Throwable) {
            val cached = loanDao.getAllLoansOnce().map { it.toDomain() }
            if (cached.isNotEmpty()) {
                NetworkResult.Success(
                    LoanStatistics(
                        activeCount = cached.count { it.status() == LoanStatus.ACTIVO },
                        overdueCount = cached.count { it.status() == LoanStatus.VENCIDO },
                        returnedCount = cached.count { it.status() == LoanStatus.DEVUELTO }
                    )
                )
            } else {
                apiErrorMapper.map(t)
            }
        }
    }
}
