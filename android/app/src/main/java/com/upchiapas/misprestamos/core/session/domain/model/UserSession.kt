package com.upchiapas.misprestamos.core.session.domain.model

data class UserSession(
    val token: String,
    val userId: String,
    val fullName: String,
    val email: String,
    val role: UserRole
)
