package com.upchiapas.misprestamos.core.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.upchiapas.misprestamos.core.session.domain.model.UserRole
import com.upchiapas.misprestamos.features.auth.presentation.screens.LoginScreen
import com.upchiapas.misprestamos.features.auth.presentation.screens.RegisterScreen
import com.upchiapas.misprestamos.features.auth.presentation.screens.SplashScreen
import com.upchiapas.misprestamos.features.catalog.presentation.screens.CatalogScreen
import com.upchiapas.misprestamos.features.contact.presentation.screens.ContactScreen
import com.upchiapas.misprestamos.features.extensions.presentation.screens.ExtensionsScreen
import com.upchiapas.misprestamos.features.history.presentation.screens.HistoryScreen
import com.upchiapas.misprestamos.features.loans.presentation.screens.BorrowerLoansScreen
import com.upchiapas.misprestamos.features.loans.presentation.screens.LenderLoansScreen
import com.upchiapas.misprestamos.features.loans.presentation.screens.LoanDetailScreen
import com.upchiapas.misprestamos.features.loans.presentation.screens.LoanFormScreen

@Composable
fun AppNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    startDestination: String = Screen.Splash.route
) {
    val navigateToRoleHome: (UserRole) -> Unit = { role ->
        val target = if (role == UserRole.PRESTAMISTA) {
            Screen.LenderLoans.route
        } else {
            Screen.BorrowerLoans.route
        }
        navController.navigate(target) {
            popUpTo(0) { inclusive = true }
        }
    }

    val navigateToLoginClearingStack: () -> Unit = {
        navController.navigate(Screen.Login.route) {
            popUpTo(0) { inclusive = true }
        }
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier
    ) {
        composable(Screen.Splash.route) {
            SplashScreen(
                onNavigateToLogin = navigateToLoginClearingStack,
                onNavigateToHome = navigateToRoleHome
            )
        }

        composable(Screen.Login.route) {
            LoginScreen(
                onLoginSuccess = navigateToRoleHome,
                onNavigateToRegister = { navController.navigate(Screen.Register.route) }
            )
        }

        composable(Screen.Register.route) {
            RegisterScreen(
                onRegisterSuccess = navigateToRoleHome,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Screen.LenderLoans.route) {
            LenderLoansScreen(
                onCreateLoan = { navController.navigate(Screen.LoanForm.createRoute()) },
                onLoanClick = { id -> navController.navigate(Screen.LoanDetail.createRoute(id)) },
                onLoggedOut = navigateToLoginClearingStack
            )
        }

        composable(Screen.BorrowerLoans.route) {
            BorrowerLoansScreen(
                onLoanClick = { id -> navController.navigate(Screen.LoanDetail.createRoute(id)) },
                onLoggedOut = navigateToLoginClearingStack
            )
        }

        composable(
            route = Screen.LoanForm.route,
            arguments = listOf(
                navArgument("loanId") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            )
        ) {
            LoanFormScreen(
                onSaved = { navController.popBackStack() },
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = Screen.LoanDetail.route,
            arguments = listOf(
                navArgument("loanId") {
                    type = NavType.StringType
                }
            )
        ) {
            LoanDetailScreen(
                onBack = { navController.popBackStack() },
                onEditLoan = { id -> navController.navigate(Screen.LoanForm.createRoute(id)) }
            )
        }

        composable(Screen.Extensions.route) {
            ExtensionsScreen()
        }

        composable(Screen.History.route) {
            HistoryScreen(
                onLoanClick = { id -> navController.navigate(Screen.LoanDetail.createRoute(id)) }
            )
        }

        composable(Screen.Catalog.route) {
            CatalogScreen()
        }

        composable(Screen.Contact.route) {
            ContactScreen()
        }
    }
}
