package com.upchiapas.misprestamos.features.contact.data.remote.mapper

import com.upchiapas.misprestamos.core.network.JsonParsers
import com.upchiapas.misprestamos.features.contact.data.remote.dto.ContactMessageDto
import com.upchiapas.misprestamos.features.contact.data.remote.dto.ContactTicketDto
import com.upchiapas.misprestamos.features.contact.domain.model.ContactMessage
import com.upchiapas.misprestamos.features.contact.domain.model.ContactTicket

fun ContactMessage.toDto(): ContactMessageDto {
    return ContactMessageDto(
        subject = subject.trim(),
        message = message.trim()
    )
}

fun ContactTicketDto.toDomain(): ContactTicket {
    val millis = JsonParsers.parseTimestampMillis(createdAt, createdAtMillis)
    return ContactTicket(
        id = id.ifBlank { "${subject.hashCode()}_$millis" },
        subject = subject,
        message = message,
        status = status.ifBlank { "ENVIADO" },
        response = response?.takeIf { it.isNotBlank() },
        createdAtMillis = millis
    )
}
