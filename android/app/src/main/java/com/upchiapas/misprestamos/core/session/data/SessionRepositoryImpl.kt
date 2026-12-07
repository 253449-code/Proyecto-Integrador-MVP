package com.upchiapas.misprestamos.core.session.data

import com.upchiapas.misprestamos.core.session.domain.model.UserSession
import com.upchiapas.misprestamos.core.session.domain.repository.SessionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.onEach
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SessionRepositoryImpl @Inject constructor(
    private val dataStore: SessionDataStore
) : SessionRepository {

    @Volatile
    private var cachedSession: UserSession? = null

    @Volatile
    private var cacheInitialized: Boolean = false

    override val sessionFlow: Flow<UserSession?> = dataStore.sessionFlow.onEach { session ->
        cachedSession = session
        cacheInitialized = true
    }

    override suspend fun getSession(): UserSession? {
        if (cacheInitialized) {
            return cachedSession
        }
        return dataStore.readSession().also {
            cachedSession = it
            cacheInitialized = true
        }
    }

    override suspend fun getToken(): String? {
        if (cacheInitialized) {
            return cachedSession?.token
        }
        return getSession()?.token
    }

    override suspend fun saveSession(session: UserSession) {
        cachedSession = session
        cacheInitialized = true
        dataStore.save(session)
    }

    override suspend fun clearSession() {
        cachedSession = null
        cacheInitialized = true
        dataStore.clear()
    }
}
