package com.upchiapas.misprestamos.features.auth

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.upchiapas.misprestamos.core.network.NetworkResult
import com.upchiapas.misprestamos.core.session.domain.model.UserRole
import com.upchiapas.misprestamos.core.session.domain.model.UserSession
import com.upchiapas.misprestamos.features.auth.domain.model.AuthUser
import com.upchiapas.misprestamos.features.auth.domain.repository.AuthRepository
import com.upchiapas.misprestamos.features.auth.domain.usecase.LoginUseCase
import com.upchiapas.misprestamos.features.auth.presentation.screens.LoginScreen
import com.upchiapas.misprestamos.features.auth.presentation.viewmodels.LoginViewModel
import com.upchiapas.misprestamos.ui.theme.MisPrestamosTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class LoginScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val dummyRepo = object : AuthRepository {
        override suspend fun login(email: String, password: String): NetworkResult<UserSession> =
            NetworkResult.Error("Error")
        override suspend fun register(
            fullName: String,
            email: String,
            password: String,
            role: UserRole
        ): NetworkResult<UserSession> = NetworkResult.Error("Error")
        override suspend fun getCurrentUser(): NetworkResult<AuthUser> = NetworkResult.Error("Error")
        override suspend fun logout(): NetworkResult<Unit> = NetworkResult.Success(Unit)
    }

    @Test
    fun loginScreen_muestraCamposYValidacionAlEnviarVacio() {
        var registerClicked = false
        val viewModel = LoginViewModel(LoginUseCase(dummyRepo))

        composeTestRule.setContent {
            MisPrestamosTheme {
                LoginScreen(
                    onLoginSuccess = {},
                    onNavigateToRegister = { registerClicked = true },
                    viewModel = viewModel
                )
            }
        }

        composeTestRule.onNodeWithText("Correo electronico").assertIsDisplayed()
        composeTestRule.onNodeWithText("Iniciar sesion").performClick()
        composeTestRule.onNodeWithText("Ingresa tu correo y contrasena").assertIsDisplayed()

        composeTestRule.onNodeWithText("No tienes cuenta? Registrate aqui").performClick()
        assertTrue(registerClicked)
    }
}
