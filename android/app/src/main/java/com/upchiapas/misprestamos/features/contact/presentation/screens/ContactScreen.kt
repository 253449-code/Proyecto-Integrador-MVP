package com.upchiapas.misprestamos.features.contact.presentation.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.upchiapas.misprestamos.R
import com.upchiapas.misprestamos.features.contact.domain.model.ContactTicket
import com.upchiapas.misprestamos.features.contact.presentation.components.ContactFormCard
import com.upchiapas.misprestamos.features.contact.presentation.components.ContactSupportActionsCard
import com.upchiapas.misprestamos.features.contact.presentation.components.ContactTicketCard
import com.upchiapas.misprestamos.features.contact.presentation.viewmodels.ContactViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactScreen(
    viewModel: ContactViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var ticketPendingDelete by remember { mutableStateOf<ContactTicket?>(null) }
    val supportEmail = stringResource(R.string.support_email)
    val supportPhone = stringResource(R.string.support_phone)
    val supportPhoneDisplay = stringResource(R.string.support_phone_display)
    val supportWhatsApp = stringResource(R.string.support_whatsapp_number)

    LaunchedEffect(state.successMessage) {
        val message = state.successMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearSuccess()
    }

    // Respaldo de sincronizacion multi-usuario en primer plano
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                viewModel.loadMessagesSilently()
                delay(12_000L)
            }
        }
    }

    ticketPendingDelete?.let { ticket ->
        AlertDialog(
            onDismissRequest = { ticketPendingDelete = null },
            title = { Text("Eliminar mensaje") },
            text = {
                Text("¿Deseas eliminar \"${ticket.subject}\" de tu historial de mensajes enviados?")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteMessage(ticket.id)
                        ticketPendingDelete = null
                    }
                ) {
                    Text("Eliminar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { ticketPendingDelete = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Contacto y soporte") },
                actions = {
                    IconButton(onClick = viewModel::loadMessages) {
                        Icon(Icons.Default.Refresh, contentDescription = "Actualizar mensajes")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (state.isLoadingTickets) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "contact_actions") {
                    ContactSupportActionsCard(
                        supportEmail = supportEmail,
                        supportPhoneDisplay = supportPhoneDisplay,
                        onEmailClick = {
                            openEmailSupport(context, supportEmail) { msg ->
                                coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                            }
                        },
                        onPhoneClick = {
                            openPhoneDialer(context, supportPhone) { msg ->
                                coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                            }
                        },
                        onWhatsAppClick = {
                            openWhatsAppSupport(context, supportWhatsApp) { msg ->
                                coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                            }
                        }
                    )
                }

                item(key = "contact_form") {
                    ContactFormCard(
                        subject = state.subject,
                        message = state.message,
                        isSending = state.isSending,
                        errorMessage = state.errorMessage,
                        emailStatusMessage = state.emailStatusMessage,
                        emailSent = state.emailSent,
                        onSubjectChange = viewModel::onSubjectChange,
                        onMessageChange = viewModel::onMessageChange,
                        onSend = viewModel::send
                    )
                }

                item(key = "tickets_header") {
                    Text(
                        text = "Mis mensajes enviados (${state.tickets.size})",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                if (state.tickets.isEmpty() && !state.isLoadingTickets) {
                    item(key = "empty_tickets") {
                        Text(
                            text = "Aun no has enviado mensajes de soporte",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(state.tickets, key = { it.id }) { ticket ->
                        ContactTicketCard(
                            ticket = ticket,
                            isDeleting = state.deletingTicketId == ticket.id,
                            onDeleteClick = { ticketPendingDelete = ticket }
                        )
                    }
                }
            }
        }
    }
}

private fun openEmailSupport(
    context: Context,
    email: String,
    onError: (String) -> Unit
) {
    val intent = Intent(Intent.ACTION_SENDTO).apply {
        data = Uri.parse("mailto:$email")
        putExtra(Intent.EXTRA_SUBJECT, "Soporte Mis Prestamos")
    }
    runCatching {
        context.startActivity(intent)
    }.onFailure {
        onError("No se encontro una aplicacion de correo instalada")
    }
}

private fun openPhoneDialer(
    context: Context,
    phone: String,
    onError: (String) -> Unit
) {
    val intent = Intent(Intent.ACTION_DIAL).apply {
        data = Uri.parse("tel:$phone")
    }
    runCatching {
        context.startActivity(intent)
    }.onFailure {
        onError("No se encontro una aplicacion de telefono disponible")
    }
}

private fun openWhatsAppSupport(
    context: Context,
    whatsappNumber: String,
    onError: (String) -> Unit
) {
    val message = Uri.encode("Hola, necesito soporte con Mis Prestamos.")
    val waUri = Uri.parse("https://wa.me/$whatsappNumber?text=$message")
    val directIntent = Intent(Intent.ACTION_VIEW, waUri).apply {
        setPackage("com.whatsapp")
    }
    val launchedDirect = runCatching { context.startActivity(directIntent) }.isSuccess
    if (launchedDirect) return

    val fallbackIntent = Intent(Intent.ACTION_VIEW, waUri)
    runCatching {
        context.startActivity(fallbackIntent)
    }.onFailure {
        onError("WhatsApp no esta instalado en este dispositivo")
    }
}
