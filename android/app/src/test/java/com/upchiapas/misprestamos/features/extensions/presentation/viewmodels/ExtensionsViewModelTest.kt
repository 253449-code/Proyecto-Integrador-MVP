package com.upchiapas.misprestamos.features.extensions.presentation.viewmodels

import com.upchiapas.misprestamos.core.hardware.actuator.domain.model.HapticPattern
import com.upchiapas.misprestamos.core.hardware.actuator.domain.repository.ActuatorRepository
import com.upchiapas.misprestamos.core.network.NetworkResult
import com.upchiapas.misprestamos.core.notifications.SyncEventBus
import com.upchiapas.misprestamos.core.notifications.SyncTopic
import com.upchiapas.misprestamos.core.session.domain.model.UserRole
import com.upchiapas.misprestamos.core.session.domain.model.UserSession
import com.upchiapas.misprestamos.core.session.domain.repository.SessionRepository
import com.upchiapas.misprestamos.features.extensions.domain.model.ExtensionStatus
import com.upchiapas.misprestamos.features.extensions.domain.model.LoanExtension
import com.upchiapas.misprestamos.features.extensions.domain.repository.ExtensionRepository
import com.upchiapas.misprestamos.features.extensions.domain.usecase.GetExtensionsUseCase
import com.upchiapas.misprestamos.features.extensions.domain.usecase.RespondExtensionUseCase
import com.upchiapas.misprestamos.features.loans.domain.model.Loan
import com.upchiapas.misprestamos.features.loans.domain.repository.LoanRepository
import com.upchiapas.misprestamos.features.loans.domain.usecase.SyncLoansUseCase
import com.upchiapas.misprestamos.util.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class ExtensionsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private class FakeExtensionRepository : ExtensionRepository {
        var lastNote: String? = null
        private var stored = listOf(
            LoanExtension(
                id = "ext-1",
                loanId = "loan-1",
                itemName = "Proyector",
                requesterName = "Carlos",
                requestedDate = LocalDate.of(2026, 12, 20),
                reason = "Evento escolar",
                status = ExtensionStatus.PENDIENTE,
                responseNote = null,
                createdAtMillis = 1L
            )
        )

        override suspend fun getExtensions(): NetworkResult<List<LoanExtension>> {
            return NetworkResult.Success(stored)
        }

        override suspend fun requestExtension(
            loanId: String,
            requestedDate: LocalDate,
            reason: String
        ): NetworkResult<LoanExtension> = throw NotImplementedError()

        override suspend fun respondExtension(
            extensionId: String,
            approve: Boolean,
            responseNote: String?
        ): NetworkResult<LoanExtension> {
            lastNote = responseNote
            val updated = stored.first { it.id == extensionId }.copy(
                status = if (approve) ExtensionStatus.APROBADA else ExtensionStatus.RECHAZADA,
                responseNote = responseNote
            )
            stored = stored.map { if (it.id == extensionId) updated else it }
            return NetworkResult.Success(updated)
        }
    }

    private class FakeLoanRepository : LoanRepository {
        var syncCalls = 0
        override fun observeCachedLoans(): Flow<List<Loan>> = MutableStateFlow(emptyList())
        override suspend fun syncLoans(): NetworkResult<List<Loan>> {
            syncCalls += 1
            return NetworkResult.Success(emptyList())
        }
        override suspend fun getLoanById(id: String): NetworkResult<Loan> = throw NotImplementedError()
        override suspend fun createLoan(
            itemName: String, description: String, borrowerName: String, borrowerEmail: String,
            loanDate: LocalDate, promisedReturnDate: LocalDate, photoUri: String?,
            latitude: Double?, longitude: Double?, notes: String
        ): NetworkResult<Loan> = throw NotImplementedError()
        override suspend fun updateLoan(
            id: String, itemName: String, description: String, borrowerName: String,
            borrowerEmail: String, promisedReturnDate: LocalDate, notes: String
        ): NetworkResult<Loan> = throw NotImplementedError()
        override suspend fun markAsReturned(
            id: String, actualReturnDate: LocalDate, latitude: Double?, longitude: Double?
        ): NetworkResult<Loan> = throw NotImplementedError()
        override suspend fun rateLoan(id: String, rating: Int): NetworkResult<Loan> = throw NotImplementedError()
        override suspend fun deleteLoan(id: String): NetworkResult<Unit> = NetworkResult.Success(Unit)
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

    private class NoOpActuator : ActuatorRepository {
        override fun trigger(pattern: HapticPattern): Result<Unit> = Result.success(Unit)
        override fun cancel() {}
        override fun isActuatorAvailable(): Boolean = false
    }

    @Test
    fun `aprobar prorroga con nota sincroniza prestamos y emite eventos en SyncEventBus`() = runTest {
        val extRepo = FakeExtensionRepository()
        val loanRepo = FakeLoanRepository()
        val bus = SyncEventBus()
        val topics = mutableListOf<SyncTopic>()
        val job = launch { bus.events.collect { topics.add(it) } }

        val vm = ExtensionsViewModel(
            getExtensionsUseCase = GetExtensionsUseCase(extRepo),
            respondExtensionUseCase = RespondExtensionUseCase(extRepo),
            syncLoansUseCase = SyncLoansUseCase(loanRepo),
            sessionRepository = FakeSessionRepository(),
            actuatorRepository = NoOpActuator(),
            syncEventBus = bus
        )
        advanceUntilIdle()

        vm.respond("ext-1", approve = true, note = "De acuerdo")
        advanceUntilIdle()

        assertEquals("De acuerdo", extRepo.lastNote)
        assertEquals(1, loanRepo.syncCalls)
        assertEquals(ExtensionStatus.APROBADA, vm.uiState.value.extensions.first().status)
        assertTrue(topics.contains(SyncTopic.LOANS))
        assertTrue(topics.contains(SyncTopic.EXTENSIONS))
        job.cancel()
    }
}
