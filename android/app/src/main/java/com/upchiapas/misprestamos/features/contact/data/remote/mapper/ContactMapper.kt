package com.upchiapas.misprestamos.features.contact.data.remote.mapper

import com.upchiapas.misprestamos.features.contact.data.remote.dto.ContactMessageDto
import com.upchiapas.misprestamos.features.contact.domain.model.ContactMessage

fun ContactMessage.toDto(): ContactMessageDto {
    return ContactMessageDto(
        subject = subject.trim(),
        message = message.trim()
    )
}
