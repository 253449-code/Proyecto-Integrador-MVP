package com.upchiapas.misprestamos.core.notifications

import android.util.Log
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.upchiapas.misprestamos.core.hardware.actuator.domain.model.HapticPattern
import com.upchiapas.misprestamos.core.hardware.actuator.domain.repository.ActuatorRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MisPrestamosMessagingService : FirebaseMessagingService() {

    @Inject
    lateinit var notificationHelper: NotificationHelper

    @Inject
    lateinit var deviceRepository: DeviceRepository

    @Inject
    lateinit var actuatorRepository: ActuatorRepository

    @Inject
    lateinit var syncEventBus: SyncEventBus

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d(TAG, "FCM token actualizado")
        serviceScope.launch {
            deviceRepository.registerSpecificToken(token)
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val title = message.notification?.title
            ?: message.data["title"]
            ?: "Mis Prestamos"
        val body = message.notification?.body
            ?: message.data["body"]
            ?: "Tienes una actualizacion en tus prestamos"

        val targetScreen = message.data["targetScreen"]
        val loanId = message.data["loanId"]
        val extensionId = message.data["extensionId"]

        // 1. Notificacion del sistema
        notificationHelper.showNotification(
            title = title,
            body = body,
            targetScreen = targetScreen,
            loanId = loanId,
            extensionId = extensionId
        )

        // 2. Retroalimentacion haptica (hardware del telefono)
        runCatching {
            actuatorRepository.trigger(HapticPattern.SinglePulse(80L))
        }

        // 3. Sincronizacion reactiva en tiempo real para las pantallas activas
        val topic = when (message.data["type"]?.uppercase()) {
            "LOAN_RETURNED" -> SyncTopic.ALL
            "LOAN_CREATED", "LOAN_UPDATED", "LOAN_DELETED" -> SyncTopic.LOANS
            "EXTENSION_REQUESTED", "EXTENSION_APPROVED", "EXTENSION_REJECTED" -> SyncTopic.EXTENSIONS
            "SUPPORT_MESSAGE", "CONTACT_REPLY" -> SyncTopic.SUPPORT
            "CATALOG_REQUESTED", "CATALOG_APPROVED", "CATALOG_REJECTED", "CATALOG_RECEPTION_CONFIRMED" -> SyncTopic.CATALOG
            else -> SyncTopic.ALL
        }
        syncEventBus.emit(topic)
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "MisPrestamosFCM"
    }
}
