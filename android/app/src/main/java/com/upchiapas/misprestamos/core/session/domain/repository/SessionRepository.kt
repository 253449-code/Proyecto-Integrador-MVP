package com.upchiapas.misprestamos.core.session.domain.repository

import com.upchiapas.misprestamos.core.session.domain.model.UserSession
import kotlinx.coroutines.flow.Flow

interface SessionRepository {
    val sessionFlow: Flow<UserSession?>
    suspend fun getSession(): UserSession?
    suspend fun getToken(): String?
    suspend fun saveSession(session: UserSession)
    suspend fun clearSession()
}
