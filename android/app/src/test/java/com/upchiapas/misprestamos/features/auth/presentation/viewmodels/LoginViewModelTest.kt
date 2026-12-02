package com.upchiapas.misprestamos.features.auth.presentation.viewmodels

import com.upchiapas.misprestamos.core.network.NetworkResult
import com.upchiapas.misprestamos.core.session.domain.model.UserRole
import com.upchiapas.misprestamos.core.session.domain.model.UserSession
import com.upchiapas.misprestamos.features.auth.domain.model.AuthUser
import com.upchiapas.misprestamos.features.auth.domain.repository.AuthRepository
import com.upchiapas.misprestamos.features.auth.domain.usecase.LoginUseCase
import com.upchiapas.misprestamos.util.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private class FakeAuthRepository : AuthRepository {
        var shouldFail = false

        override suspend fun login(email: String, password: String): NetworkResult<UserSession> {
            return if (shouldFail) {
                NetworkResult.Error("Credenciales incorrectas", statusCode = 401)
            } else {
                NetworkResult.Success(
                    UserSession(
                        token = "token-ok",
                        userId = "u-1",
                        fullName = "Usuario Prueba",
                        email = email,
                        role = UserRole.PRESTAMISTA
                    )
                )
            }
        }

        override suspend fun register(
            fullName: String,
            email: String,
            password: String,
            role: UserRole
        ): NetworkResult<UserSession> = throw NotImplementedError()

        override suspend fun getCurrentUser(): NetworkResult<AuthUser> = throw NotImplementedError()
        override suspend fun logout(): NetworkResult<Unit> = NetworkResult.Success(Unit)
    }

    @Test
    fun `submit con campos vacios muestra error de validacion`() {
        val viewModel = LoginViewModel(LoginUseCase(FakeAuthRepository()))

        viewModel.submit()

        assertNotNull(viewModel.uiState.value.errorMessage)
        assertNull(viewModel.uiState.value.authenticatedRole)
    }

    @Test
    fun `submit con credenciales validas autentica y asigna rol`() = runTest {
        val viewModel = LoginViewModel(LoginUseCase(FakeAuthRepository()))
        viewModel.onEmailChange("hola@gmail.com")
        viewModel.onPasswordChange("123456")

        viewModel.submit()
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.errorMessage)
        assertEquals(UserRole.PRESTAMISTA, viewModel.uiState.value.authenticatedRole)
    }
}
