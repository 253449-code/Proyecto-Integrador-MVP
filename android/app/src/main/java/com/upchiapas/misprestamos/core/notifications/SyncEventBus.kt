package com.upchiapas.misprestamos.core.notifications

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

enum class SyncTopic {
    LOANS,
    EXTENSIONS,
    SUPPORT,
    HISTORY,
    CATALOG,
    ALL
}

@Singleton
class SyncEventBus @Inject constructor() {
    private val _events = MutableSharedFlow<SyncTopic>(extraBufferCapacity = 16)
    val events: SharedFlow<SyncTopic> = _events.asSharedFlow()

    fun emit(topic: SyncTopic) {
        _events.tryEmit(topic)
    }
}
