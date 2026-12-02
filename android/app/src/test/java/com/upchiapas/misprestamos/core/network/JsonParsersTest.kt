package com.upchiapas.misprestamos.core.network

import com.upchiapas.misprestamos.features.auth.data.remote.dto.AuthResponseDto
import com.upchiapas.misprestamos.features.auth.data.remote.mapper.toSession
import com.upchiapas.misprestamos.features.loans.data.remote.dto.LoanDto
import com.upchiapas.misprestamos.features.loans.data.remote.mapper.toDomain
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class JsonParsersTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    @Test
    fun `decodeObject parsea AuthResponseDto con user anidado`() {
        val rawJson = """
            {
              "token": "jwt-token-123",
              "user": {
                "id": "6e09d420",
                "fullName": "qsito",
                "email": "hola@gmail.com",
                "role": "PRESTAMISTA"
              }
            }
        """.trimIndent()

        val element = json.parseToJsonElement(rawJson)
        val dto = JsonParsers.decodeObject<AuthResponseDto>(json, element, "data")
        val session = dto.toSession()

        assertEquals("jwt-token-123", session.token)
        assertEquals("qsito", session.fullName)
        assertEquals("PRESTAMISTA", session.role.name)
    }

    @Test
    fun `decodeList parsea lista de prestamos envuelta en clave loans`() {
        val rawJson = """
            {
              "loans": [
                {
                  "id": "loan-100",
                  "itemName": "Laptop Dell",
                  "description": "Latitude 5420",
                  "lenderId": "u-1",
                  "lenderName": "Aaron",
                  "borrowerName": "Luis",
                  "borrowerEmail": "luis@test.com",
                  "loanDate": "2026-12-01",
                  "promisedReturnDate": "2026-12-08",
                  "notes": "Con cargador"
                }
              ]
            }
        """.trimIndent()

        val element = json.parseToJsonElement(rawJson)
        val dtos = JsonParsers.decodeList<LoanDto>(json, element, "loans", "data")
        val domain = dtos.map { it.toDomain() }

        assertEquals(1, domain.size)
        assertEquals("Laptop Dell", domain.first().itemName)
        assertEquals(LocalDate.of(2026, 12, 8), domain.first().promisedReturnDate)
    }
}
