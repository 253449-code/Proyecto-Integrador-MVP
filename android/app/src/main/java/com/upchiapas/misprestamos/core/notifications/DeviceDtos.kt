package com.upchiapas.misprestamos.core.notifications

import kotlinx.serialization.Serializable

@Serializable
data class RegisterDeviceRequestDto(
    val token: String,
    val platform: String = "android"
)
