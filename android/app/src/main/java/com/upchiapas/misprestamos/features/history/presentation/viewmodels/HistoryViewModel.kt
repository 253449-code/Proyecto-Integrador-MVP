package com.upchiapas.misprestamos.features.history.presentation.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upchiapas.misprestamos.core.network.NetworkResult
import com.upchiapas.misprestamos.features.history.domain.model.LoanStatistics
import com.upchiapas.misprestamos.features.history.domain.usecase.GetLoanStatisticsUseCase
import com.upchiapas.misprestamos.features.history.domain.usecase.ObserveReturnedLoansUseCase
import com.upchiapas.misprestamos.features.history.domain.usecase.SyncHistoryUseCase
import com.upchiapas.misprestamos.features.loans.domain.model.Loan
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HistoryUiState(
    val returnedLoans: List<Loan> = emptyList(),
    val statistics: LoanStatistics = LoanStatistics(0, 0, 0),
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

@HiltViewModel
class HistoryViewModel @Inject constructor(
    observeReturnedLoansUseCase: ObserveReturnedLoansUseCase,
    private val syncHistoryUseCase: SyncHistoryUseCase,
    private val getLoanStatisticsUseCase: GetLoanStatisticsUseCase
) : ViewModel() {

    private val localState = MutableStateFlow(LocalState())

    val uiState: StateFlow<HistoryUiState> = combine(
        observeReturnedLoansUseCase(),
        localState
    ) { returnedLoans, local ->
        HistoryUiState(
            returnedLoans = returnedLoans,
            statistics = local.statistics,
            isLoading = local.isLoading,
            errorMessage = local.errorMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HistoryUiState(isLoading = true)
    )

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            localState.update { it.copy(isLoading = true, errorMessage = null) }
            val historyResult = syncHistoryUseCase()
            val statsResult = getLoanStatisticsUseCase()

            val error = when {
                historyResult is NetworkResult.Error -> historyResult.message
                statsResult is NetworkResult.Error -> statsResult.message
                else -> null
            }
            val stats = (statsResult as? NetworkResult.Success)?.data ?: localState.value.statistics

            localState.update {
                it.copy(
                    isLoading = false,
                    statistics = stats,
                    errorMessage = error
                )
            }
        }
    }

    private data class LocalState(
        val statistics: LoanStatistics = LoanStatistics(0, 0, 0),
        val isLoading: Boolean = false,
        val errorMessage: String? = null
    )
}
