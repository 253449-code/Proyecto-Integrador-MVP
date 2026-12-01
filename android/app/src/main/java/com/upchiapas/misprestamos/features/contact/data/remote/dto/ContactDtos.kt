package com.upchiapas.misprestamos.features.contact.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class ContactMessageDto(
    val subject: String,
    val message: String
)
