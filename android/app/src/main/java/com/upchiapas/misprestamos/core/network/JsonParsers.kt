package com.upchiapas.misprestamos.core.network

import com.upchiapas.misprestamos.BuildConfig
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import java.net.URI
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId

object JsonParsers {

    inline fun <reified T> decodeList(
        json: Json,
        element: JsonElement,
        vararg candidateKeys: String
    ): List<T> {
        val arrayElement = when (element) {
            is JsonArray -> element
            is JsonObject -> {
                val keys = candidateKeys.toList() + listOf("data", "items", "results")
                keys.firstNotNullOfOrNull { key ->
                    val candidate = element[key]
                    when (candidate) {
                        is JsonArray -> candidate
                        is JsonObject -> {
                            keys.firstNotNullOfOrNull { nestedKey -> candidate[nestedKey] as? JsonArray }
                        }
                        else -> null
                    }
                }
            }
            else -> null
        } ?: return emptyList()

        return json.decodeFromJsonElement<List<T>>(arrayElement)
    }

    inline fun <reified T> decodeObject(
        json: Json,
        element: JsonElement,
        vararg candidateKeys: String
    ): T {
        val target = when (element) {
            is JsonObject -> {
                val keys = candidateKeys.toList() + listOf("data", "item", "result")
                keys.firstNotNullOfOrNull { key -> element[key] as? JsonObject } ?: element
            }
            else -> element
        }
        return json.decodeFromJsonElement<T>(target)
    }

    fun parseLocalDate(raw: String?, fallback: LocalDate = LocalDate.now()): LocalDate {
        if (raw.isNullOrBlank()) return fallback
        val trimmed = raw.trim()
        return runCatching {
            if (trimmed.length >= 10) {
                LocalDate.parse(trimmed.substring(0, 10))
            } else {
                LocalDate.parse(trimmed)
            }
        }.getOrElse { fallback }
    }

    fun parseOptionalLocalDate(raw: String?): LocalDate? {
        if (raw.isNullOrBlank()) return null
        val trimmed = raw.trim()
        return runCatching {
            if (trimmed.length >= 10) {
                LocalDate.parse(trimmed.substring(0, 10))
            } else {
                LocalDate.parse(trimmed)
            }
        }.getOrNull()
    }

    fun parseTimestampMillis(raw: String?, numericFallback: Long? = null): Long {
        if (numericFallback != null && numericFallback > 0L) return numericFallback
        if (raw.isNullOrBlank()) return System.currentTimeMillis()
        val trimmed = raw.trim()
        trimmed.toLongOrNull()?.let { return it }
        return runCatching { Instant.parse(trimmed).toEpochMilli() }
            .recoverCatching { OffsetDateTime.parse(trimmed).toInstant().toEpochMilli() }
            .recoverCatching {
                LocalDate.parse(trimmed.substring(0, 10))
                    .atStartOfDay(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()
            }
            .getOrElse { System.currentTimeMillis() }
    }

    fun resolveMediaUrl(raw: String?): String? {
        val trimmed = raw?.trim()?.takeIf { it.isNotBlank() } ?: return null
        if (!trimmed.startsWith("/")) return trimmed
        return runCatching {
            val base = URI(BuildConfig.API_BASE_URL)
            val portPart = if (base.port != -1) ":${base.port}" else ""
            "${base.scheme}://${base.host}$portPart$trimmed"
        }.getOrElse { trimmed }
    }
}
