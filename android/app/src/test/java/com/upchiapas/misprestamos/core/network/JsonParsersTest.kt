package com.upchiapas.misprestamos.core.network

import com.upchiapas.misprestamos.features.auth.data.remote.dto.AuthResponseDto
import com.upchiapas.misprestamos.features.auth.data.remote.mapper.toSession
import com.upchiapas.misprestamos.features.extensions.data.remote.dto.LoanExtensionDto
import com.upchiapas.misprestamos.features.extensions.data.remote.mapper.toDomain
import com.upchiapas.misprestamos.features.history.data.remote.dto.LoanStatisticsDto
import com.upchiapas.misprestamos.features.history.data.remote.mapper.toDomain
import com.upchiapas.misprestamos.features.loans.data.remote.dto.LoanDto
import com.upchiapas.misprestamos.features.loans.data.remote.mapper.toDomain
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
                  "returnLatitude": 16.7516,
                  "returnLongitude": -93.1161,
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
        assertEquals(16.7516, domain.first().returnLatitude ?: 0.0, 0.0001)
    }

    @Test
    fun `decodeObject parsea estadisticas envueltas en clave stats`() {
        val rawJson = """
            {
              "stats": {
                "activeCount": 4,
                "overdueCount": 2,
                "returnedCount": 9
              }
            }
        """.trimIndent()

        val element = json.parseToJsonElement(rawJson)
        val dto = JsonParsers.decodeObject<LoanStatisticsDto>(json, element, "stats", "statistics", "data")
        val stats = dto.toDomain()

        assertEquals(4, stats.activeCount)
        assertEquals(2, stats.overdueCount)
        assertEquals(9, stats.returnedCount)
    }

    @Test
    fun `decodeList parsea extensiones y parseTimestampMillis soporta ISO y numerico`() {
        val rawJson = """
            {
              "extensions": [
                {
                  "id": "ext-1",
                  "loanId": "loan-1",
                  "itemName": "Camara",
                  "requesterName": "Carlos",
                  "requestedDate": "2026-12-20",
                  "reason": "Proyecto",
                  "status": "PENDIENTE",
                  "createdAt": "2026-12-01T12:00:00Z"
                }
              ]
            }
        """.trimIndent()

        val element = json.parseToJsonElement(rawJson)
        val dtos = JsonParsers.decodeList<LoanExtensionDto>(json, element, "extensions", "data")
        val domain = dtos.map { it.toDomain() }

        assertEquals(1, domain.size)
        assertEquals("ext-1", domain.first().id)
        assertEquals(LocalDate.of(2026, 12, 20), domain.first().requestedDate)
        assertTrue(domain.first().createdAtMillis > 0L)
        assertEquals(1700000000000L, JsonParsers.parseTimestampMillis(null, 1700000000000L))
    }
}
