package com.upchiapas.misprestamos.features.catalog.presentation

import com.upchiapas.misprestamos.core.hardware.camera.domain.model.CapturedPhoto
import com.upchiapas.misprestamos.core.hardware.camera.domain.repository.CameraRepository
import com.upchiapas.misprestamos.core.hardware.gps.domain.model.LocationPoint
import com.upchiapas.misprestamos.core.hardware.gps.domain.repository.GpsRepository
import com.upchiapas.misprestamos.core.network.NetworkResult
import com.upchiapas.misprestamos.core.notifications.SyncEventBus
import com.upchiapas.misprestamos.core.session.domain.model.UserRole
import com.upchiapas.misprestamos.core.session.domain.model.UserSession
import com.upchiapas.misprestamos.core.session.domain.repository.SessionRepository
import com.upchiapas.misprestamos.features.catalog.data.CatalogRepository
import com.upchiapas.misprestamos.features.catalog.domain.model.CatalogAvailability
import com.upchiapas.misprestamos.features.catalog.domain.model.CatalogItem
import com.upchiapas.misprestamos.features.catalog.domain.model.ReceptionStatus
import com.upchiapas.misprestamos.util.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CatalogViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private class FakeCatalogRepository : CatalogRepository {
        private val store = MutableStateFlow<List<CatalogItem>>(emptyList())
        override val items: Flow<List<CatalogItem>> = store

        override suspend fun syncCatalog(): NetworkResult<List<CatalogItem>> =
            NetworkResult.Success(store.value)

        override suspend fun publishItem(
            title: String,
            category: String,
            condition: String,
            specifications: String,
            photoUri: String?,
            locationLabel: String?,
            latitude: Double?,
            longitude: Double?
        ): NetworkResult<CatalogItem> {
            val item = CatalogItem(
                id = "cat-1",
                title = title,
                category = category,
                condition = condition,
                specifications = specifications,
                ownerName = "Ana",
                ownerEmail = "ana@test.com",
                photoUri = photoUri,
                locationLabel = locationLabel,
                latitude = latitude,
                longitude = longitude
            )
            store.value = listOf(item)
            return NetworkResult.Success(item)
        }

        override suspend fun requestItem(itemId: String): NetworkResult<CatalogItem> {
            val updated = store.value.first { it.id == itemId }.copy(
                availability = CatalogAvailability.REQUESTED,
                requestedByEmail = "carlos@test.com"
            )
            store.value = listOf(updated)
            return NetworkResult.Success(updated)
        }

        override suspend fun approveRequest(
            itemId: String,
            promisedReturnDate: String?
        ): NetworkResult<CatalogItem> {
            val updated = store.value.first { it.id == itemId }.copy(
                availability = CatalogAvailability.ON_LOAN,
                receptionStatus = ReceptionStatus.PENDING
            )
            store.value = listOf(updated)
            return NetworkResult.Success(updated)
        }

        override suspend fun rejectRequest(itemId: String): NetworkResult<CatalogItem> {
            val updated = store.value.first { it.id == itemId }.copy(
                availability = CatalogAvailability.AVAILABLE,
                requestedByEmail = null,
                receptionStatus = ReceptionStatus.PENDING
            )
            store.value = listOf(updated)
            return NetworkResult.Success(updated)
        }

        override suspend fun confirmReception(itemId: String): NetworkResult<CatalogItem> {
            val updated = store.value.first { it.id == itemId }.copy(
                receptionStatus = ReceptionStatus.CONFIRMED
            )
            store.value = listOf(updated)
            return NetworkResult.Success(updated)
        }

        override suspend fun deleteItem(itemId: String): NetworkResult<Unit> {
            store.value = emptyList()
            return NetworkResult.Success(Unit)
        }
    }

    private class FakeSessionRepository : SessionRepository {
        private val flow = MutableStateFlow<UserSession?>(
            UserSession("tok", "u1", "Ana", "ana@test.com", UserRole.PRESTAMISTA)
        )
        override val sessionFlow: Flow<UserSession?> = flow
        override suspend fun getSession(): UserSession? = flow.value
        override suspend fun getToken(): String? = flow.value?.token
        override suspend fun saveSession(session: UserSession) { flow.value = session }
        override suspend fun clearSession() { flow.value = null }
    }

    @Test
    fun `flujo publicar solicitar aprobar y confirmar recepcion sin reflexion`() = runTest {
        val repo = FakeCatalogRepository()
        val vm = CatalogViewModel(
            catalogRepository = repo,
            sessionRepository = FakeSessionRepository(),
            cameraRepository = object : CameraRepository {
                override fun isCameraAvailable(): Boolean = true
                override fun createTempPhotoUri() = Result.success(CapturedPhoto("content://p.jpg", 1L))
                override fun releaseResources() {}
            },
            gpsRepository = object : GpsRepository {
                override fun isGpsAvailable(): Boolean = true
                override fun observeLocation(intervalMillis: Long): Flow<Result<LocationPoint>> = emptyFlow()
            },
            syncEventBus = SyncEventBus()
        )

        val collectedItems = mutableListOf<List<CatalogItem>>()
        val uiStates = mutableListOf<CatalogUiState>()
        val job1 = launch { vm.filteredItems.collect { collectedItems.add(it) } }
        val job2 = launch { vm.uiState.collect { uiStates.add(it) } }
        advanceUntilIdle()

        assertEquals("ana@test.com", uiStates.last().currentUserEmail)

        vm.publishCatalogItem(
            title = "Osciloscopio",
            category = "Electronica",
            condition = "Nuevo",
            specifications = "100 MHz",
            photoUri = null,
            locationLabel = "Lab 2"
        )
        advanceUntilIdle()
        assertEquals(1, collectedItems.last().size)
        assertEquals(CatalogAvailability.AVAILABLE, collectedItems.last().first().availability)

        vm.requestItem("cat-1")
        advanceUntilIdle()
        assertEquals(CatalogAvailability.REQUESTED, collectedItems.last().first().availability)

        vm.approveRequest("cat-1", "2026-12-20")
        advanceUntilIdle()
        assertEquals(CatalogAvailability.ON_LOAN, collectedItems.last().first().availability)

        vm.confirmReception("cat-1")
        advanceUntilIdle()
        assertEquals(ReceptionStatus.CONFIRMED, collectedItems.last().first().receptionStatus)

        vm.deleteItem("cat-1")
        advanceUntilIdle()
        assertTrue(collectedItems.last().isEmpty())

        job1.cancel()
        job2.cancel()
    }
}
