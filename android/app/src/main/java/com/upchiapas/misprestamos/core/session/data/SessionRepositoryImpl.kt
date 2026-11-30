package com.upchiapas.misprestamos.core.session.data

import com.upchiapas.misprestamos.core.session.domain.model.UserSession
import com.upchiapas.misprestamos.core.session.domain.repository.SessionRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SessionRepositoryImpl @Inject constructor(
    private val dataStore: SessionDataStore
) : SessionRepository {

    override val sessionFlow: Flow<UserSession?> = dataStore.sessionFlow

    override suspend fun getSession(): UserSession? = dataStore.readSession()

    override suspend fun getToken(): String? = dataStore.readSession()?.token

    override suspend fun saveSession(session: UserSession) {
        dataStore.save(session)
    }

    override suspend fun clearSession() {
        dataStore.clear()
    }
}
