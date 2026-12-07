package com.upchiapas.misprestamos.features.loans.presentation.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upchiapas.misprestamos.core.hardware.actuator.domain.model.HapticPattern
import com.upchiapas.misprestamos.core.hardware.actuator.domain.repository.ActuatorRepository
import com.upchiapas.misprestamos.core.hardware.gps.domain.repository.GpsRepository
import com.upchiapas.misprestamos.core.network.NetworkResult
import com.upchiapas.misprestamos.core.notifications.SyncEventBus
import com.upchiapas.misprestamos.core.notifications.SyncTopic
import com.upchiapas.misprestamos.core.session.domain.model.UserRole
import com.upchiapas.misprestamos.core.session.domain.repository.SessionRepository
import com.upchiapas.misprestamos.features.extensions.domain.usecase.RequestExtensionUseCase
import com.upchiapas.misprestamos.features.loans.domain.model.Loan
import com.upchiapas.misprestamos.features.loans.domain.usecase.DeleteLoanUseCase
import com.upchiapas.misprestamos.features.loans.domain.usecase.GetLoanByIdUseCase
import com.upchiapas.misprestamos.features.loans.domain.usecase.MarkLoanReturnedUseCase
import com.upchiapas.misprestamos.features.loans.domain.repository.LoanRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import javax.inject.Inject

data class LoanDetailUiState(
    val loan: Loan? = null,
    val userRole: UserRole = UserRole.PRESTATARIO,
    val isLoading: Boolean = true,
    val isProcessingAction: Boolean = false,
    val errorMessage: String? = null,
    val feedbackMessage: String? = null,
    val deleted: Boolean = false
)

@HiltViewModel
class LoanDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val getLoanByIdUseCase: GetLoanByIdUseCase,
    private val markLoanReturnedUseCase: MarkLoanReturnedUseCase,
    private val deleteLoanUseCase: DeleteLoanUseCase,
    private val requestExtensionUseCase: RequestExtensionUseCase,
    private val loanRepository: LoanRepository,
    private val sessionRepository: SessionRepository,
    private val actuatorRepository: ActuatorRepository,
    private val gpsRepository: GpsRepository,
    private val syncEventBus: SyncEventBus
) : ViewModel() {

    private val loanId: String = checkNotNull(savedStateHandle.get<String>("loanId"))

    private val _uiState = MutableStateFlow(LoanDetailUiState())
    val uiState: StateFlow<LoanDetailUiState> = _uiState.asStateFlow()

    init {
        loadDetail()
        observeSyncEvents()
    }

    private fun observeSyncEvents() {
        viewModelScope.launch {
            syncEventBus.events
                .filter { it == SyncTopic.LOANS || it == SyncTopic.EXTENSIONS || it == SyncTopic.ALL }
                .collect { loadDetail() }
        }
    }

    fun loadDetail() {
        viewModelScope.launch {
            val role = sessionRepository.getSession()?.role ?: UserRole.PRESTATARIO
            _uiState.update { it.copy(isLoading = true, userRole = role, errorMessage = null) }
            when (val result = getLoanByIdUseCase(loanId)) {
                is NetworkResult.Success -> {
                    _uiState.update { it.copy(isLoading = false, loan = result.data) }
                }
                is NetworkResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = result.message) }
                }
            }
        }
    }

    fun markAsReturned() {
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessingAction = true, errorMessage = null) }
            val location = if (gpsRepository.isGpsAvailable()) {
                withTimeoutOrNull(5_000L) {
                    runCatching { gpsRepository.observeLocation(1500L).first().getOrNull() }.getOrNull()
                }
            } else {
                null
            }

            when (
                val result = markLoanReturnedUseCase(
                    id = loanId,
                    actualReturnDate = LocalDate.now(),
                    latitude = location?.latitude,
                    longitude = location?.longitude
                )
            ) {
                is NetworkResult.Success -> {
                    actuatorRepository.trigger(HapticPattern.SinglePulse(70L))
                    syncEventBus.emit(SyncTopic.LOANS)
                    syncEventBus.emit(SyncTopic.HISTORY)
                    syncEventBus.emit(SyncTopic.CATALOG)
                    _uiState.update {
                        it.copy(
                            isProcessingAction = false,
                            loan = result.data,
                            feedbackMessage = "Prestamo marcado como devuelto"
                        )
                    }
                }
                is NetworkResult.Error -> {
                    _uiState.update {
                        it.copy(isProcessingAction = false, errorMessage = result.message)
                    }
                }
            }
        }
    }

    fun deleteLoan() {
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessingAction = true, errorMessage = null) }
            when (val result = deleteLoanUseCase(loanId)) {
                is NetworkResult.Success -> {
                    actuatorRepository.trigger(HapticPattern.SinglePulse(50L))
                    syncEventBus.emit(SyncTopic.LOANS)
                    syncEventBus.emit(SyncTopic.HISTORY)
                    _uiState.update { it.copy(isProcessingAction = false, deleted = true) }
                }
                is NetworkResult.Error -> {
                    _uiState.update {
                        it.copy(isProcessingAction = false, errorMessage = result.message)
                    }
                }
            }
        }
    }

    fun requestExtension(requestedDate: LocalDate, reason: String) {
        if (reason.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Indica el motivo de la prorroga") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessingAction = true, errorMessage = null) }
            when (
                val result = requestExtensionUseCase(
                    loanId = loanId,
                    requestedDate = requestedDate,
                    reason = reason
                )
            ) {
                is NetworkResult.Success -> {
                    actuatorRepository.trigger(HapticPattern.SinglePulse(50L))
                    syncEventBus.emit(SyncTopic.EXTENSIONS)
                    _uiState.update {
                        it.copy(
                            isProcessingAction = false,
                            feedbackMessage = "Solicitud de prorroga enviada"
                        )
                    }
                }
                is NetworkResult.Error -> {
                    _uiState.update {
                        it.copy(isProcessingAction = false, errorMessage = result.message)
                    }
                }
            }
        }
    }

    fun rateLoan(rating: Int) {
        if (rating !in 1..5) return
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessingAction = true, errorMessage = null) }
            when (val result = loanRepository.rateLoan(loanId, rating)) {
                is NetworkResult.Success -> {
                    actuatorRepository.trigger(HapticPattern.SinglePulse(50L))
                    syncEventBus.emit(SyncTopic.LOANS)
                    syncEventBus.emit(SyncTopic.HISTORY)
                    _uiState.update {
                        it.copy(
                            isProcessingAction = false,
                            loan = result.data,
                            feedbackMessage = "Calificacion de $rating estrellas guardada"
                        )
                    }
                }
                is NetworkResult.Error -> {
                    _uiState.update {
                        it.copy(isProcessingAction = false, errorMessage = result.message)
                    }
                }
            }
        }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }
}
