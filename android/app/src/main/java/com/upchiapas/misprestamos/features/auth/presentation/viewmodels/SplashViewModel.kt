package com.upchiapas.misprestamos.features.auth.presentation.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upchiapas.misprestamos.core.network.NetworkResult
import com.upchiapas.misprestamos.core.notifications.DeviceRepository
import com.upchiapas.misprestamos.core.session.domain.model.UserRole
import com.upchiapas.misprestamos.core.session.domain.repository.SessionRepository
import com.upchiapas.misprestamos.features.auth.domain.usecase.GetCurrentUserUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface SplashDestination {
    data object Loading : SplashDestination
    data object GoToLogin : SplashDestination
    data class GoToHome(val role: UserRole) : SplashDestination
}

@HiltViewModel
class SplashViewModel @Inject constructor(
    private val sessionRepository: SessionRepository,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val deviceRepository: DeviceRepository
) : ViewModel() {

    private val _destination = MutableStateFlow<SplashDestination>(SplashDestination.Loading)
    val destination: StateFlow<SplashDestination> = _destination.asStateFlow()

    init {
        resolveSession()
    }

    private fun resolveSession() {
        viewModelScope.launch {
            val savedSession = sessionRepository.getSession()
            if (savedSession == null) {
                _destination.value = SplashDestination.GoToLogin
                return@launch
            }

            when (val result = getCurrentUserUseCase()) {
                is NetworkResult.Success -> {
                    deviceRepository.syncCurrentDeviceToken()
                    _destination.value = SplashDestination.GoToHome(result.data.role)
                }
                is NetworkResult.Error -> {
                    if (result.isUnauthorized) {
                        sessionRepository.clearSession()
                        _destination.value = SplashDestination.GoToLogin
                    } else {
                        _destination.value = SplashDestination.GoToHome(savedSession.role)
                    }
                }
            }
        }
    }
}
