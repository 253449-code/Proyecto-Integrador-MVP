package com.upchiapas.misprestamos.features.auth.domain.model

import com.upchiapas.misprestamos.core.session.domain.model.UserRole

data class AuthUser(
    val id: String,
    val fullName: String,
    val email: String,
    val role: UserRole
)
