package com.upchiapas.misprestamos.core.hardware.gps.domain.model

data class LocationPoint(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float,
    val timestampMillis: Long
)
