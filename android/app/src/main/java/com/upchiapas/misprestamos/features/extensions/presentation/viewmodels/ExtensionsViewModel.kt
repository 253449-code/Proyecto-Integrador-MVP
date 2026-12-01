package com.upchiapas.misprestamos.features.extensions.presentation.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upchiapas.misprestamos.core.hardware.actuator.domain.model.HapticPattern
import com.upchiapas.misprestamos.core.hardware.actuator.domain.repository.ActuatorRepository
import com.upchiapas.misprestamos.core.network.NetworkResult
import com.upchiapas.misprestamos.core.session.domain.model.UserRole
import com.upchiapas.misprestamos.core.session.domain.repository.SessionRepository
import com.upchiapas.misprestamos.features.extensions.domain.model.LoanExtension
import com.upchiapas.misprestamos.features.extensions.domain.usecase.GetExtensionsUseCase
import com.upchiapas.misprestamos.features.extensions.domain.usecase.RespondExtensionUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
    private val sessionRepository: SessionRepository,
    private val actuatorRepository: ActuatorRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExtensionsUiState(isLoading = true))
    val uiState: StateFlow<ExtensionsUiState> = _uiState.asStateFlow()

    init {
        refresh()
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

    fun respond(extensionId: String, approve: Boolean, note: String? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = respondExtensionUseCase(extensionId, approve, note)) {
                is NetworkResult.Success -> {
                    actuatorRepository.trigger(HapticPattern.SinglePulse(50L))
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
