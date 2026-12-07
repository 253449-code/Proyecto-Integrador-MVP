package com.upchiapas.misprestamos.features.catalog.presentation.screens

import android.Manifest
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import coil.compose.AsyncImage
import com.upchiapas.misprestamos.features.catalog.domain.model.CatalogAvailability
import com.upchiapas.misprestamos.features.catalog.domain.model.CatalogItem
import com.upchiapas.misprestamos.features.catalog.domain.model.ReceptionStatus
import com.upchiapas.misprestamos.features.catalog.presentation.CatalogViewModel
import com.upchiapas.misprestamos.ui.theme.StatusActiveColor
import com.upchiapas.misprestamos.ui.theme.StatusOverdueColor
import com.upchiapas.misprestamos.ui.theme.TertiaryLight
import kotlinx.coroutines.delay
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogScreen(
    viewModel: CatalogViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val items by viewModel.filteredItems.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showPublishDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.publishSuccessEvents.collect {
            showPublishDialog = false
        }
    }

    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                viewModel.refreshSilently()
                delay(12_000L)
            }
        }
    }

    if (showPublishDialog) {
        PublishCatalogItemDialog(
            isPublishing = state.isPublishing,
            isCapturingLocation = state.isCapturingLocation,
            latitude = state.draftLatitude,
            longitude = state.draftLongitude,
            errorMessage = state.errorMessage,
            preparePhotoUri = viewModel::prepareTempPhotoUri,
            onRequestLocation = viewModel::captureDraftLocation,
            onDismiss = {
                if (!state.isPublishing) {
                    viewModel.clearDraftLocation()
                    showPublishDialog = false
                }
            },
            onPublish = { title, category, condition, specifications, photoUri, locationLabel ->
                viewModel.publishCatalogItem(
                    title = title,
                    category = category,
                    condition = condition,
                    specifications = specifications,
                    photoUri = photoUri,
                    locationLabel = locationLabel
                )
            }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Catalogo compartido") },
                actions = {
                    IconButton(onClick = viewModel::refresh) {
                        Icon(Icons.Default.Refresh, contentDescription = "Actualizar")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showPublishDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "Publicar articulo")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (state.isLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = viewModel::onSearchQueryChange,
                placeholder = { Text("Buscar por articulo, categoria o dueno...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !state.onlyAvailable,
                    onClick = { viewModel.onToggleOnlyAvailable(false) },
                    label = { Text("Todos") }
                )
                FilterChip(
                    selected = state.onlyAvailable,
                    onClick = { viewModel.onToggleOnlyAvailable(true) },
                    label = { Text("Solo disponibles") }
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

            if (items.isEmpty() && !state.isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No hay articulos en el catalogo con este filtro",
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
                    items(items, key = { it.id }) { item ->
                        CatalogItemCard(
                            item = item,
                            currentUserEmail = state.currentUserEmail,
                            onRequest = { viewModel.requestItem(item.id) },
                            onApprove = {
                                viewModel.approveRequest(
                                    itemId = item.id,
                                    promisedReturnDate = LocalDate.now().plusDays(7).toString()
                                )
                            },
                            onReject = { viewModel.rejectRequest(item.id) },
                            onConfirmReception = { viewModel.confirmReception(item.id) },
                            onDelete = { viewModel.deleteItem(item.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CatalogItemCard(
    item: CatalogItem,
    currentUserEmail: String?,
    onRequest: () -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onConfirmReception: () -> Unit,
    onDelete: () -> Unit
) {
    val isOwner = currentUserEmail != null && item.ownerEmail.equals(currentUserEmail, ignoreCase = true)
    val badgeColor = when (item.availability) {
        CatalogAvailability.AVAILABLE -> StatusActiveColor
        CatalogAvailability.REQUESTED -> TertiaryLight
        CatalogAvailability.ON_LOAN -> StatusOverdueColor
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = badgeColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = item.availability.label,
                        color = badgeColor,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                if (isOwner) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Eliminar articulo",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            item.photoUri?.takeIf { it.isNotBlank() }?.let { uri ->
                AsyncImage(
                    model = uri,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            }

            Text(
                text = "${item.category} | Estado: ${item.condition}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = item.specifications,
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = "Propietario: ${item.ownerName}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            item.locationLabel?.takeIf { it.isNotBlank() }?.let { location ->
                Text(
                    text = "Ubicacion: $location",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (item.availability == CatalogAvailability.ON_LOAN) {
                Text(
                    text = item.receptionStatus.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (item.receptionStatus == ReceptionStatus.CONFIRMED) {
                        StatusActiveColor
                    } else {
                        TertiaryLight
                    }
                )
            }

            when {
                item.canBeRequestedBy(currentUserEmail) -> {
                    Button(
                        onClick = onRequest,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Solicitar prestamo")
                    }
                }
                isOwner && item.availability == CatalogAvailability.REQUESTED -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onApprove,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Aprobar solicitud (${item.requestedByEmail.orEmpty()})")
                        }
                        OutlinedButton(
                            onClick = onReject,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Rechazar solicitud")
                        }
                    }
                }
                item.canConfirmReceptionBy(currentUserEmail) -> {
                    Button(
                        onClick = onConfirmReception,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Confirmar recepcion")
                    }
                }
            }
        }
    }
}

@Composable
private fun PublishCatalogItemDialog(
    isPublishing: Boolean,
    isCapturingLocation: Boolean,
    latitude: Double?,
    longitude: Double?,
    errorMessage: String?,
    preparePhotoUri: () -> String?,
    onRequestLocation: () -> Unit,
    onDismiss: () -> Unit,
    onPublish: (String, String, String, String, String?, String?) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Herramientas") }
    var condition by remember { mutableStateOf("Buen estado") }
    var specifications by remember { mutableStateOf("") }
    var locationLabel by remember { mutableStateOf("") }
    var photoUri by remember { mutableStateOf<String?>(null) }
    var pendingUri by remember { mutableStateOf<String?>(null) }
    var localError by remember { mutableStateOf<String?>(null) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val captured = pendingUri
        if (success && !captured.isNullOrBlank()) {
            photoUri = captured
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val uriString = preparePhotoUri()
            if (uriString != null) {
                pendingUri = uriString
                takePictureLauncher.launch(Uri.parse(uriString))
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            onRequestLocation()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Publicar articulo") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Titulo") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Categoria") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = condition,
                    onValueChange = { condition = it },
                    label = { Text("Condicion") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = specifications,
                    onValueChange = { specifications = it },
                    label = { Text("Especificaciones") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = locationLabel,
                    onValueChange = { locationLabel = it },
                    label = { Text("Lugar de entrega (opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null)
                        Spacer(modifier = Modifier.size(4.dp))
                        Text("Foto")
                    }
                    OutlinedButton(
                        onClick = {
                            locationPermissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        },
                        enabled = !isCapturingLocation,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.LocationOn, contentDescription = null)
                        Spacer(modifier = Modifier.size(4.dp))
                        Text(if (isCapturingLocation) "GPS..." else "GPS")
                    }
                }

                if (latitude != null && longitude != null) {
                    Text(
                        text = "GPS: %.5f, %.5f".format(latitude, longitude),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                photoUri?.let { uri ->
                    AsyncImage(
                        model = uri,
                        contentDescription = "Vista previa",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )
                }

                val displayError = localError ?: errorMessage
                displayError?.let { err ->
                    Text(
                        text = err,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                if (isPublishing) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isPublishing,
                onClick = {
                    if (title.isBlank() || specifications.isBlank()) {
                        localError = "Completa el titulo y las especificaciones del articulo"
                        return@TextButton
                    }
                    localError = null
                    onPublish(
                        title,
                        category,
                        condition,
                        specifications,
                        photoUri,
                        locationLabel
                    )
                }
            ) {
                Text(if (isPublishing) "Publicando..." else "Publicar")
            }
        },
        dismissButton = {
            TextButton(
                enabled = !isPublishing,
                onClick = onDismiss
            ) {
                Text("Cancelar")
            }
        }
    )
}
