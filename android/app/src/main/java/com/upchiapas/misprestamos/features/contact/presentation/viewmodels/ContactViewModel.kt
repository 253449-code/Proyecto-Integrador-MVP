package com.upchiapas.misprestamos.features.contact.presentation.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upchiapas.misprestamos.core.hardware.actuator.domain.model.HapticPattern
import com.upchiapas.misprestamos.core.hardware.actuator.domain.repository.ActuatorRepository
import com.upchiapas.misprestamos.core.network.NetworkResult
import com.upchiapas.misprestamos.features.contact.domain.usecase.SendContactMessageUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ContactUiState(
    val subject: String = "",
    val message: String = "",
    val isSending: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null
)

@HiltViewModel
class ContactViewModel @Inject constructor(
    private val sendContactMessageUseCase: SendContactMessageUseCase,
    private val actuatorRepository: ActuatorRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ContactUiState())
    val uiState: StateFlow<ContactUiState> = _uiState.asStateFlow()

    fun onSubjectChange(value: String) {
        _uiState.update { it.copy(subject = value, errorMessage = null) }
    }

    fun onMessageChange(value: String) {
        _uiState.update { it.copy(message = value, errorMessage = null) }
    }

    fun send() {
        val state = _uiState.value
        if (state.subject.isBlank() || state.message.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Completa el asunto y el mensaje") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSending = true, errorMessage = null) }
            when (val result = sendContactMessageUseCase(state.subject, state.message)) {
                is NetworkResult.Success -> {
                    actuatorRepository.trigger(HapticPattern.SinglePulse(50L))
                    _uiState.update {
                        ContactUiState(successMessage = "Mensaje enviado correctamente")
                    }
                }
                is NetworkResult.Error -> {
                    _uiState.update { it.copy(isSending = false, errorMessage = result.message) }
                }
            }
        }
    }

    fun clearSuccess() {
        _uiState.update { it.copy(successMessage = null) }
    }
}
