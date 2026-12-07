package com.upchiapas.misprestamos.features.extensions.presentation.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upchiapas.misprestamos.core.hardware.actuator.domain.model.HapticPattern
import com.upchiapas.misprestamos.core.hardware.actuator.domain.repository.ActuatorRepository
import com.upchiapas.misprestamos.core.network.NetworkResult
import com.upchiapas.misprestamos.core.notifications.SyncEventBus
import com.upchiapas.misprestamos.core.notifications.SyncTopic
import com.upchiapas.misprestamos.core.session.domain.model.UserRole
import com.upchiapas.misprestamos.core.session.domain.repository.SessionRepository
import com.upchiapas.misprestamos.features.extensions.domain.model.LoanExtension
import com.upchiapas.misprestamos.features.extensions.domain.usecase.GetExtensionsUseCase
import com.upchiapas.misprestamos.features.extensions.domain.usecase.RespondExtensionUseCase
import com.upchiapas.misprestamos.features.loans.domain.usecase.SyncLoansUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ExtensionsUiState(
    val extensions: List<LoanExtension> = emptyList(),
    val userRole: UserRole = UserRole.PRESTATARIO,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val feedbackMessage: String? = null
)

@HiltViewModel
class ExtensionsViewModel @Inject constructor(
    private val getExtensionsUseCase: GetExtensionsUseCase,
    private val respondExtensionUseCase: RespondExtensionUseCase,
    private val syncLoansUseCase: SyncLoansUseCase,
    private val sessionRepository: SessionRepository,
    private val actuatorRepository: ActuatorRepository,
    private val syncEventBus: SyncEventBus
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExtensionsUiState(isLoading = true))
    val uiState: StateFlow<ExtensionsUiState> = _uiState.asStateFlow()
    private var silentSyncInProgress = false

    init {
        refresh()
        observeSyncEvents()
    }

    private fun observeSyncEvents() {
        viewModelScope.launch {
            syncEventBus.events
                .filter { it == SyncTopic.EXTENSIONS || it == SyncTopic.ALL }
                .collect { refreshSilently() }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            val role = sessionRepository.getSession()?.role ?: UserRole.PRESTATARIO
            _uiState.update { it.copy(isLoading = true, userRole = role, errorMessage = null) }
            when (val result = getExtensionsUseCase()) {
                is NetworkResult.Success -> {
                    _uiState.update { it.copy(isLoading = false, extensions = result.data) }
                }
                is NetworkResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = result.message) }
                }
            }
        }
    }

    fun refreshSilently() {
        if (silentSyncInProgress || _uiState.value.isLoading) return
        viewModelScope.launch {
            silentSyncInProgress = true
            try {
                val role = sessionRepository.getSession()?.role ?: _uiState.value.userRole
                when (val result = getExtensionsUseCase()) {
                    is NetworkResult.Success -> {
                        _uiState.update {
                            it.copy(
                                userRole = role,
                                extensions = result.data,
                                errorMessage = null
                            )
                        }
                    }
                    is NetworkResult.Error -> {
                        // Mantiene el estado actual durante polling silencioso
                    }
                }
            } finally {
                silentSyncInProgress = false
            }
        }
    }

    fun respond(extensionId: String, approve: Boolean, note: String? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = respondExtensionUseCase(extensionId, approve, note)) {
                is NetworkResult.Success -> {
                    actuatorRepository.trigger(HapticPattern.SinglePulse(50L))
                    if (approve) {
                        syncLoansUseCase()
                        syncEventBus.emit(SyncTopic.LOANS)
                        syncEventBus.emit(SyncTopic.HISTORY)
                    }
                    syncEventBus.emit(SyncTopic.EXTENSIONS)
                    _uiState.update { current ->
                        val updated = current.extensions.map { item ->
                            if (item.id == extensionId) result.data else item
                        }
                        current.copy(
                            isLoading = false,
                            extensions = updated,
                            feedbackMessage = if (approve) "Prorroga aprobada" else "Prorroga rechazada"
                        )
                    }
                }
                is NetworkResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = result.message) }
                }
            }
        }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }
}
