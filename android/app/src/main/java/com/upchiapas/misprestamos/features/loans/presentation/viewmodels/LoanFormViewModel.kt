package com.upchiapas.misprestamos.features.loans.presentation.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upchiapas.misprestamos.core.hardware.actuator.domain.model.HapticPattern
import com.upchiapas.misprestamos.core.hardware.actuator.domain.repository.ActuatorRepository
import com.upchiapas.misprestamos.core.hardware.camera.domain.repository.CameraRepository
import com.upchiapas.misprestamos.core.hardware.gps.domain.repository.GpsRepository
import com.upchiapas.misprestamos.core.network.NetworkResult
import com.upchiapas.misprestamos.core.notifications.SyncEventBus
import com.upchiapas.misprestamos.core.notifications.SyncTopic
import com.upchiapas.misprestamos.features.loans.domain.usecase.CreateLoanUseCase
import com.upchiapas.misprestamos.features.loans.domain.usecase.GetLoanByIdUseCase
import com.upchiapas.misprestamos.features.loans.domain.usecase.UpdateLoanUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import javax.inject.Inject

data class LoanFormUiState(
    val loanId: String? = null,
    val itemName: String = "",
    val description: String = "",
    val borrowerName: String = "",
    val borrowerEmail: String = "",
    val loanDate: LocalDate = LocalDate.now(),
    val promisedReturnDate: LocalDate = LocalDate.now().plusDays(7),
    val photoUri: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val notes: String = "",
    val isLoading: Boolean = false,
    val isCapturingLocation: Boolean = false,
    val errorMessage: String? = null,
    val savedSuccessfully: Boolean = false
) {
    val isEditMode: Boolean get() = !loanId.isNullOrBlank()
}

@HiltViewModel
class LoanFormViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val getLoanByIdUseCase: GetLoanByIdUseCase,
    private val createLoanUseCase: CreateLoanUseCase,
    private val updateLoanUseCase: UpdateLoanUseCase,
    private val cameraRepository: CameraRepository,
    private val gpsRepository: GpsRepository,
    private val actuatorRepository: ActuatorRepository,
    private val syncEventBus: SyncEventBus
) : ViewModel() {

    private val editingLoanId: String? = savedStateHandle.get<String>("loanId")?.takeIf { it.isNotBlank() }

    private val _uiState = MutableStateFlow(LoanFormUiState(loanId = editingLoanId))
    val uiState: StateFlow<LoanFormUiState> = _uiState.asStateFlow()

    init {
        if (!editingLoanId.isNullOrBlank()) {
            loadLoanForEditing(editingLoanId)
        }
    }

    private fun loadLoanForEditing(id: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = getLoanByIdUseCase(id)) {
                is NetworkResult.Success -> {
                    val loan = result.data
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            itemName = loan.itemName,
                            description = loan.description,
                            borrowerName = loan.borrowerName,
                            borrowerEmail = loan.borrowerEmail,
                            loanDate = loan.loanDate,
                            promisedReturnDate = loan.promisedReturnDate,
                            photoUri = loan.photoUri,
                            latitude = loan.latitude,
                            longitude = loan.longitude,
                            notes = loan.notes
                        )
                    }
                }
                is NetworkResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = result.message) }
                }
            }
        }
    }

    fun onItemNameChange(value: String) = _uiState.update { it.copy(itemName = value, errorMessage = null) }
    fun onDescriptionChange(value: String) = _uiState.update { it.copy(description = value, errorMessage = null) }
    fun onBorrowerNameChange(value: String) = _uiState.update { it.copy(borrowerName = value, errorMessage = null) }
    fun onBorrowerEmailChange(value: String) = _uiState.update { it.copy(borrowerEmail = value, errorMessage = null) }
    fun onLoanDateChange(date: LocalDate) = _uiState.update { it.copy(loanDate = date, errorMessage = null) }
    fun onPromisedReturnDateChange(date: LocalDate) = _uiState.update { it.copy(promisedReturnDate = date, errorMessage = null) }
    fun onNotesChange(value: String) = _uiState.update { it.copy(notes = value, errorMessage = null) }

    fun prepareTempPhotoUri(): String? {
        if (!cameraRepository.isCameraAvailable()) {
            _uiState.update { it.copy(errorMessage = "Camara no disponible en este dispositivo") }
            return null
        }
        return cameraRepository.createTempPhotoUri().fold(
            onSuccess = { it.uri },
            onFailure = { error ->
                _uiState.update { it.copy(errorMessage = error.message ?: "No se pudo preparar la foto") }
                null
            }
        )
    }

    fun onPhotoCaptured(uri: String) {
        _uiState.update { it.copy(photoUri = uri, errorMessage = null) }
    }

    fun captureCurrentLocation() {
        viewModelScope.launch {
            _uiState.update { it.copy(isCapturingLocation = true, errorMessage = null) }
            val result = withTimeoutOrNull(12_000L) {
                gpsRepository.observeLocation(intervalMillis = 1500L).firstOrNull()
            }
            if (result == null) {
                _uiState.update {
                    it.copy(
                        isCapturingLocation = false,
                        errorMessage = "No se pudo obtener la senal GPS a tiempo"
                    )
                }
                return@launch
            }
            result.fold(
                onSuccess = { point ->
                    _uiState.update {
                        it.copy(
                            isCapturingLocation = false,
                            latitude = point.latitude,
                            longitude = point.longitude
                        )
                    }
                    actuatorRepository.trigger(HapticPattern.SinglePulse(40L))
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isCapturingLocation = false,
                            errorMessage = error.message ?: "No se pudo obtener la ubicacion"
                        )
                    }
                }
            )
        }
    }

    fun save() {
        val state = _uiState.value
        when {
            state.itemName.isBlank() -> {
                _uiState.update { it.copy(errorMessage = "Ingresa el nombre del objeto") }
                return
            }
            state.borrowerName.isBlank() -> {
                _uiState.update { it.copy(errorMessage = "Ingresa el nombre del prestatario") }
                return
            }
            state.borrowerEmail.isBlank() || !state.borrowerEmail.contains("@") -> {
                _uiState.update { it.copy(errorMessage = "Ingresa un correo valido del prestatario") }
                return
            }
            state.promisedReturnDate.isBefore(state.loanDate) -> {
                _uiState.update { it.copy(errorMessage = "La fecha de devolucion no puede ser anterior a la de prestamo") }
                return
            }
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = if (state.isEditMode) {
                updateLoanUseCase(
                    id = state.loanId!!,
                    itemName = state.itemName,
                    description = state.description,
                    borrowerName = state.borrowerName,
                    borrowerEmail = state.borrowerEmail,
                    promisedReturnDate = state.promisedReturnDate,
                    notes = state.notes
                )
            } else {
                createLoanUseCase(
                    itemName = state.itemName,
                    description = state.description,
                    borrowerName = state.borrowerName,
                    borrowerEmail = state.borrowerEmail,
                    loanDate = state.loanDate,
                    promisedReturnDate = state.promisedReturnDate,
                    photoUri = state.photoUri,
                    latitude = state.latitude,
                    longitude = state.longitude,
                    notes = state.notes
                )
            }

            when (result) {
                is NetworkResult.Success -> {
                    actuatorRepository.trigger(HapticPattern.SinglePulse(60L))
                    syncEventBus.emit(SyncTopic.LOANS)
                    _uiState.update { it.copy(isLoading = false, savedSuccessfully = true) }
                }
                is NetworkResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = result.message) }
                }
            }
        }
    }
}
