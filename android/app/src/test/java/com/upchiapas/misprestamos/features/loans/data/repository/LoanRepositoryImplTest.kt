package com.upchiapas.misprestamos.features.loans.data.repository

import com.upchiapas.misprestamos.core.database.dao.LoanDao
import com.upchiapas.misprestamos.core.database.entity.LoanEntity
import com.upchiapas.misprestamos.core.network.ApiErrorMapper
import com.upchiapas.misprestamos.core.network.MediaUploadRepository
import com.upchiapas.misprestamos.core.network.NetworkResult
import com.upchiapas.misprestamos.features.loans.data.remote.api.LoanApi
import com.upchiapas.misprestamos.features.loans.data.remote.dto.CreateLoanRequestDto
import com.upchiapas.misprestamos.features.loans.data.remote.dto.RateLoanRequestDto
import com.upchiapas.misprestamos.features.loans.data.remote.dto.ReturnLoanRequestDto
import com.upchiapas.misprestamos.features.loans.data.remote.dto.UpdateLoanRequestDto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.time.LocalDate

class LoanRepositoryImplTest {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private class FakeLoanApi(private val json: Json) : LoanApi {
        var lastIncludeReturned: Boolean? = null
        var lastCreatedPhotoUri: String? = null

        override suspend fun getLoans(includeReturned: Boolean): JsonElement {
            lastIncludeReturned = includeReturned
            return json.parseToJsonElement(
                """
                {
                  "loans": [
                    {
                      "id": "loan-ret",
                      "itemName": "Taladro",
                      "lenderId": "u1",
                      "lenderName": "Ana",
                      "borrowerName": "Luis",
                      "borrowerEmail": "luis@test.com",
                      "loanDate": "2026-11-01",
                      "promisedReturnDate": "2026-11-05",
                      "actualReturnDate": "2026-11-04",
                      "returnLatitude": 16.75,
                      "returnLongitude": -93.11
                    }
                  ]
                }
                """.trimIndent()
            )
        }

        override suspend fun getLoanById(id: String): JsonElement = throw NotImplementedError()

        override suspend fun createLoan(request: CreateLoanRequestDto): JsonElement {
            lastCreatedPhotoUri = request.photoUri
            return json.parseToJsonElement(
                """
                {
                  "loan": {
                    "id": "loan-new",
                    "itemName": "${request.itemName}",
                    "lenderId": "u1",
                    "lenderName": "Ana",
                    "borrowerName": "${request.borrowerName}",
                    "borrowerEmail": "${request.borrowerEmail}",
                    "loanDate": "${request.loanDate}",
                    "promisedReturnDate": "${request.promisedReturnDate}",
                    "photoUri": "${request.photoUri}"
                  }
                }
                """.trimIndent()
            )
        }

        override suspend fun updateLoan(id: String, request: UpdateLoanRequestDto): JsonElement =
            throw NotImplementedError()

        override suspend fun markAsReturned(id: String, request: ReturnLoanRequestDto): JsonElement =
            throw NotImplementedError()

        override suspend fun rateLoan(id: String, request: RateLoanRequestDto): JsonElement =
            throw NotImplementedError()

        override suspend fun deleteLoan(id: String): Response<ResponseBody> =
            Response.success("{}".toResponseBody())
    }

    private class FakeLoanDao : LoanDao {
        private val store = MutableStateFlow<List<LoanEntity>>(emptyList())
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

    private class FakeMediaUploadRepository : MediaUploadRepository {
        override suspend fun uploadPhotoIfLocal(photoUri: String?): String? {
            return if (photoUri?.startsWith("content://") == true) {
                "https://api.test/uploads/uploaded.jpg"
            } else {
                photoUri
            }
        }
    }

    @Test
    fun `syncLoans solicita includeReturned=true y conserva devueltos en Room`() = runTest {
        val api = FakeLoanApi(json)
        val dao = FakeLoanDao()
        val repo = LoanRepositoryImpl(
            loanApi = api,
            loanDao = dao,
            mediaUploadRepository = FakeMediaUploadRepository(),
            apiErrorMapper = ApiErrorMapper(json),
            json = json
        )

        val result = repo.syncLoans()
        assertTrue(result is NetworkResult.Success)
        assertEquals(true, api.lastIncludeReturned)
        assertEquals(1, dao.getAllLoansOnce().size)
        assertEquals("2026-11-04", dao.getAllLoansOnce().first().actualReturnDateIso)
        assertEquals(16.75, dao.getAllLoansOnce().first().returnLatitude ?: 0.0, 0.001)
    }

    @Test
    fun `createLoan sube foto local antes de enviar al backend`() = runTest {
        val api = FakeLoanApi(json)
        val dao = FakeLoanDao()
        val repo = LoanRepositoryImpl(
            loanApi = api,
            loanDao = dao,
            mediaUploadRepository = FakeMediaUploadRepository(),
            apiErrorMapper = ApiErrorMapper(json),
            json = json
        )

        val result = repo.createLoan(
            itemName = "Camara",
            description = "Sony",
            borrowerName = "Luis",
            borrowerEmail = "luis@test.com",
            loanDate = LocalDate.of(2026, 12, 1),
            promisedReturnDate = LocalDate.of(2026, 12, 8),
            photoUri = "content://com.upchiapas.misprestamos.fileprovider/photos/loan_1.jpg",
            latitude = 16.75,
            longitude = -93.11,
            notes = ""
        )

        assertTrue(result is NetworkResult.Success)
        assertEquals("https://api.test/uploads/uploaded.jpg", api.lastCreatedPhotoUri)
    }
}
