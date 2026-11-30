package com.upchiapas.misprestamos.features.auth.domain.repository

import com.upchiapas.misprestamos.core.network.NetworkResult
import com.upchiapas.misprestamos.core.session.domain.model.UserRole
import com.upchiapas.misprestamos.core.session.domain.model.UserSession
import com.upchiapas.misprestamos.features.auth.domain.model.AuthUser

interface AuthRepository {
    suspend fun login(email: String, password: String): NetworkResult<UserSession>
    suspend fun register(
        fullName: String,
        email: String,
        password: String,
        role: UserRole
    ): NetworkResult<UserSession>
    suspend fun getCurrentUser(): NetworkResult<AuthUser>
    suspend fun logout(): NetworkResult<Unit>
}
