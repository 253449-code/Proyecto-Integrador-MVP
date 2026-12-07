package com.upchiapas.misprestamos.features.loans.presentation.viewmodels

import androidx.lifecycle.SavedStateHandle
import com.upchiapas.misprestamos.core.hardware.actuator.domain.model.HapticPattern
import com.upchiapas.misprestamos.core.hardware.actuator.domain.repository.ActuatorRepository
import com.upchiapas.misprestamos.core.hardware.camera.domain.model.CapturedPhoto
import com.upchiapas.misprestamos.core.hardware.camera.domain.repository.CameraRepository
import com.upchiapas.misprestamos.core.hardware.gps.domain.model.LocationPoint
import com.upchiapas.misprestamos.core.hardware.gps.domain.repository.GpsRepository
import com.upchiapas.misprestamos.core.network.NetworkResult
import com.upchiapas.misprestamos.core.notifications.SyncEventBus
import com.upchiapas.misprestamos.core.notifications.SyncTopic
import com.upchiapas.misprestamos.features.loans.domain.model.Loan
import com.upchiapas.misprestamos.features.loans.domain.repository.LoanRepository
import com.upchiapas.misprestamos.features.loans.domain.usecase.CreateLoanUseCase
import com.upchiapas.misprestamos.features.loans.domain.usecase.GetLoanByIdUseCase
import com.upchiapas.misprestamos.features.loans.domain.usecase.UpdateLoanUseCase
import com.upchiapas.misprestamos.util.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class LoanFormViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private class FakeLoanRepository : LoanRepository {
        override fun observeCachedLoans(): Flow<List<Loan>> = MutableStateFlow(emptyList())
        override suspend fun syncLoans(): NetworkResult<List<Loan>> = NetworkResult.Success(emptyList())
        override suspend fun getLoanById(id: String): NetworkResult<Loan> = throw NotImplementedError()
        override suspend fun createLoan(
            itemName: String,
            description: String,
            borrowerName: String,
            borrowerEmail: String,
            loanDate: LocalDate,
            promisedReturnDate: LocalDate,
            photoUri: String?,
            latitude: Double?,
            longitude: Double?,
            notes: String
        ): NetworkResult<Loan> {
            return NetworkResult.Success(
                Loan(
                    id = "l-1",
                    itemName = itemName,
                    description = description,
                    lenderId = "u1",
                    lenderName = "Ana",
                    borrowerId = null,
                    borrowerName = borrowerName,
                    borrowerEmail = borrowerEmail,
                    loanDate = loanDate,
                    promisedReturnDate = promisedReturnDate,
                    actualReturnDate = null,
                    photoUri = photoUri,
                    latitude = latitude,
                    longitude = longitude,
                    notes = notes,
                    createdAtMillis = 1L
                )
            )
        }
        override suspend fun updateLoan(
            id: String,
            itemName: String,
            description: String,
            borrowerName: String,
            borrowerEmail: String,
            promisedReturnDate: LocalDate,
            notes: String
        ): NetworkResult<Loan> = throw NotImplementedError()
        override suspend fun markAsReturned(
            id: String,
            actualReturnDate: LocalDate,
            latitude: Double?,
            longitude: Double?
        ): NetworkResult<Loan> = throw NotImplementedError()
        override suspend fun rateLoan(id: String, rating: Int): NetworkResult<Loan> = throw NotImplementedError()
        override suspend fun deleteLoan(id: String): NetworkResult<Unit> = NetworkResult.Success(Unit)
    }

    private class FakeCameraRepository : CameraRepository {
        override fun isCameraAvailable(): Boolean = true
        override fun createTempPhotoUri(): Result<CapturedPhoto> =
            Result.success(CapturedPhoto("content://photo.jpg", 1L))
        override fun releaseResources() {}
    }

    private class NoOpActuator : ActuatorRepository {
        override fun trigger(pattern: HapticPattern): Result<Unit> = Result.success(Unit)
        override fun cancel() {}
        override fun isActuatorAvailable(): Boolean = false
    }

    private fun createViewModel(
        gpsFlow: Flow<Result<LocationPoint>>,
        syncEventBus: SyncEventBus = SyncEventBus()
    ): LoanFormViewModel {
        val repo = FakeLoanRepository()
        return LoanFormViewModel(
            savedStateHandle = SavedStateHandle(),
            getLoanByIdUseCase = GetLoanByIdUseCase(repo),
            createLoanUseCase = CreateLoanUseCase(repo),
            updateLoanUseCase = UpdateLoanUseCase(repo),
            cameraRepository = FakeCameraRepository(),
            gpsRepository = object : GpsRepository {
                override fun isGpsAvailable(): Boolean = true
                override fun observeLocation(intervalMillis: Long): Flow<Result<LocationPoint>> = gpsFlow
            },
            actuatorRepository = NoOpActuator(),
            syncEventBus = syncEventBus
        )
    }

    @Test
    fun `save valida campos obligatorios y rango de fechas`() {
        val vm = createViewModel(emptyFlow())
        vm.save()
        assertNotNull(vm.uiState.value.errorMessage)

        vm.onItemNameChange("Laptop")
        vm.onBorrowerNameChange("Carlos")
        vm.onBorrowerEmailChange("carlos@test.com")
        vm.onLoanDateChange(LocalDate.of(2026, 12, 10))
        vm.onPromisedReturnDateChange(LocalDate.of(2026, 12, 5))
        vm.save()

        assertEquals(
            "La fecha de devolucion no puede ser anterior a la de prestamo",
            vm.uiState.value.errorMessage
        )
    }

    @Test
    fun `captureCurrentLocation aplica timeout cuando GPS no emite`() = runTest {
        val vm = createViewModel(flow { delay(20_000L) })

        vm.captureCurrentLocation()
        advanceTimeBy(12_100L)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isCapturingLocation)
        assertEquals("No se pudo obtener la senal GPS a tiempo", vm.uiState.value.errorMessage)
    }

    @Test
    fun `save exitoso emite SyncTopic LOANS`() = runTest {
        val bus = SyncEventBus()
        val emitted = mutableListOf<SyncTopic>()
        val job = launch { bus.events.collect { emitted.add(it) } }

        val vm = createViewModel(
            flow { emit(Result.success(LocationPoint(16.75, -93.11, 5f, 1L))) },
            bus
        )
        vm.onItemNameChange("Laptop")
        vm.onBorrowerNameChange("Carlos")
        vm.onBorrowerEmailChange("carlos@test.com")
        vm.onLoanDateChange(LocalDate.of(2026, 12, 1))
        vm.onPromisedReturnDateChange(LocalDate.of(2026, 12, 10))
        vm.save()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.savedSuccessfully)
        assertTrue(emitted.contains(SyncTopic.LOANS))
        job.cancel()
    }
}
