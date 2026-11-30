package com.upchiapas.misprestamos.features.loans

import com.upchiapas.misprestamos.features.loans.domain.model.Loan
import com.upchiapas.misprestamos.features.loans.domain.model.LoanStatus
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class LoanDomainModelTest {

    @Test
    fun statusIsReturnedWhenActualReturnDateExists() {
        val loan = createSampleLoan(
            promisedReturnDate = LocalDate.of(2026, 11, 20),
            actualReturnDate = LocalDate.of(2026, 11, 21)
        )
        assertEquals(LoanStatus.DEVUELTO, loan.status(LocalDate.of(2026, 11, 30)))
    }

    @Test
    fun statusIsOverdueWhenPromisedDatePassedAndNotReturned() {
        val loan = createSampleLoan(
            promisedReturnDate = LocalDate.of(2026, 11, 25),
            actualReturnDate = null
        )
        assertEquals(LoanStatus.VENCIDO, loan.status(LocalDate.of(2026, 11, 30)))
    }

    @Test
    fun statusIsActiveWhenPromisedDateIsTodayOrFuture() {
        val loan = createSampleLoan(
            promisedReturnDate = LocalDate.of(2026, 12, 2),
            actualReturnDate = null
        )
        assertEquals(LoanStatus.ACTIVO, loan.status(LocalDate.of(2026, 11, 30)))
        assertEquals(2L, loan.daysRemaining(LocalDate.of(2026, 11, 30)))
    }

    private fun createSampleLoan(
        promisedReturnDate: LocalDate,
        actualReturnDate: LocalDate?
    ): Loan {
        return Loan(
            id = "loan-1",
            itemName = "Taladro Bosch",
            description = "Con maletin",
            lenderId = "u1",
            lenderName = "Aaron",
            borrowerId = "u2",
            borrowerName = "Carlos",
            borrowerEmail = "carlos@ejemplo.com",
            loanDate = LocalDate.of(2026, 11, 15),
            promisedReturnDate = promisedReturnDate,
            actualReturnDate = actualReturnDate,
            photoUri = null,
            latitude = null,
            longitude = null,
            notes = "",
            createdAtMillis = 1763200000000L
        )
    }
}
