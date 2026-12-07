package com.upchiapas.misprestamos.features.loans.presentation.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.upchiapas.misprestamos.core.session.domain.model.UserRole
import com.upchiapas.misprestamos.features.loans.domain.model.LoanStatus
import com.upchiapas.misprestamos.features.loans.presentation.components.LoanStatusBadge
import com.upchiapas.misprestamos.features.loans.presentation.viewmodels.LoanDetailViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoanDetailScreen(
    onBack: () -> Unit,
    onEditLoan: (String) -> Unit,
    viewModel: LoanDetailViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showExtensionDialog by remember { mutableStateOf(false) }

    LaunchedEffect(state.deleted) {
        if (state.deleted) onBack()
    }

    LaunchedEffect(state.feedbackMessage) {
        val message = state.feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearFeedback()
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Eliminar prestamo") },
            text = { Text("Esta accion eliminara el registro de forma permanente. Deseas continuar?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteLoan()
                    }
                ) {
                    Text("Eliminar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (showExtensionDialog && state.loan != null) {
        RequestExtensionDialog(
            initialDate = state.loan!!.promisedReturnDate.plusDays(7),
            onDismiss = { showExtensionDialog = false },
            onConfirm = { date, reason ->
                showExtensionDialog = false
                viewModel.requestExtension(requestedDate = date, reason = reason)
            }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Detalle del prestamo") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    val loan = state.loan
                    if (loan != null && state.userRole == UserRole.PRESTAMISTA) {
                        if (loan.status() != LoanStatus.DEVUELTO) {
                            IconButton(onClick = { onEditLoan(loan.id) }) {
                                Icon(Icons.Default.Edit, contentDescription = "Editar")
                            }
                        }
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(Icons.Default.Delete, contentDescription = "Eliminar")
                        }
                    }
                }
            )
        }
    ) { padding ->
        when {
            state.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
            state.loan == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = state.errorMessage ?: "No se encontro el prestamo",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            else -> {
                val loan = state.loan!!
                val status = loan.status()

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = loan.itemName,
                            style = MaterialTheme.typography.headlineSmall,
                            modifier = Modifier.weight(1f)
                        )
                        LoanStatusBadge(status = status)
                    }

                    loan.photoUri?.takeIf { it.isNotBlank() }?.let { uri ->
                        AsyncImage(
                            model = uri,
                            contentDescription = loan.itemName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                    }

                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DetailRow("Descripcion", loan.description.ifBlank { "Sin descripcion" })
                            HorizontalDivider()
                            DetailRow("Prestamista", loan.lenderName.ifBlank { loan.lenderId })
                            DetailRow("Prestatario", loan.borrowerName.ifBlank { loan.borrowerEmail })
                            DetailRow("Correo prestatario", loan.borrowerEmail)
                            HorizontalDivider()
                            DetailRow("Fecha de prestamo", loan.loanDate.toString())
                            DetailRow("Devolucion prometida", loan.promisedReturnDate.toString())
                            loan.actualReturnDate?.let {
                                DetailRow("Devuelto el", it.toString())
                            }
                            if (loan.latitude != null && loan.longitude != null) {
                                DetailRow(
                                    "Ubicacion",
                                    "%.5f, %.5f".format(loan.latitude, loan.longitude)
                                )
                            }
                            if (loan.returnLatitude != null && loan.returnLongitude != null) {
                                DetailRow(
                                    "Ubicacion de devolucion",
                                    "%.5f, %.5f".format(loan.returnLatitude, loan.returnLongitude)
                                )
                            }
                            if (loan.notes.isNotBlank()) {
                                HorizontalDivider()
                                DetailRow("Notas", loan.notes)
                            }
                        }
                    }

                    state.errorMessage?.let { error ->
                        Text(
                            text = error,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    if (status != LoanStatus.DEVUELTO) {
                        if (state.userRole == UserRole.PRESTAMISTA) {
                            Button(
                                onClick = viewModel::markAsReturned,
                                enabled = !state.isProcessingAction,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null)
                                Spacer(modifier = Modifier.padding(4.dp))
                                Text("Marcar como devuelto")
                            }
                        } else {
                            OutlinedButton(
                                onClick = { showExtensionDialog = true },
                                enabled = !state.isProcessingAction,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text("Solicitar prorroga")
                            }
                        }
                    } else {
                        val isLender = state.userRole == UserRole.PRESTAMISTA
                        val currentRating = if (isLender) loan.borrowerRating else loan.lenderRating
                        val targetLabel = if (isLender) {
                            "Calificar al prestatario (${loan.borrowerName.ifBlank { loan.borrowerEmail }})"
                        } else {
                            "Calificar al prestamista (${loan.lenderName.ifBlank { "Prestamista" }})"
                        }

                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = targetLabel,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    (1..5).forEach { stars ->
                                        val selected = currentRating != null && stars <= currentRating
                                        IconButton(
                                            enabled = !state.isProcessingAction,
                                            onClick = { viewModel.rateLoan(stars) }
                                        ) {
                                            Icon(
                                                imageVector = if (selected) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                                contentDescription = "$stars estrellas",
                                                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = currentRating?.let { "Tu calificacion: $it / 5 estrellas" }
                                        ?: "Toca una estrella para calificar este prestamo",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RequestExtensionDialog(
    initialDate: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate, String) -> Unit
) {
    var selectedDate by remember { mutableStateOf(initialDate) }
    var reason by remember { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        val initialMillis = selectedDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            selectedDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        }
                        showDatePicker = false
                    }
                ) { Text("Aceptar") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancelar") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Solicitar prorroga") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Nueva fecha: $selectedDate")
                }
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Motivo") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(selectedDate, reason) }) {
                Text("Enviar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
