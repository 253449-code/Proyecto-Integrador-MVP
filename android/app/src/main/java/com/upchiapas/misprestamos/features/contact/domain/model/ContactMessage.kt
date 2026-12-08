package com.upchiapas.misprestamos.features.contact.domain.model

data class ContactMessage(
    val subject: String,
    val message: String
)

data class ContactSendResult(
    val message: String,
    val emailSent: Boolean,
    val emailRecipient: String? = null,
    val emailReason: String? = null
)
