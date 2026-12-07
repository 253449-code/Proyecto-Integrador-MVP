package com.upchiapas.misprestamos.core.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.upchiapas.misprestamos.core.session.domain.model.UserRole

private data class BottomNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector
)

@Composable
fun MainAppScreen(
    pendingTargetScreen: String? = null,
    onTargetScreenConsumed: () -> Unit = {},
    viewModel: MainViewModel = hiltViewModel()
) {
    val navController = rememberNavController()
    val session by viewModel.session.collectAsStateWithLifecycle()
    val isConnected by viewModel.isConnected.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    LaunchedEffect(Unit) {
        viewModel.unauthorizedEvents.collect {
            navController.navigate(Screen.Login.route) {
                popUpTo(0) { inclusive = true }
            }
            snackbarHostState.showSnackbar("Tu sesion expiro. Inicia sesion nuevamente")
        }
    }

    val homeRoute = if (session?.role == UserRole.PRESTAMISTA) {
        Screen.LenderLoans.route
    } else {
        Screen.BorrowerLoans.route
    }

    val bottomItems = remember(homeRoute) {
        listOf(
            BottomNavItem(homeRoute, "Prestamos", Icons.Default.Inventory2),
            BottomNavItem(Screen.Catalog.route, "Catalogo", Icons.Default.Storefront),
            BottomNavItem(Screen.Extensions.route, "Prorrogas", Icons.Default.Schedule),
            BottomNavItem(Screen.History.route, "Historial", Icons.Default.History),
            BottomNavItem(Screen.Contact.route, "Soporte", Icons.Default.Email)
        )
    }

    val showBottomBar = currentRoute in setOf(
        Screen.LenderLoans.route,
        Screen.BorrowerLoans.route,
        Screen.Catalog.route,
        Screen.Extensions.route,
        Screen.History.route,
        Screen.Contact.route
    )

    val isAuthenticatedRoute = session != null &&
        currentRoute != null &&
        currentRoute !in setOf(Screen.Splash.route, Screen.Login.route, Screen.Register.route)

    LaunchedEffect(pendingTargetScreen, isAuthenticatedRoute) {
        val target = pendingTargetScreen?.trim().orEmpty()
        if (target.isBlank() || !isAuthenticatedRoute) return@LaunchedEffect

        when {
            target == Screen.Extensions.route -> {
                navController.navigate(Screen.Extensions.route) { launchSingleTop = true }
            }
            target == Screen.Catalog.route -> {
                navController.navigate(Screen.Catalog.route) { launchSingleTop = true }
            }
            target == Screen.History.route -> {
                navController.navigate(Screen.History.route) { launchSingleTop = true }
            }
            target == Screen.Contact.route -> {
                navController.navigate(Screen.Contact.route) { launchSingleTop = true }
            }
            target.startsWith("loan_detail/") -> {
                val loanId = target.removePrefix("loan_detail/").trim()
                if (loanId.isNotBlank()) {
                    navController.navigate(Screen.LoanDetail.createRoute(loanId)) {
                        launchSingleTop = true
                    }
                }
            }
        }
        onTargetScreenConsumed()
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    bottomItems.forEach { item ->
                        NavigationBarItem(
                            selected = currentRoute == item.route,
                            onClick = {
                                navController.navigate(item.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(item.icon, contentDescription = item.label) },
                            label = { Text(item.label, maxLines = 1) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            AnimatedVisibility(visible = showBottomBar && !isConnected) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Sin conexion - mostrando datos guardados",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            AppNavHost(
                navController = navController,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
