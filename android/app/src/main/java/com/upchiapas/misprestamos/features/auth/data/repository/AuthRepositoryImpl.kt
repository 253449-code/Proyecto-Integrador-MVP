package com.upchiapas.misprestamos.features.auth.data.repository

import com.upchiapas.misprestamos.core.database.dao.CatalogDao
import com.upchiapas.misprestamos.core.database.dao.LoanDao
import com.upchiapas.misprestamos.core.network.ApiErrorMapper
import com.upchiapas.misprestamos.core.network.JsonParsers
import com.upchiapas.misprestamos.core.network.NetworkResult
import com.upchiapas.misprestamos.core.notifications.DeviceRepository
import com.upchiapas.misprestamos.core.session.domain.model.UserRole
import com.upchiapas.misprestamos.core.session.domain.model.UserSession
import com.upchiapas.misprestamos.core.session.domain.repository.SessionRepository
import com.upchiapas.misprestamos.features.auth.data.remote.api.AuthApi
import com.upchiapas.misprestamos.features.auth.data.remote.dto.AuthResponseDto
import com.upchiapas.misprestamos.features.auth.data.remote.dto.AuthUserDto
import com.upchiapas.misprestamos.features.auth.data.remote.dto.LoginRequestDto
import com.upchiapas.misprestamos.features.auth.data.remote.dto.RegisterRequestDto
import com.upchiapas.misprestamos.features.auth.data.remote.mapper.toDomain
import com.upchiapas.misprestamos.features.auth.data.remote.mapper.toSession
import com.upchiapas.misprestamos.features.auth.domain.model.AuthUser
import com.upchiapas.misprestamos.features.auth.domain.repository.AuthRepository
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepositoryImpl @Inject constructor(
    private val authApi: AuthApi,
    private val sessionRepository: SessionRepository,
    private val deviceRepository: DeviceRepository,
    private val loanDao: LoanDao,
    private val catalogDao: CatalogDao,
    private val apiErrorMapper: ApiErrorMapper,
    private val json: Json
) : AuthRepository {

    override suspend fun login(email: String, password: String): NetworkResult<UserSession> {
        return try {
            val raw = authApi.login(LoginRequestDto(email = email.trim(), password = password))
            val dto = JsonParsers.decodeObject<AuthResponseDto>(json, raw, "data")
            val session = dto.toSession()
            val previousUserId = sessionRepository.getSession()?.userId
            if (previousUserId != null && previousUserId != session.userId) {
                loanDao.clearAll()
                catalogDao.clearAll()
            }
            sessionRepository.saveSession(session)
            deviceRepository.syncCurrentDeviceToken()
            NetworkResult.Success(session)
        } catch (t: Throwable) {
            apiErrorMapper.map(t)
        }
    }

    override suspend fun register(
        fullName: String,
        email: String,
        password: String,
        role: UserRole
    ): NetworkResult<UserSession> {
        return try {
            val raw = authApi.register(
                RegisterRequestDto(
                    fullName = fullName.trim(),
                    email = email.trim(),
                    password = password,
                    role = role.name
                )
            )
            val dto = JsonParsers.decodeObject<AuthResponseDto>(json, raw, "data")
            val session = dto.toSession()
            val previousUserId = sessionRepository.getSession()?.userId
            if (previousUserId != null && previousUserId != session.userId) {
                loanDao.clearAll()
                catalogDao.clearAll()
            }
            sessionRepository.saveSession(session)
            deviceRepository.syncCurrentDeviceToken()
            NetworkResult.Success(session)
        } catch (t: Throwable) {
            apiErrorMapper.map(t)
        }
    }

    override suspend fun getCurrentUser(): NetworkResult<AuthUser> {
        return try {
            val raw = authApi.getCurrentUser()
            val dto = JsonParsers.decodeObject<AuthUserDto>(json, raw, "user", "data")
            val user = dto.toDomain()
            val currentSession = sessionRepository.getSession()
            if (currentSession != null) {
                sessionRepository.saveSession(
                    currentSession.copy(
                        userId = user.id.ifBlank { currentSession.userId },
                        fullName = user.fullName.ifBlank { currentSession.fullName },
                        email = user.email.ifBlank { currentSession.email },
                        role = user.role
                    )
                )
            }
            NetworkResult.Success(user)
        } catch (t: Throwable) {
            apiErrorMapper.map(t)
        }
    }

    override suspend fun logout(): NetworkResult<Unit> {
        // Solo desvincula el token de este dispositivo y limpia la sesion local
        runCatching { deviceRepository.unregisterCurrentDevice() }
        runCatching { authApi.logout() }
        sessionRepository.clearSession()
        loanDao.clearAll()
        catalogDao.clearAll()
        return NetworkResult.Success(Unit)
    }
}
