package com.upchiapas.misprestamos.features.history.data.repository

import com.upchiapas.misprestamos.core.database.dao.LoanDao
import com.upchiapas.misprestamos.core.database.entity.LoanEntity
import com.upchiapas.misprestamos.core.network.ApiErrorMapper
import com.upchiapas.misprestamos.core.network.NetworkResult
import com.upchiapas.misprestamos.features.history.data.remote.api.HistoryApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class HistoryRepositoryImplTest {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private class FakeHistoryApi(
        private val json: Json,
        private val statsPayload: String = """{"stats":{"activeCount":3,"overdueCount":1,"returnedCount":7}}""",
        private val shouldFail: Boolean = false
    ) : HistoryApi {
        override suspend fun getHistory(): JsonElement = json.parseToJsonElement("""{"loans":[]}""")
        override suspend fun getStatistics(): JsonElement {
            if (shouldFail) throw IOException("Sin red")
            return json.parseToJsonElement(statsPayload)
        }
    }

    private class FakeLoanDao(initial: List<LoanEntity> = emptyList()) : LoanDao {
        private val store = MutableStateFlow(initial)
        override fun observeAllLoans(): Flow<List<LoanEntity>> = store
        override fun observeReturnedLoans(): Flow<List<LoanEntity>> =
            store.map { list -> list.filter { it.actualReturnDateIso != null } }
        override suspend fun getAllLoansOnce(): List<LoanEntity> = store.value
        override suspend fun getLoanById(id: String): LoanEntity? = store.value.firstOrNull { it.id == id }
        override suspend fun upsert(loan: LoanEntity) {
            store.value = store.value.filterNot { it.id == loan.id } + loan
        }
        override suspend fun upsertAll(loans: List<LoanEntity>) {
            loans.forEach { upsert(it) }
        }
        override suspend fun deleteById(id: String) {
            store.value = store.value.filterNot { it.id == id }
        }
        override suspend fun clearAll() {
            store.value = emptyList()
        }
    }

    @Test
    fun `getStatistics decodifica clave stats del backend correctamente`() = runTest {
        val repo = HistoryRepositoryImpl(
            historyApi = FakeHistoryApi(json = json),
            loanDao = FakeLoanDao(),
            apiErrorMapper = ApiErrorMapper(json),
            json = json
        )

        val result = repo.getStatistics()
        assertTrue(result is NetworkResult.Success)
        val stats = (result as NetworkResult.Success).data
        assertEquals(3, stats.activeCount)
        assertEquals(1, stats.overdueCount)
        assertEquals(7, stats.returnedCount)
    }

    @Test
    fun `getStatistics usa fallback de Room cuando falla la red`() = runTest {
        val cached = listOf(
            LoanEntity(
                id = "1",
                itemName = "Activo",
                description = "",
                lenderId = "l1",
                lenderName = "Ana",
                borrowerId = "b1",
                borrowerName = "Carlos",
                borrowerEmail = "c@test.com",
                loanDateIso = "2026-12-01",
                promisedReturnDateIso = "2099-12-10",
                actualReturnDateIso = null,
                photoUri = null,
                latitude = null,
                longitude = null,
                notes = "",
                createdAtMillis = 1L
            ),
            LoanEntity(
                id = "2",
                itemName = "Devuelto",
                description = "",
                lenderId = "l1",
                lenderName = "Ana",
                borrowerId = "b1",
                borrowerName = "Carlos",
                borrowerEmail = "c@test.com",
                loanDateIso = "2026-11-01",
                promisedReturnDateIso = "2026-11-10",
                actualReturnDateIso = "2026-11-09",
                photoUri = null,
                latitude = null,
                longitude = null,
                notes = "",
                createdAtMillis = 2L
            )
        )
        val repo = HistoryRepositoryImpl(
            historyApi = FakeHistoryApi(json = json, shouldFail = true),
            loanDao = FakeLoanDao(cached),
            apiErrorMapper = ApiErrorMapper(json),
            json = json
        )

        val result = repo.getStatistics()
        assertTrue(result is NetworkResult.Success)
        val stats = (result as NetworkResult.Success).data
        assertEquals(1, stats.activeCount)
        assertEquals(0, stats.overdueCount)
        assertEquals(1, stats.returnedCount)
    }
}
