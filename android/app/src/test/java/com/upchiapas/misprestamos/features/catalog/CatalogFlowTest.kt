package com.upchiapas.misprestamos.features.catalog

import com.upchiapas.misprestamos.core.hardware.actuator.domain.model.HapticPattern
import com.upchiapas.misprestamos.core.hardware.actuator.domain.repository.ActuatorRepository
import com.upchiapas.misprestamos.core.notifications.SyncEventBus
import com.upchiapas.misprestamos.features.catalog.data.CatalogRepository
import com.upchiapas.misprestamos.features.catalog.domain.model.CatalogAvailability
import com.upchiapas.misprestamos.features.catalog.domain.model.ReceptionStatus
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private class NoOpActuator : ActuatorRepository {
    override fun trigger(pattern: HapticPattern): Result<Unit> = Result.success(Unit)
    override fun cancel() {}
    override fun isActuatorAvailable(): Boolean = false
}

class CatalogFlowTest {

    @Test
    fun `flujo completo publicar solicitar aprobar y confirmar recepcion`() = runTest {
        val repo = CatalogRepository(
            syncEventBus = SyncEventBus(),
            actuatorRepository = NoOpActuator()
        )

        val published = repo.publishItem(
            title = "Taladro inalambrico 18V",
            category = "Herramientas",
            condition = "Como nuevo",
            specifications = "Incluye 2 baterias, cargador rapido y brocas",
            ownerName = "Ana Prestamista",
            ownerEmail = "ana@prestamos.app",
            photoUri = null,
            locationLabel = "Tuxtla Gutierrez",
            latitude = 16.7516,
            longitude = -93.1161
        )

        assertEquals(CatalogAvailability.AVAILABLE, published.availability)
        assertTrue(published.canBeRequestedBy("jake@prestamos.app"))

        val requested = repo.requestItem(published.id, "jake@prestamos.app").getOrThrow()
        assertEquals(CatalogAvailability.REQUESTED, requested.availability)
        assertEquals("jake@prestamos.app", requested.requestedByEmail)

        val approved = repo.approveRequest(published.id, "ana@prestamos.app").getOrThrow()
        assertEquals(CatalogAvailability.ON_LOAN, approved.availability)
        assertEquals(ReceptionStatus.PENDING, approved.receptionStatus)
        assertTrue(approved.canConfirmReceptionBy("jake@prestamos.app"))

        val confirmed = repo.confirmReception(published.id, "jake@prestamos.app").getOrThrow()
        assertEquals(ReceptionStatus.CONFIRMED, confirmed.receptionStatus)
    }
}
