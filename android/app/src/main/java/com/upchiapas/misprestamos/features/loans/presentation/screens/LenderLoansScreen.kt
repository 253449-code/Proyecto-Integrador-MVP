package com.upchiapas.misprestamos.features.loans.presentation.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.upchiapas.misprestamos.features.auth.presentation.components.UserProfileDialog
import com.upchiapas.misprestamos.features.loans.domain.model.LoanStatus
import com.upchiapas.misprestamos.features.loans.presentation.components.LoanCard
import com.upchiapas.misprestamos.features.loans.presentation.viewmodels.LenderLoansViewModel
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LenderLoansScreen(
    onCreateLoan: () -> Unit,
    onLoanClick: (String) -> Unit,
    onLoggedOut: () -> Unit,
    viewModel: LenderLoansViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    var showProfileDialog by remember { mutableStateOf(false) }

    LaunchedEffect(state.loggedOut) {
        if (state.loggedOut) onLoggedOut()
    }

    // Respaldo de sincronizacion multi-usuario en primer plano (cada 12s y al reanudar)
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                viewModel.refreshSilently()
                delay(12_000L)
            }
        }
    }

    if (showProfileDialog) {
        UserProfileDialog(
            session = state.session,
            fcmSynced = state.fcmSynced,
            lastSyncedTime = state.lastSyncedTime,
            onDismiss = { showProfileDialog = false },
            onLogout = viewModel::logout
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Mis Prestamos")
                        if (state.userName.isNotBlank()) {
                            val syncSuffix = state.lastSyncedTime?.let { " | Sync $it" }.orEmpty()
                            Text(
                                text = "Prestamista - ${state.userName}$syncSuffix",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = viewModel::refresh) {
                        Icon(Icons.Default.Refresh, contentDescription = "Actualizar")
                    }
                    IconButton(onClick = { showProfileDialog = true }) {
                        Icon(Icons.Default.AccountCircle, contentDescription = "Mi perfil")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onCreateLoan) {
                Icon(Icons.Default.Add, contentDescription = "Nuevo prestamo")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (state.isRefreshing) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = viewModel::onSearchQueryChange,
                placeholder = { Text("Buscar por objeto o prestatario...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = state.selectedStatus == null,
                    onClick = { viewModel.onStatusFilterSelected(null) },
                    label = { Text("Todos") }
                )
                FilterChip(
                    selected = state.selectedStatus == LoanStatus.ACTIVO,
                    onClick = { viewModel.onStatusFilterSelected(LoanStatus.ACTIVO) },
                    label = { Text("Activos") }
                )
                FilterChip(
                    selected = state.selectedStatus == LoanStatus.VENCIDO,
                    onClick = { viewModel.onStatusFilterSelected(LoanStatus.VENCIDO) },
                    label = { Text("Vencidos") }
                )
                FilterChip(
                    selected = state.selectedStatus == LoanStatus.DEVUELTO,
                    onClick = { viewModel.onStatusFilterSelected(LoanStatus.DEVUELTO) },
                    label = { Text("Devueltos") }
                )
            }

            state.errorMessage?.let { error ->
                Text(
                    text = error,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            if (state.loans.isEmpty() && !state.isRefreshing) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No hay prestamos registrados con este filtro",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(state.loans, key = { it.id }) { loan ->
                        LoanCard(
                            loan = loan,
                            counterpartLabel = "Prestatario",
                            counterpartName = loan.borrowerName.ifBlank { loan.borrowerEmail },
                            onClick = { onLoanClick(loan.id) }
                        )
                    }
                }
            }
        }
    }
}
