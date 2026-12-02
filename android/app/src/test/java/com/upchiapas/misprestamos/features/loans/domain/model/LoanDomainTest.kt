package com.upchiapas.misprestamos.features.loans.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class LoanDomainTest {

    private fun sampleLoan(
        promisedReturnDate: LocalDate,
        actualReturnDate: LocalDate? = null
    ) = Loan(
        id = "loan-1",
        itemName = "Taladro Bosch",
        description = "Con cargador y maletin",
        lenderId = "lender-1",
        lenderName = "Aaron",
        borrowerId = "borrower-1",
        borrowerName = "Carlos",
        borrowerEmail = "carlos@ejemplo.com",
        loanDate = LocalDate.of(2026, 11, 25),
        promisedReturnDate = promisedReturnDate,
        actualReturnDate = actualReturnDate,
        photoUri = null,
        latitude = 16.6156,
        longitude = -93.0912,
        notes = "",
        createdAtMillis = 1796074105218L
    )

    @Test
    fun `status devuelve ACTIVO cuando la fecha prometida es hoy o futura`() {
        val ref = LocalDate.of(2026, 12, 1)
        val loan = sampleLoan(promisedReturnDate = LocalDate.of(2026, 12, 5))

        assertEquals(LoanStatus.ACTIVO, loan.status(ref))
        assertEquals(4L, loan.daysRemaining(ref))
    }

    @Test
    fun `status devuelve VENCIDO cuando la fecha prometida ya paso y no hay devolucion`() {
        val ref = LocalDate.of(2026, 12, 1)
        val loan = sampleLoan(promisedReturnDate = LocalDate.of(2026, 11, 28))

        assertEquals(LoanStatus.VENCIDO, loan.status(ref))
        assertEquals(-3L, loan.daysRemaining(ref))
    }

    @Test
    fun `status devuelve DEVUELTO cuando existe actualReturnDate`() {
        val ref = LocalDate.of(2026, 12, 10)
        val loan = sampleLoan(
            promisedReturnDate = LocalDate.of(2026, 11, 28),
            actualReturnDate = LocalDate.of(2026, 11, 27)
        )

        assertEquals(LoanStatus.DEVUELTO, loan.status(ref))
    }
}
