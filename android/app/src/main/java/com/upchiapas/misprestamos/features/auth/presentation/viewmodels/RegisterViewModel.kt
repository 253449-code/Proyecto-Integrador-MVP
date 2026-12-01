package com.upchiapas.misprestamos.features.auth.presentation.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upchiapas.misprestamos.core.network.NetworkResult
import com.upchiapas.misprestamos.core.session.domain.model.UserRole
import com.upchiapas.misprestamos.features.auth.domain.usecase.RegisterUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RegisterUiState(
    val fullName: String = "",
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val role: UserRole = UserRole.PRESTAMISTA,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val authenticatedRole: UserRole? = null
)

@HiltViewModel
class RegisterViewModel @Inject constructor(
    private val registerUseCase: RegisterUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(RegisterUiState())
    val uiState: StateFlow<RegisterUiState> = _uiState.asStateFlow()

    fun onFullNameChange(value: String) {
        _uiState.update { it.copy(fullName = value, errorMessage = null) }
    }

    fun onEmailChange(value: String) {
        _uiState.update { it.copy(email = value, errorMessage = null) }
    }

    fun onPasswordChange(value: String) {
        _uiState.update { it.copy(password = value, errorMessage = null) }
    }

    fun onConfirmPasswordChange(value: String) {
        _uiState.update { it.copy(confirmPassword = value, errorMessage = null) }
    }

    fun onRoleChange(role: UserRole) {
        _uiState.update { it.copy(role = role, errorMessage = null) }
    }

    fun submit() {
        val state = _uiState.value
        when {
            state.fullName.isBlank() -> {
                _uiState.update { it.copy(errorMessage = "Ingresa tu nombre completo") }
                return
            }
            state.email.isBlank() || !state.email.contains("@") -> {
                _uiState.update { it.copy(errorMessage = "Ingresa un correo valido") }
                return
            }
            state.password.length < 6 -> {
                _uiState.update { it.copy(errorMessage = "La contrasena debe tener al menos 6 caracteres") }
                return
            }
            state.password != state.confirmPassword -> {
                _uiState.update { it.copy(errorMessage = "Las contrasenas no coinciden") }
                return
            }
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (
                val result = registerUseCase(
                    fullName = state.fullName,
                    email = state.email,
                    password = state.password,
                    role = state.role
                )
            ) {
                is NetworkResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            authenticatedRole = result.data.role
                        )
                    }
                }
                is NetworkResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun onNavigationConsumed() {
        _uiState.update { it.copy(authenticatedRole = null) }
    }
}
