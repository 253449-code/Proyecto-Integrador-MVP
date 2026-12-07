package com.upchiapas.misprestamos.core.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.upchiapas.misprestamos.MainActivity
import com.upchiapas.misprestamos.R
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationHelper @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    companion object {
        const val CHANNEL_ID = "mis_prestamos_events"
        const val EXTRA_TARGET_SCREEN = "targetScreen"
        const val EXTRA_LOAN_ID = "loanId"
        const val EXTRA_EXTENSION_ID = "extensionId"
        private const val CHANNEL_NAME = "Alertas de prestamos"
        private const val CHANNEL_DESCRIPTION = "Recordatorios de devolucion, prorrogas y actividad multi-usuario"
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun ensureChannel() {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = CHANNEL_DESCRIPTION
        }
        manager.createNotificationChannel(channel)
    }

    @SuppressLint("MissingPermission")
    fun showNotification(
        title: String,
        body: String,
        notificationId: Int = System.currentTimeMillis().toInt(),
        targetScreen: String? = null,
        loanId: String? = null,
        extensionId: String? = null
    ) {
        if (!hasNotificationPermission()) return

        ensureChannel()

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (!targetScreen.isNullOrBlank()) {
                putExtra(EXTRA_TARGET_SCREEN, targetScreen)
            }
            if (!loanId.isNullOrBlank()) {
                putExtra(EXTRA_LOAN_ID, loanId)
            }
            if (!extensionId.isNullOrBlank()) {
                putExtra(EXTRA_EXTENSION_ID, extensionId)
            }
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }

    fun showTestNotification() {
        showNotification(
            title = "Mis Prestamos - Alertas Activas",
            body = "Notificaciones push y sincronizacion en vivo entre sesiones funcionando correctamente."
        )
    }
}
