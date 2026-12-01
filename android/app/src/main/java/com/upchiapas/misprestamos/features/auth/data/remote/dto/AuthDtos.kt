@file:OptIn(ExperimentalSerializationApi::class)

package com.upchiapas.misprestamos.features.auth.data.remote.dto

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

@Serializable
data class LoginRequestDto(
    val email: String,
    val password: String
)

@Serializable
data class RegisterRequestDto(
    val fullName: String,
    val email: String,
    val password: String,
    val role: String
)

@Serializable
data class AuthUserDto(
    @JsonNames("_id", "userId", "user_id")
    val id: String = "",
    @JsonNames("full_name", "name", "nombre")
    val fullName: String = "",
    val email: String = "",
    @JsonNames("rol", "user_role")
    val role: String = "PRESTATARIO"
)

@Serializable
data class AuthResponseDto(
    @JsonNames("accessToken", "access_token", "jwt")
    val token: String = "",
    val user: AuthUserDto? = null,
    @JsonNames("_id", "userId", "user_id")
    val id: String? = null,
    @JsonNames("full_name", "name", "nombre")
    val fullName: String? = null,
    val email: String? = null,
    @JsonNames("rol", "user_role")
    val role: String? = null
)
