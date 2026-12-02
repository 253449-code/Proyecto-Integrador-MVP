package com.upchiapas.misprestamos.features.catalog.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upchiapas.misprestamos.core.notifications.SyncEventBus
import com.upchiapas.misprestamos.core.notifications.SyncTopic
import com.upchiapas.misprestamos.core.session.domain.model.UserSession
import com.upchiapas.misprestamos.core.session.domain.repository.SessionRepository
import com.upchiapas.misprestamos.features.catalog.data.CatalogRepository
import com.upchiapas.misprestamos.features.catalog.domain.model.CatalogItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CatalogUiState(
    val searchQuery: String = "",
    val onlyAvailable: Boolean = true,
    val currentUserEmail: String? = null,
    val currentUserName: String? = null,
    val statusMessage: String? = null
)

@HiltViewModel
class CatalogViewModel @Inject constructor(
    private val catalogRepository: CatalogRepository,
    private val sessionRepository: SessionRepository,
    private val syncEventBus: SyncEventBus
) : ViewModel() {

    private val _uiState = MutableStateFlow(CatalogUiState())
    val uiState: StateFlow<CatalogUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val session: StateFlow<UserSession?> = sessionRepository.sessionFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val filteredItems: StateFlow<List<CatalogItem>> = combine(
        catalogRepository.items,
        _uiState
    ) { items, state ->
        val query = state.searchQuery.trim().lowercase()
        items.filter { item ->
            val matchesAvailability = !state.onlyAvailable ||
                item.availability.raw == "AVAILABLE"
            val matchesQuery = query.isBlank() ||
                item.title.lowercase().contains(query) ||
                item.category.lowercase().contains(query) ||
                item.specifications.lowercase().contains(query) ||
                item.ownerName.lowercase().contains(query)
            matchesAvailability && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        refreshSessionInfo()
        viewModelScope.launch {
            sessionRepository.sessionFlow.collectLatest { activeSession ->
                applySession(activeSession)
            }
        }
        viewModelScope.launch {
            syncEventBus.events.collectLatest { topic ->
                if (topic == SyncTopic.LOANS || topic == SyncTopic.ALL) {
                    refreshSessionInfo()
                    _uiState.update { it.copy(statusMessage = "Sincronizado") }
                }
            }
        }
    }

    private fun applySession(activeSession: UserSession?) {
        if (activeSession == null) return
        val email = resolveStringProperty(activeSession, "email", "userEmail", "getEmail")
        val name = resolveStringProperty(
            activeSession,
            "fullName",
            "userName",
            "name",
            "displayName",
            "getFullName",
            "getUserName",
            "getName"
        )
        _uiState.update {
            it.copy(
                currentUserEmail = email ?: it.currentUserEmail,
                currentUserName = name ?: it.currentUserName
            )
        }
    }

    fun refreshSessionInfo() {
        viewModelScope.launch {
            val current = runCatching { sessionRepository.getSession() }.getOrNull()
                ?: session.value
            applySession(current)
        }
    }

    private fun resolveStringProperty(target: Any, vararg names: String): String? {
        for (name in names) {
            val getter = runCatching { target::class.java.getMethod(name) }.getOrNull()
            if (getter != null) {
                val raw = runCatching { getter.invoke(target) }.getOrNull() as? String
                if (!raw.isNullOrBlank()) return raw.trim()
            }
            val prop = runCatching {
                target::class.java.getDeclaredField(name).apply { isAccessible = true }
            }.getOrNull()
            if (prop != null) {
                val raw = runCatching { prop.get(target) }.getOrNull() as? String
                if (!raw.isNullOrBlank()) return raw.trim()
            }
        }
        return null
    }

    fun setActiveUser(email: String, name: String? = null) {
        _uiState.update {
            it.copy(
                currentUserEmail = email.trim().lowercase().takeIf { e -> e.isNotBlank() },
                currentUserName = name?.trim()?.takeIf { n -> n.isNotBlank() } ?: it.currentUserName
            )
        }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun onToggleOnlyAvailable(onlyAvailable: Boolean) {
        _uiState.update { it.copy(onlyAvailable = onlyAvailable) }
    }

    fun publishCatalogItem(
        title: String,
        category: String,
        condition: String,
        specifications: String,
        photoUri: String?,
        locationLabel: String?,
        latitude: Double?,
        longitude: Double?
    ) {
        if (title.isBlank() || specifications.isBlank()) {
            _events.tryEmit("Completa el titulo y las especificaciones del articulo")
            return
        }
        viewModelScope.launch {
            val state = _uiState.value
            catalogRepository.publishItem(
                title = title,
                category = category,
                condition = condition,
                specifications = specifications,
                ownerName = state.currentUserName ?: "Prestamista",
                ownerEmail = state.currentUserEmail ?: "prestamista@local.dev",
                photoUri = photoUri,
                locationLabel = locationLabel,
                latitude = latitude,
                longitude = longitude
            )
            _events.tryEmit("Articulo publicado en el catalogo")
        }
    }

    fun requestItem(itemId: String) {
        viewModelScope.launch {
            val email = _uiState.value.currentUserEmail ?: "prestatario@local.dev"
            catalogRepository.requestItem(itemId, email)
                .onSuccess { _events.tryEmit("Solicitud enviada para '${it.title}'") }
                .onFailure { _events.tryEmit(it.message ?: "No se pudo solicitar") }
        }
    }

    fun approveRequest(itemId: String) {
        viewModelScope.launch {
            val email = _uiState.value.currentUserEmail ?: "prestamista@local.dev"
            catalogRepository.approveRequest(itemId, email)
                .onSuccess { _events.tryEmit("Prestamo aprobado. Esperando confirmacion de recepcion") }
                .onFailure { _events.tryEmit(it.message ?: "No se pudo aprobar") }
        }
    }

    fun confirmReception(itemId: String) {
        viewModelScope.launch {
            val email = _uiState.value.currentUserEmail ?: "prestatario@local.dev"
            catalogRepository.confirmReception(itemId, email)
                .onSuccess { _events.tryEmit("Recepcion confirmada para '${it.title}'") }
                .onFailure { _events.tryEmit(it.message ?: "No se pudo confirmar recepcion") }
        }
    }
}
