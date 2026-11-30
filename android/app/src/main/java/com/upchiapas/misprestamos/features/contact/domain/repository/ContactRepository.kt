package com.upchiapas.misprestamos.features.contact.domain.repository

import com.upchiapas.misprestamos.core.network.NetworkResult
import com.upchiapas.misprestamos.features.contact.domain.model.ContactMessage

interface ContactRepository {
    suspend fun sendContactMessage(contactMessage: ContactMessage): NetworkResult<Unit>
}
