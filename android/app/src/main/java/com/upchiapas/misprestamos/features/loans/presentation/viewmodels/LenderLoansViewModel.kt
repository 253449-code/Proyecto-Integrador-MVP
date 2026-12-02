package com.upchiapas.misprestamos.features.loans.presentation.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upchiapas.misprestamos.core.network.NetworkResult
import com.upchiapas.misprestamos.core.notifications.DeviceRepository
import com.upchiapas.misprestamos.core.notifications.SyncEventBus
import com.upchiapas.misprestamos.core.notifications.SyncTopic
import com.upchiapas.misprestamos.core.session.domain.model.UserSession
import com.upchiapas.misprestamos.core.session.domain.repository.SessionRepository
import com.upchiapas.misprestamos.features.auth.domain.usecase.LogoutUseCase
import com.upchiapas.misprestamos.features.loans.domain.model.Loan
import com.upchiapas.misprestamos.features.loans.domain.model.LoanStatus
import com.upchiapas.misprestamos.features.loans.domain.usecase.ObserveCachedLoansUseCase
import com.upchiapas.misprestamos.features.loans.domain.usecase.SyncLoansUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject

data class LoansListUiState(
    val userName: String = "",
    val session: UserSession? = null,
    val fcmSynced: Boolean = false,
    val lastSyncedTime: String? = null,
    val loans: List<Loan> = emptyList(),
    val selectedStatus: LoanStatus? = null,
    val searchQuery: String = "",
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val loggedOut: Boolean = false
)

@HiltViewModel
class LenderLoansViewModel @Inject constructor(
    observeCachedLoansUseCase: ObserveCachedLoansUseCase,
    private val syncLoansUseCase: SyncLoansUseCase,
    private val logoutUseCase: LogoutUseCase,
    private val deviceRepository: DeviceRepository,
    private val syncEventBus: SyncEventBus,
    sessionRepository: SessionRepository
) : ViewModel() {

    private val filterState = MutableStateFlow(FilterState())
    private var silentSyncInProgress = false
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")

    val uiState: StateFlow<LoansListUiState> = combine(
        observeCachedLoansUseCase(),
        sessionRepository.sessionFlow,
        filterState
    ) { allLoans, session, filter ->
        val filtered = allLoans.filter { loan ->
            val matchesStatus = filter.selectedStatus == null || loan.status() == filter.selectedStatus
            val query = filter.searchQuery.trim()
            val matchesQuery = query.isBlank() ||
                loan.itemName.contains(query, ignoreCase = true) ||
                loan.borrowerName.contains(query, ignoreCase = true) ||
                loan.borrowerEmail.contains(query, ignoreCase = true)
            matchesStatus && matchesQuery
        }
        LoansListUiState(
            userName = session?.fullName.orEmpty(),
            session = session,
            fcmSynced = !deviceRepository.getSavedFcmToken().isNullOrBlank(),
            lastSyncedTime = filter.lastSyncedTime,
            loans = filtered,
            selectedStatus = filter.selectedStatus,
            searchQuery = filter.searchQuery,
            isRefreshing = filter.isRefreshing,
            errorMessage = filter.errorMessage,
            loggedOut = filter.loggedOut
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LoansListUiState(isRefreshing = true)
    )

    init {
        refresh()
        observeRealtimeEvents()
    }

    private fun observeRealtimeEvents() {
        viewModelScope.launch {
            syncEventBus.events
                .filter { it == SyncTopic.LOANS || it == SyncTopic.EXTENSIONS || it == SyncTopic.ALL }
                .collect { refreshSilently() }
        }
    }

    fun onStatusFilterSelected(status: LoanStatus?) {
        filterState.update { it.copy(selectedStatus = status) }
    }

    fun onSearchQueryChange(query: String) {
        filterState.update { it.copy(searchQuery = query) }
    }

    fun refresh() {
        viewModelScope.launch {
            filterState.update { it.copy(isRefreshing = true, errorMessage = null) }
            when (val result = syncLoansUseCase()) {
                is NetworkResult.Success -> {
                    filterState.update {
                        it.copy(
                            isRefreshing = false,
                            lastSyncedTime = LocalTime.now().format(timeFormatter)
                        )
                    }
                }
                is NetworkResult.Error -> {
                    filterState.update {
                        it.copy(isRefreshing = false, errorMessage = result.message)
                    }
                }
            }
        }
    }

    fun refreshSilently() {
        if (silentSyncInProgress || filterState.value.isRefreshing) return
        viewModelScope.launch {
            silentSyncInProgress = true
            try {
                when (syncLoansUseCase()) {
                    is NetworkResult.Success -> {
                        filterState.update {
                            it.copy(
                                lastSyncedTime = LocalTime.now().format(timeFormatter),
                                errorMessage = null
                            )
                        }
                    }
                    is NetworkResult.Error -> {
                        // Mantiene la cache local visible sin interrumpir al usuario
                    }
                }
            } finally {
                silentSyncInProgress = false
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            logoutUseCase()
            filterState.update { it.copy(loggedOut = true) }
        }
    }

    private data class FilterState(
        val selectedStatus: LoanStatus? = null,
        val searchQuery: String = "",
        val isRefreshing: Boolean = false,
        val lastSyncedTime: String? = null,
        val errorMessage: String? = null,
        val loggedOut: Boolean = false
    )
}
