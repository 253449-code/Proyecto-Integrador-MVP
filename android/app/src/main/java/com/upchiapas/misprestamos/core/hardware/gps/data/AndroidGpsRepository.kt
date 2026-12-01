package com.upchiapas.misprestamos.core.hardware.gps.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import androidx.core.content.ContextCompat
import com.upchiapas.misprestamos.core.hardware.gps.domain.model.LocationPoint
import com.upchiapas.misprestamos.core.hardware.gps.domain.repository.GpsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidGpsRepository @Inject constructor(
    @param:ApplicationContext private val context: Context
) : GpsRepository {

    private val locationManager: LocationManager? by lazy {
        context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    }

    override fun isGpsAvailable(): Boolean {
        val manager = locationManager ?: return false
        return manager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
            manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
    }

    @SuppressLint("MissingPermission")
    override fun observeLocation(intervalMillis: Long): Flow<Result<LocationPoint>> = callbackFlow {
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasFine && !hasCoarse) {
            trySend(Result.failure(SecurityException("Permiso de ubicacion no concedido")))
            close()
            return@callbackFlow
        }

        val manager = locationManager
        if (manager == null) {
            trySend(Result.failure(IllegalStateException("Servicio de ubicacion no disponible")))
            close()
            return@callbackFlow
        }

        val provider = when {
            manager.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
            manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
            else -> null
        }

        if (provider == null) {
            trySend(Result.failure(IllegalStateException("Activa el GPS para obtener tu ubicacion")))
            close()
            return@callbackFlow
        }

        runCatching { manager.getLastKnownLocation(provider) }.getOrNull()?.let { last ->
            trySend(Result.success(last.toDomain()))
        }

        val listener = LocationListener { location ->
            trySend(Result.success(location.toDomain()))
        }

        runCatching {
            manager.requestLocationUpdates(
                provider,
                intervalMillis.coerceAtLeast(1000L),
                0f,
                listener,
                Looper.getMainLooper()
            )
        }.onFailure { error ->
            trySend(Result.failure(error))
            close()
            return@callbackFlow
        }

        awaitClose {
            runCatching { manager.removeUpdates(listener) }
        }
    }

    private fun Location.toDomain(): LocationPoint {
        return LocationPoint(
            latitude = latitude,
            longitude = longitude,
            accuracyMeters = accuracy,
            timestampMillis = time
        )
    }
}
