package com.upchiapas.misprestamos.core.network

import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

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
                    else -> "Error del servidor ($code)"
                }
                NetworkResult.Error(
                    message = parsedMessage ?: fallback,
                    statusCode = code,
                    isUnauthorized = code == 401
                )
            }
            is IOException -> NetworkResult.Error(
                message = "Sin conexion con el servidor. Verifica tu red"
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
