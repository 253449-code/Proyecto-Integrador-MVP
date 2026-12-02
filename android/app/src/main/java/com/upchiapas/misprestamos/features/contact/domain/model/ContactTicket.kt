package com.upchiapas.misprestamos.features.contact.domain.model

data class ContactTicket(
    val id: String,
    val subject: String,
    val message: String,
    val status: String,
    val response: String?,
    val createdAtMillis: Long
)
