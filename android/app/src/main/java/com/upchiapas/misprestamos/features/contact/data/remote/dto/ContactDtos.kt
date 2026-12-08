@file:OptIn(ExperimentalSerializationApi::class)

package com.upchiapas.misprestamos.features.contact.data.remote.dto

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

@Serializable
data class ContactMessageDto(
    val subject: String,
    val message: String
)

@Serializable
data class ContactEmailCopyDto(
    val sent: Boolean = false,
    val recipient: String? = null,
    val reason: String? = null,
    val missingVars: List<String> = emptyList()
)

@Serializable
data class SendContactResponseDto(
    val message: String = "",
    val emailCopy: ContactEmailCopyDto? = null
)

@Serializable
data class ContactTicketDto(
    @JsonNames("_id", "messageId", "contact_id")
    val id: String = "",
    @JsonNames("asunto")
    val subject: String = "",
    @JsonNames("mensaje")
    val message: String = "",
    @JsonNames("estado")
    val status: String = "ENVIADO",
    @JsonNames("respuesta", "adminResponse", "response_note")
    val response: String? = null,
    @JsonNames("created_at", "createdAt")
    val createdAt: String? = null,
    @JsonNames("created_at_millis")
    val createdAtMillis: Long? = null
)
