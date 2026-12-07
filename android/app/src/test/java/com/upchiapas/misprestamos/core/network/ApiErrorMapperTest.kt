package com.upchiapas.misprestamos.core.network

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

class ApiErrorMapperTest {

    private val mapper = ApiErrorMapper(
        Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
        }
    )

    @Test
    fun `maps SocketTimeoutException to timeout message`() {
        val result = mapper.map(SocketTimeoutException("timeout"))
        assertTrue(result.message.contains("tardo demasiado", ignoreCase = true))
    }

    @Test
    fun `maps UnknownHostException to dns message`() {
        val result = mapper.map(UnknownHostException("host"))
        assertTrue(result.message.contains("localizar el servidor", ignoreCase = true))
    }

    @Test
    fun `maps SSLException to ssl message`() {
        val result = mapper.map(SSLException("ssl"))
        assertTrue(result.message.contains("SSL", ignoreCase = true))
    }

    @Test
    fun `maps generic IOException to offline message`() {
        val result = mapper.map(IOException("network down"))
        assertEquals("Sin conexion con el servidor. Verifica tu red", result.message)
    }

    @Test
    fun `maps SerializationException to parse error message`() {
        val result = mapper.map(SerializationException("bad json"))
        assertTrue(result.message.contains("procesar la respuesta", ignoreCase = true))
    }

    @Test
    fun `maps 503 HttpException to server starting message`() {
        val response = Response.error<String>(
            503,
            "<html>503</html>".toResponseBody("text/html".toMediaType())
        )
        val result = mapper.map(HttpException(response))
        assertEquals(503, result.statusCode)
        assertTrue(result.message.contains("503"))
        assertTrue(result.message.contains("iniciando", ignoreCase = true))
    }
}
