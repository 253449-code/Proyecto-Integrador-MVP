package com.upchiapas.misprestamos.features.auth.presentation.viewmodels

import com.upchiapas.misprestamos.core.network.NetworkResult
import com.upchiapas.misprestamos.core.session.domain.model.UserRole
import com.upchiapas.misprestamos.core.session.domain.model.UserSession
import com.upchiapas.misprestamos.features.auth.domain.model.AuthUser
import com.upchiapas.misprestamos.features.auth.domain.repository.AuthRepository
import com.upchiapas.misprestamos.features.auth.domain.usecase.RegisterUseCase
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
class RegisterViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private class FakeAuthRepository : AuthRepository {
        override suspend fun login(email: String, password: String): NetworkResult<UserSession> =
            throw NotImplementedError()

        override suspend fun register(
            fullName: String,
            email: String,
            password: String,
            role: UserRole
        ): NetworkResult<UserSession> {
            return NetworkResult.Success(
                UserSession(
                    token = "jwt-reg",
                    userId = "u-2",
                    fullName = fullName,
                    email = email,
                    role = role
                )
            )
        }

        override suspend fun getCurrentUser(): NetworkResult<AuthUser> = throw NotImplementedError()
        override suspend fun logout(): NetworkResult<Unit> = NetworkResult.Success(Unit)
    }

    @Test
    fun `submit valida campos y contrasenas coincidentes`() {
        val vm = RegisterViewModel(RegisterUseCase(FakeAuthRepository()))

        vm.submit()
        assertNotNull(vm.uiState.value.errorMessage)

        vm.onFullNameChange("Carlos")
        vm.onEmailChange("carlos@test.com")
        vm.onPasswordChange("123456")
        vm.onConfirmPasswordChange("000000")
        vm.submit()

        assertEquals("Las contrasenas no coinciden", vm.uiState.value.errorMessage)
        assertNull(vm.uiState.value.authenticatedRole)
    }

    @Test
    fun `submit valido registra y asigna authenticatedRole`() = runTest {
        val vm = RegisterViewModel(RegisterUseCase(FakeAuthRepository()))
        vm.onFullNameChange("Carlos")
        vm.onEmailChange("carlos@test.com")
        vm.onPasswordChange("123456")
        vm.onConfirmPasswordChange("123456")
        vm.onRoleChange(UserRole.PRESTATARIO)

        vm.submit()
        advanceUntilIdle()

        assertNull(vm.uiState.value.errorMessage)
        assertEquals(UserRole.PRESTATARIO, vm.uiState.value.authenticatedRole)
    }
}
