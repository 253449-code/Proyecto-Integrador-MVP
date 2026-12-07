package com.upchiapas.misprestamos.core.network

import com.upchiapas.misprestamos.core.database.dao.CatalogDao
import com.upchiapas.misprestamos.core.database.dao.LoanDao
import com.upchiapas.misprestamos.core.session.domain.repository.SessionRepository
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton

@Singleton
class UnauthorizedInterceptor @Inject constructor(
    private val sessionRepository: SessionRepository,
    private val sessionEventBus: SessionEventBus,
    private val loanDaoProvider: Provider<LoanDao>,
    private val catalogDaoProvider: Provider<CatalogDao>
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val response = chain.proceed(chain.request())
        val isAuthRoute = chain.request().url.encodedPath.contains("/auth/")
        if (response.code == 401 && !isAuthRoute) {
            runBlocking {
                sessionRepository.clearSession()
                runCatching { loanDaoProvider.get().clearAll() }
                runCatching { catalogDaoProvider.get().clearAll() }
            }
            sessionEventBus.notifyUnauthorized()
        }
        return response
    }
}
