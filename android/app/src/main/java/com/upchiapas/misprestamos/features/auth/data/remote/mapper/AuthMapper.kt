package com.upchiapas.misprestamos.features.auth.data.remote.mapper

import com.upchiapas.misprestamos.core.session.domain.model.UserRole
import com.upchiapas.misprestamos.core.session.domain.model.UserSession
import com.upchiapas.misprestamos.features.auth.data.remote.dto.AuthResponseDto
import com.upchiapas.misprestamos.features.auth.data.remote.dto.AuthUserDto
import com.upchiapas.misprestamos.features.auth.domain.model.AuthUser

fun AuthUserDto.toDomain(): AuthUser {
    return AuthUser(
        id = id,
        fullName = fullName,
        email = email,
        role = UserRole.fromRaw(role)
    )
}

fun AuthResponseDto.toSession(): UserSession {
    val resolvedUser = user
    val resolvedId = resolvedUser?.id?.takeIf { it.isNotBlank() } ?: id.orEmpty()
    val resolvedName = resolvedUser?.fullName?.takeIf { it.isNotBlank() } ?: fullName.orEmpty()
    val resolvedEmail = resolvedUser?.email?.takeIf { it.isNotBlank() } ?: email.orEmpty()
    val resolvedRole = resolvedUser?.role?.takeIf { it.isNotBlank() } ?: role

    require(token.isNotBlank()) { "La respuesta del servidor no incluyo un token valido" }

    return UserSession(
        token = token,
        userId = resolvedId.ifBlank { resolvedEmail },
        fullName = resolvedName,
        email = resolvedEmail,
        role = UserRole.fromRaw(resolvedRole)
    )
}
