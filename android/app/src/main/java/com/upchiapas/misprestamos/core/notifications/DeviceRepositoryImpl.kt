package com.upchiapas.misprestamos.core.notifications

import android.content.Context
import android.content.pm.ApplicationInfo
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.upchiapas.misprestamos.core.network.ApiErrorMapper
import com.upchiapas.misprestamos.core.network.NetworkResult
import com.upchiapas.misprestamos.core.session.domain.repository.SessionRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.suspendCancellableCoroutine
import retrofit2.HttpException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

@Singleton
class DeviceRepositoryImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val deviceApi: DeviceApi,
    private val sessionRepository: SessionRepository,
    private val apiErrorMapper: ApiErrorMapper
) : DeviceRepository {

    private val prefs by lazy {
        context.getSharedPreferences("mis_prestamos_fcm", Context.MODE_PRIVATE)
    }

    private val isDebuggable: Boolean
        get() = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

    override fun getSavedFcmToken(): String? {
        return prefs.getString(KEY_FCM_TOKEN, null)?.takeIf { it.isNotBlank() }
    }

    override suspend fun syncCurrentDeviceToken(): NetworkResult<Unit> {
        val token = fetchFirebaseToken() ?: getSavedFcmToken()
            ?: return NetworkResult.Success(Unit)
        return registerSpecificToken(token)
    }

    override suspend fun registerSpecificToken(token: String): NetworkResult<Unit> {
        val cleanToken = token.trim()
        if (cleanToken.isBlank()) return NetworkResult.Success(Unit)

        prefs.edit().putString(KEY_FCM_TOKEN, cleanToken).apply()

        val authToken = sessionRepository.getToken()
        if (authToken.isNullOrBlank()) {
            return NetworkResult.Success(Unit)
        }

        return try {
            val response = deviceApi.registerDevice(
                RegisterDeviceRequestDto(token = cleanToken, platform = "android")
            )
            if (!response.isSuccessful) {
                throw HttpException(response)
            }
            NetworkResult.Success(Unit)
        } catch (t: Throwable) {
            Log.w(TAG, "No se pudo sincronizar token FCM con el servidor: ${t.message}")
            apiErrorMapper.map(t)
        }
    }

    override suspend fun unregisterCurrentDevice(): NetworkResult<Unit> {
        // Aislamiento multi-sesion: solo desvincula el token de ESTE dispositivo
        // para no afectar otras sesiones activas en otros telefonos.
        val savedToken = getSavedFcmToken()
        return try {
            if (!savedToken.isNullOrBlank()) {
                runCatching { deviceApi.unregisterDevice(savedToken) }
            }
            prefs.edit().remove(KEY_FCM_TOKEN).apply()
            NetworkResult.Success(Unit)
        } catch (t: Throwable) {
            apiErrorMapper.map(t)
        }
    }

    private suspend fun fetchFirebaseToken(): String? {
        if (FirebaseApp.getApps(context).isEmpty()) {
            Log.w(TAG, "FirebaseApp no inicializado; verifica app/google-services.json")
            return null
        }
        return suspendCancellableCoroutine { continuation ->
            runCatching {
                FirebaseMessaging.getInstance().token
                    .addOnCompleteListener { task ->
                        if (continuation.isActive) {
                            val token = if (task.isSuccessful) task.result else null
                            if (isDebuggable) {
                                if (!token.isNullOrBlank()) {
                                    Log.d(TAG, "FCM_TOKEN: $token")
                                } else {
                                    Log.w(TAG, "No se pudo obtener FCM_TOKEN: ${task.exception?.message}")
                                }
                            }
                            continuation.resume(token)
                        }
                    }
            }.onFailure {
                if (continuation.isActive) {
                    continuation.resume(null)
                }
            }
        }
    }

    companion object {
        private const val TAG = "DeviceRepository"
        private const val KEY_FCM_TOKEN = "fcm_token"
    }
}
