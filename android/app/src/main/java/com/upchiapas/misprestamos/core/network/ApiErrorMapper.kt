package com.upchiapas.misprestamos.core.network

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.inject.Inject
import javax.inject.Singleton
import javax.net.ssl.SSLException

@Singleton
class ApiErrorMapper @Inject constructor(
    private val json: Json
) {
    fun map(throwable: Throwable): NetworkResult.Error {
        return when (throwable) {
            is HttpException -> {
                val code = throwable.code()
                val rawBody = throwable.response()?.errorBody()?.string()
                val parsedMessage = parseErrorMessage(rawBody)
                val fallback = when (code) {
                    400 -> "Solicitud invalida"
                    401 -> "Sesion expirada. Inicia sesion nuevamente"
                    403 -> "No tienes permisos para realizar esta accion"
                    404 -> "Recurso no encontrado"
                    409 -> "El registro ya existe"
                    502, 503, 504 -> "El servidor se esta iniciando o no esta disponible ($code). Intenta en unos segundos"
                    else -> "Error del servidor ($code)"
                }
                NetworkResult.Error(
                    message = parsedMessage ?: fallback,
                    statusCode = code,
                    isUnauthorized = code == 401
                )
            }
            is SocketTimeoutException -> NetworkResult.Error(
                message = "El servidor tardo demasiado en responder. Intenta de nuevo en unos segundos"
            )
            is UnknownHostException -> NetworkResult.Error(
                message = "No se pudo localizar el servidor. Verifica tu conexion a internet"
            )
            is ConnectException -> NetworkResult.Error(
                message = "No se pudo conectar con el servidor. Verifica tu red o intenta mas tarde"
            )
            is SSLException -> NetworkResult.Error(
                message = "Error de seguridad SSL al conectar con el servidor"
            )
            is IOException -> NetworkResult.Error(
                message = "Sin conexion con el servidor. Verifica tu red"
            )
            is SerializationException -> NetworkResult.Error(
                message = "Error al procesar la respuesta del servidor"
            )
            else -> NetworkResult.Error(
                message = throwable.message ?: "Ocurrio un error inesperado"
            )
        }
    }

    private fun parseErrorMessage(rawBody: String?): String? {
        if (rawBody.isNullOrBlank()) return null
        return runCatching {
            val dto = json.decodeFromString<ApiErrorDto>(rawBody)
            dto.message ?: dto.error
        }.getOrNull()
    }
}
