package com.upchiapas.misprestamos.core.hardware.gps.domain.repository

import com.upchiapas.misprestamos.core.hardware.gps.domain.model.LocationPoint
import kotlinx.coroutines.flow.Flow

interface GpsRepository {
    fun isGpsAvailable(): Boolean
    fun observeLocation(intervalMillis: Long): Flow<Result<LocationPoint>>
}
