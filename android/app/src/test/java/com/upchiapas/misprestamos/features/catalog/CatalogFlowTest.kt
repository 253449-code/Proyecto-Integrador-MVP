package com.upchiapas.misprestamos.features.catalog

import com.upchiapas.misprestamos.core.database.dao.CatalogDao
import com.upchiapas.misprestamos.core.database.entity.CatalogItemEntity
import com.upchiapas.misprestamos.core.hardware.actuator.domain.model.HapticPattern
import com.upchiapas.misprestamos.core.hardware.actuator.domain.repository.ActuatorRepository
import com.upchiapas.misprestamos.core.network.ApiErrorMapper
import com.upchiapas.misprestamos.core.network.MediaUploadRepository
import com.upchiapas.misprestamos.core.network.NetworkResult
import com.upchiapas.misprestamos.core.notifications.SyncEventBus
import com.upchiapas.misprestamos.features.catalog.data.CatalogRepositoryImpl
import com.upchiapas.misprestamos.features.catalog.data.remote.api.CatalogApi
import com.upchiapas.misprestamos.features.catalog.data.remote.dto.ApproveCatalogRequestDto
import com.upchiapas.misprestamos.features.catalog.data.remote.dto.CreateCatalogItemRequestDto
import com.upchiapas.misprestamos.features.catalog.domain.model.CatalogAvailability
import com.upchiapas.misprestamos.features.catalog.domain.model.ReceptionStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

private class NoOpActuator : ActuatorRepository {
    override fun trigger(pattern: HapticPattern): Result<Unit> = Result.success(Unit)
    override fun cancel() {}
    override fun isActuatorAvailable(): Boolean = false
}

class CatalogFlowTest {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private class FakeCatalogDao : CatalogDao {
        private val store = MutableStateFlow<List<CatalogItemEntity>>(emptyList())
        override fun observeAll(): Flow<List<CatalogItemEntity>> = store
        override suspend fun upsert(item: CatalogItemEntity) {
            store.value = store.value.filterNot { it.id == item.id } + item
        }
        override suspend fun upsertAll(items: List<CatalogItemEntity>) {
            items.forEach { upsert(it) }
        }
        override suspend fun deleteById(id: String) {
            store.value = store.value.filterNot { it.id == id }
        }
        override suspend fun clearAll() {
            store.value = emptyList()
        }
    }

    private class FakeCatalogApi(private val json: Json) : CatalogApi {
        private var currentAvailability = "AVAILABLE"
        private var currentReception = "PENDING"
        private var requestedBy: String? = null

        private fun itemJson(): JsonElement = json.parseToJsonElement(
            """
            {
              "item": {
                "id": "cat-1",
                "title": "Taladro inalambrico 18V",
                "category": "Herramientas",
                "condition": "Como nuevo",
                "specifications": "Incluye 2 baterias",
                "ownerId": "u-1",
                "ownerName": "Ana Prestamista",
                "ownerEmail": "ana@prestamos.app",
                "availability": "$currentAvailability",
                "requestedByEmail": ${requestedBy?.let { "\"$it\"" } ?: "null"},
                "receptionStatus": "$currentReception"
              }
            }
            """.trimIndent()
        )

        override suspend fun getCatalogItems(onlyAvailable: Boolean): JsonElement =
            json.parseToJsonElement("""{"items":[]}""")

        override suspend fun createCatalogItem(request: CreateCatalogItemRequestDto): JsonElement =
            itemJson()

        override suspend fun requestCatalogItem(id: String): JsonElement {
            currentAvailability = "REQUESTED"
            requestedBy = "jake@prestamos.app"
            return itemJson()
        }

        override suspend fun approveCatalogItem(id: String, request: ApproveCatalogRequestDto): JsonElement {
            currentAvailability = "ON_LOAN"
            return itemJson()
        }

        override suspend fun rejectCatalogItem(id: String): JsonElement {
            currentAvailability = "AVAILABLE"
            requestedBy = null
            currentReception = "PENDING"
            return itemJson()
        }

        override suspend fun confirmReception(id: String): JsonElement {
            currentReception = "CONFIRMED"
            return itemJson()
        }

        override suspend fun deleteCatalogItem(id: String): Response<ResponseBody> =
            Response.success("{}".toResponseBody())
    }

    @Test
    fun `flujo completo publicar solicitar aprobar y confirmar recepcion`() = runTest {
        val repo = CatalogRepositoryImpl(
            catalogApi = FakeCatalogApi(json),
            catalogDao = FakeCatalogDao(),
            mediaUploadRepository = object : MediaUploadRepository {
                override suspend fun uploadPhotoIfLocal(photoUri: String?): String? = photoUri
            },
            syncEventBus = SyncEventBus(),
            actuatorRepository = NoOpActuator(),
            apiErrorMapper = ApiErrorMapper(json),
            json = json
        )

        val pubRes = repo.publishItem(
            title = "Taladro inalambrico 18V",
            category = "Herramientas",
            condition = "Como nuevo",
            specifications = "Incluye 2 baterias",
            photoUri = null,
            locationLabel = "Tuxtla Gutierrez",
            latitude = 16.7516,
            longitude = -93.1161
        )
        val published = (pubRes as NetworkResult.Success).data
        assertEquals(CatalogAvailability.AVAILABLE, published.availability)
        assertTrue(published.canBeRequestedBy("jake@prestamos.app"))

        val requested = (repo.requestItem(published.id) as NetworkResult.Success).data
        assertEquals(CatalogAvailability.REQUESTED, requested.availability)
        assertEquals("jake@prestamos.app", requested.requestedByEmail)

        val approved = (repo.approveRequest(published.id) as NetworkResult.Success).data
        assertEquals(CatalogAvailability.ON_LOAN, approved.availability)
        assertEquals(ReceptionStatus.PENDING, approved.receptionStatus)
        assertTrue(approved.canConfirmReceptionBy("jake@prestamos.app"))

        val confirmed = (repo.confirmReception(published.id) as NetworkResult.Success).data
        assertEquals(ReceptionStatus.CONFIRMED, confirmed.receptionStatus)
    }
}
