package com.upchiapas.misprestamos.core.network

import kotlinx.serialization.Serializable

@Serializable
data class ApiErrorDto(
    val message: String? = null,
    val error: String? = null
)
