package com.upchiapas.misprestamos.features.contact.presentation.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upchiapas.misprestamos.core.hardware.actuator.domain.model.HapticPattern
import com.upchiapas.misprestamos.core.hardware.actuator.domain.repository.ActuatorRepository
import com.upchiapas.misprestamos.core.network.NetworkResult
import com.upchiapas.misprestamos.core.notifications.SyncEventBus
import com.upchiapas.misprestamos.core.notifications.SyncTopic
import com.upchiapas.misprestamos.features.contact.domain.model.ContactTicket
import com.upchiapas.misprestamos.features.contact.domain.usecase.DeleteContactMessageUseCase
import com.upchiapas.misprestamos.features.contact.domain.usecase.GetContactMessagesUseCase
import com.upchiapas.misprestamos.features.contact.domain.usecase.SendContactMessageUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ContactUiState(
    val subject: String = "",
    val message: String = "",
    val tickets: List<ContactTicket> = emptyList(),
    val isLoadingTickets: Boolean = false,
    val isSending: Boolean = false,
    val deletingTicketId: String? = null,
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val emailStatusMessage: String? = null,
    val emailSent: Boolean? = null
)

@HiltViewModel
class ContactViewModel @Inject constructor(
    private val sendContactMessageUseCase: SendContactMessageUseCase,
    private val getContactMessagesUseCase: GetContactMessagesUseCase,
    private val deleteContactMessageUseCase: DeleteContactMessageUseCase,
    private val actuatorRepository: ActuatorRepository,
    private val syncEventBus: SyncEventBus
) : ViewModel() {

    private val _uiState = MutableStateFlow(ContactUiState())
    val uiState: StateFlow<ContactUiState> = _uiState.asStateFlow()
    private var silentSyncInProgress = false

    init {
        loadMessages()
        observeRealtimeEvents()
    }

    private fun observeRealtimeEvents() {
        viewModelScope.launch {
            syncEventBus.events
                .filter { it == SyncTopic.SUPPORT || it == SyncTopic.ALL }
                .collect { loadMessagesSilently() }
        }
    }

    fun onSubjectChange(value: String) {
        _uiState.update { it.copy(subject = value, errorMessage = null, emailStatusMessage = null, emailSent = null) }
    }

    fun onMessageChange(value: String) {
        _uiState.update { it.copy(message = value, errorMessage = null, emailStatusMessage = null, emailSent = null) }
    }

    fun loadMessages() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingTickets = true) }
            when (val result = getContactMessagesUseCase()) {
                is NetworkResult.Success -> {
                    _uiState.update {
                        it.copy(isLoadingTickets = false, tickets = result.data)
                    }
                }
                is NetworkResult.Error -> {
                    _uiState.update { it.copy(isLoadingTickets = false) }
                }
            }
        }
    }

    fun loadMessagesSilently() {
        if (silentSyncInProgress || _uiState.value.isLoadingTickets) return
        viewModelScope.launch {
            silentSyncInProgress = true
            try {
                when (val result = getContactMessagesUseCase()) {
                    is NetworkResult.Success -> {
                        _uiState.update { it.copy(tickets = result.data) }
                    }
                    is NetworkResult.Error -> {
                        // Sin interrupcion en polling silencioso
                    }
                }
            } finally {
                silentSyncInProgress = false
            }
        }
    }

    fun send() {
        val state = _uiState.value
        if (state.isSending) return
        if (state.subject.isBlank() || state.message.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Completa el asunto y el mensaje") }
            return
        }
        if (state.message.trim().length < 10) {
            _uiState.update { it.copy(errorMessage = "El mensaje debe tener al menos 10 caracteres") }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(isSending = true, errorMessage = null, emailStatusMessage = null, emailSent = null)
            }
            when (val result = sendContactMessageUseCase(state.subject, state.message)) {
                is NetworkResult.Success -> {
                    val sendResult = result.data
                    actuatorRepository.trigger(HapticPattern.SinglePulse(50L))
                    _uiState.update {
                        it.copy(
                            subject = "",
                            message = "",
                            isSending = false,
                            successMessage = sendResult.message,
                            emailStatusMessage = sendResult.message,
                            emailSent = sendResult.emailSent
                        )
                    }
                    syncEventBus.emit(SyncTopic.SUPPORT)
                    loadMessages()
                }
                is NetworkResult.Error -> {
                    _uiState.update { it.copy(isSending = false, errorMessage = result.message) }
                }
            }
        }
    }

    fun deleteMessage(ticketId: String) {
        if (_uiState.value.deletingTicketId != null) return
        viewModelScope.launch {
            _uiState.update { it.copy(deletingTicketId = ticketId, errorMessage = null) }
            when (val result = deleteContactMessageUseCase(ticketId)) {
                is NetworkResult.Success -> {
                    actuatorRepository.trigger(HapticPattern.SinglePulse(35L))
                    _uiState.update { state ->
                        state.copy(
                            tickets = state.tickets.filterNot { it.id == ticketId },
                            deletingTicketId = null,
                            successMessage = "Mensaje eliminado"
                        )
                    }
                    syncEventBus.emit(SyncTopic.SUPPORT)
                }
                is NetworkResult.Error -> {
                    _uiState.update {
                        it.copy(deletingTicketId = null, errorMessage = result.message)
                    }
                }
            }
        }
    }

    fun clearSuccess() {
        _uiState.update { it.copy(successMessage = null) }
    }
}
