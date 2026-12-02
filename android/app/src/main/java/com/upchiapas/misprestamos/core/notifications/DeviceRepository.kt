package com.upchiapas.misprestamos.core.notifications

import com.upchiapas.misprestamos.core.network.NetworkResult

interface DeviceRepository {
    suspend fun syncCurrentDeviceToken(): NetworkResult<Unit>
    suspend fun registerSpecificToken(token: String): NetworkResult<Unit>
    suspend fun unregisterCurrentDevice(): NetworkResult<Unit>
    fun getSavedFcmToken(): String?
}
