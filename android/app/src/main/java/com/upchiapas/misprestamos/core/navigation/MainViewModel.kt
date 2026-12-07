package com.upchiapas.misprestamos.core.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upchiapas.misprestamos.core.database.dao.CatalogDao
import com.upchiapas.misprestamos.core.database.dao.LoanDao
import com.upchiapas.misprestamos.core.network.NetworkConnectivityObserver
import com.upchiapas.misprestamos.core.network.SessionEventBus
import com.upchiapas.misprestamos.core.notifications.SyncEventBus
import com.upchiapas.misprestamos.core.notifications.SyncTopic
import com.upchiapas.misprestamos.core.session.domain.model.UserSession
import com.upchiapas.misprestamos.core.session.domain.repository.SessionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    sessionRepository: SessionRepository,
    sessionEventBus: SessionEventBus,
    networkConnectivityObserver: NetworkConnectivityObserver,
    private val syncEventBus: SyncEventBus,
    private val loanDao: LoanDao,
    private val catalogDao: CatalogDao
) : ViewModel() {

    val session: StateFlow<UserSession?> = sessionRepository.sessionFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null
    )

    val isConnected: StateFlow<Boolean> = networkConnectivityObserver.observeIsConnected().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = networkConnectivityObserver.isCurrentlyConnected()
    )

    val unauthorizedEvents: SharedFlow<Unit> = sessionEventBus.unauthorizedEvents

    init {
        viewModelScope.launch {
            var wasConnected = isConnected.value
            isConnected.collect { connected ->
                if (!wasConnected && connected) {
                    syncEventBus.emit(SyncTopic.ALL)
                }
                wasConnected = connected
            }
        }

        viewModelScope.launch {
            unauthorizedEvents.collect {
                runCatching { loanDao.clearAll() }
                runCatching { catalogDao.clearAll() }
            }
        }
    }
}
