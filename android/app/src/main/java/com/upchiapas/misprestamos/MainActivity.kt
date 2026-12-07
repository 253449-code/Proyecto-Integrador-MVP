package com.upchiapas.misprestamos

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.upchiapas.misprestamos.core.navigation.MainAppScreen
import com.upchiapas.misprestamos.core.notifications.DeviceRepository
import com.upchiapas.misprestamos.core.notifications.NotificationHelper
import com.upchiapas.misprestamos.ui.theme.MisPrestamosTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var deviceRepository: DeviceRepository

    private val pendingTargetScreen = MutableStateFlow<String?>(null)

    private val requestNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            // El estado del permiso lo valida NotificationHelper al mostrar alertas
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        askNotificationPermissionIfNeeded()
        handleDeepLinkIntent(intent)

        lifecycleScope.launch {
            deviceRepository.syncCurrentDeviceToken()
        }

        setContent {
            val targetScreen by pendingTargetScreen.collectAsStateWithLifecycle()
            MisPrestamosTheme {
                MainAppScreen(
                    pendingTargetScreen = targetScreen,
                    onTargetScreenConsumed = { pendingTargetScreen.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLinkIntent(intent)
    }

    private fun handleDeepLinkIntent(intent: Intent?) {
        val target = intent?.getStringExtra(NotificationHelper.EXTRA_TARGET_SCREEN)
            ?.trim()
            ?.takeIf { it.isNotBlank() }
        if (target != null) {
            pendingTargetScreen.value = target
            intent?.removeExtra(NotificationHelper.EXTRA_TARGET_SCREEN)
        }
    }

    private fun askNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
