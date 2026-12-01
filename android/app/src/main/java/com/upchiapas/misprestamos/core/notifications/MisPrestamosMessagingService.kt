package com.upchiapas.misprestamos.core.notifications

import android.util.Log
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MisPrestamosMessagingService : FirebaseMessagingService() {

    @Inject
    lateinit var notificationHelper: NotificationHelper

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d(TAG, "FCM token actualizado")
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val title = message.notification?.title
            ?: message.data["title"]
            ?: "Mis Prestamos"
        val body = message.notification?.body
            ?: message.data["body"]
            ?: "Tienes una actualizacion en tus prestamos"
        notificationHelper.showNotification(title = title, body = body)
    }

    companion object {
        private const val TAG = "MisPrestamosFCM"
    }
}
