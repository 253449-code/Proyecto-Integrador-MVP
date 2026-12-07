package com.upchiapas.misprestamos.features.catalog.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upchiapas.misprestamos.core.hardware.camera.domain.repository.CameraRepository
import com.upchiapas.misprestamos.core.hardware.gps.domain.repository.GpsRepository
import com.upchiapas.misprestamos.core.network.NetworkResult
import com.upchiapas.misprestamos.core.notifications.SyncEventBus
import com.upchiapas.misprestamos.core.notifications.SyncTopic
import com.upchiapas.misprestamos.core.session.domain.model.UserRole
import com.upchiapas.misprestamos.core.session.domain.model.UserSession
import com.upchiapas.misprestamos.core.session.domain.repository.SessionRepository
import com.upchiapas.misprestamos.features.catalog.data.CatalogRepository
import com.upchiapas.misprestamos.features.catalog.domain.model.CatalogAvailability
import com.upchiapas.misprestamos.features.catalog.domain.model.CatalogItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

data class CatalogUiState(
    val searchQuery: String = "",
    val onlyAvailable: Boolean = false,
    val currentUserEmail: String? = null,
    val currentUserName: String? = null,
    val userRole: UserRole = UserRole.PRESTATARIO,
    val isLoading: Boolean = false,
    val isPublishing: Boolean = false,
    val isCapturingLocation: Boolean = false,
    val draftLatitude: Double? = null,
    val draftLongitude: Double? = null,
    val errorMessage: String? = null
)

@HiltViewModel
class CatalogViewModel @Inject constructor(
    private val catalogRepository: CatalogRepository,
    private val sessionRepository: SessionRepository,
    private val cameraRepository: CameraRepository,
    private val gpsRepository: GpsRepository,
    private val syncEventBus: SyncEventBus
) : ViewModel() {

    private val filterState = MutableStateFlow(CatalogUiState(isLoading = true))
    private var silentSyncInProgress = false

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _publishSuccessEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val publishSuccessEvents: SharedFlow<Unit> = _publishSuccessEvents.asSharedFlow()

    val session: StateFlow<UserSession?> = sessionRepository.sessionFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val uiState: StateFlow<CatalogUiState> = combine(
        filterState,
        sessionRepository.sessionFlow
    ) { state, activeSession ->
        state.copy(
            currentUserEmail = activeSession?.email ?: state.currentUserEmail,
            currentUserName = activeSession?.fullName ?: state.currentUserName,
            userRole = activeSession?.role ?: state.userRole
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CatalogUiState(isLoading = true))

    val filteredItems: StateFlow<List<CatalogItem>> = combine(
        catalogRepository.items,
        uiState
    ) { items, state ->
        val query = state.searchQuery.trim().lowercase()
        items.filter { item ->
            val matchesAvailability = !state.onlyAvailable ||
                item.availability == CatalogAvailability.AVAILABLE
            val matchesQuery = query.isBlank() ||
                item.title.lowercase().contains(query) ||
                item.category.lowercase().contains(query) ||
                item.specifications.lowercase().contains(query) ||
                item.ownerName.lowercase().contains(query)
            matchesAvailability && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        refresh()
        observeRealtimeEvents()
    }

    private fun observeRealtimeEvents() {
        viewModelScope.launch {
            syncEventBus.events
                .filter { it == SyncTopic.CATALOG || it == SyncTopic.LOANS || it == SyncTopic.ALL }
                .collect { refreshSilently() }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            filterState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = catalogRepository.syncCatalog()) {
                is NetworkResult.Success -> {
                    filterState.update { it.copy(isLoading = false) }
                }
                is NetworkResult.Error -> {
                    filterState.update { it.copy(isLoading = false, errorMessage = result.message) }
                }
            }
        }
    }

    fun refreshSilently() {
        if (silentSyncInProgress || filterState.value.isLoading) return
        viewModelScope.launch {
            silentSyncInProgress = true
            try {
                catalogRepository.syncCatalog()
            } finally {
                silentSyncInProgress = false
            }
        }
    }

    fun onSearchQueryChange(query: String) {
        filterState.update { it.copy(searchQuery = query) }
    }

    fun onToggleOnlyAvailable(onlyAvailable: Boolean) {
        filterState.update { it.copy(onlyAvailable = onlyAvailable) }
    }

    fun prepareTempPhotoUri(): String? {
        if (!cameraRepository.isCameraAvailable()) {
            _events.tryEmit("Camara no disponible en este dispositivo")
            return null
        }
        return cameraRepository.createTempPhotoUri().fold(
            onSuccess = { it.uri },
            onFailure = { error ->
                _events.tryEmit(error.message ?: "No se pudo preparar la camara")
                null
            }
        )
    }

    fun captureDraftLocation() {
        viewModelScope.launch {
            filterState.update { it.copy(isCapturingLocation = true) }
            val result = withTimeoutOrNull(12_000L) {
                gpsRepository.observeLocation(1500L).firstOrNull()
            }
            if (result == null) {
                filterState.update { it.copy(isCapturingLocation = false) }
                _events.tryEmit("No se pudo obtener la senal GPS a tiempo")
                return@launch
            }
            result.fold(
                onSuccess = { point ->
                    filterState.update {
                        it.copy(
                            isCapturingLocation = false,
                            draftLatitude = point.latitude,
                            draftLongitude = point.longitude
                        )
                    }
                },
                onFailure = { error ->
                    filterState.update { it.copy(isCapturingLocation = false) }
                    _events.tryEmit(error.message ?: "No se pudo obtener la ubicacion")
                }
            )
        }
    }

    fun clearDraftLocation() {
        filterState.update { it.copy(draftLatitude = null, draftLongitude = null) }
    }

    fun publishCatalogItem(
        title: String,
        category: String,
        condition: String,
        specifications: String,
        photoUri: String?,
        locationLabel: String?
    ) {
        if (filterState.value.isPublishing) return
        if (title.isBlank() || specifications.isBlank()) {
            _events.tryEmit("Completa el titulo y las especificaciones del articulo")
            return
        }
        viewModelScope.launch {
            val state = filterState.value
            filterState.update { it.copy(isLoading = true, isPublishing = true, errorMessage = null) }
            when (
                val result = catalogRepository.publishItem(
                    title = title,
                    category = category,
                    condition = condition,
                    specifications = specifications,
                    photoUri = photoUri,
                    locationLabel = locationLabel,
                    latitude = state.draftLatitude,
                    longitude = state.draftLongitude
                )
            ) {
                is NetworkResult.Success -> {
                    filterState.update {
                        it.copy(
                            isLoading = false,
                            isPublishing = false,
                            draftLatitude = null,
                            draftLongitude = null
                        )
                    }
                    _publishSuccessEvents.tryEmit(Unit)
                    _events.tryEmit("Articulo '${result.data.title}' publicado en el catalogo")
                    refreshSilently()
                }
                is NetworkResult.Error -> {
                    filterState.update {
                        it.copy(
                            isLoading = false,
                            isPublishing = false,
                            errorMessage = result.message
                        )
                    }
                    _events.tryEmit(result.message)
                }
            }
        }
    }

    fun requestItem(itemId: String) {
        viewModelScope.launch {
            filterState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = catalogRepository.requestItem(itemId)) {
                is NetworkResult.Success -> {
                    filterState.update { it.copy(isLoading = false) }
                    _events.tryEmit("Solicitud enviada para '${result.data.title}'")
                    refreshSilently()
                }
                is NetworkResult.Error -> {
                    filterState.update { it.copy(isLoading = false, errorMessage = result.message) }
                    _events.tryEmit(result.message)
                }
            }
        }
    }

    fun approveRequest(itemId: String, promisedReturnDate: String? = null) {
        viewModelScope.launch {
            filterState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = catalogRepository.approveRequest(itemId, promisedReturnDate)) {
                is NetworkResult.Success -> {
                    filterState.update { it.copy(isLoading = false) }
                    _events.tryEmit("Solicitud aprobada. Esperando confirmacion de recepcion")
                    refreshSilently()
                }
                is NetworkResult.Error -> {
                    filterState.update { it.copy(isLoading = false, errorMessage = result.message) }
                    _events.tryEmit(result.message)
                }
            }
        }
    }

    fun rejectRequest(itemId: String) {
        viewModelScope.launch {
            filterState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = catalogRepository.rejectRequest(itemId)) {
                is NetworkResult.Success -> {
                    filterState.update { it.copy(isLoading = false) }
                    _events.tryEmit("Solicitud rechazada para '${result.data.title}'")
                    refreshSilently()
                }
                is NetworkResult.Error -> {
                    filterState.update { it.copy(isLoading = false, errorMessage = result.message) }
                    _events.tryEmit(result.message)
                }
            }
        }
    }

    fun confirmReception(itemId: String) {
        viewModelScope.launch {
            filterState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = catalogRepository.confirmReception(itemId)) {
                is NetworkResult.Success -> {
                    filterState.update { it.copy(isLoading = false) }
                    _events.tryEmit("Recepcion confirmada para '${result.data.title}'")
                    refreshSilently()
                }
                is NetworkResult.Error -> {
                    filterState.update { it.copy(isLoading = false, errorMessage = result.message) }
                    _events.tryEmit(result.message)
                }
            }
        }
    }

    fun deleteItem(itemId: String) {
        viewModelScope.launch {
            filterState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = catalogRepository.deleteItem(itemId)) {
                is NetworkResult.Success -> {
                    filterState.update { it.copy(isLoading = false) }
                    _events.tryEmit("Articulo eliminado del catalogo")
                    refreshSilently()
                }
                is NetworkResult.Error -> {
                    filterState.update { it.copy(isLoading = false, errorMessage = result.message) }
                    _events.tryEmit(result.message)
                }
            }
        }
    }
}
