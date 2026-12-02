package com.upchiapas.misprestamos.features.contact.domain.repository

import com.upchiapas.misprestamos.core.network.NetworkResult
import com.upchiapas.misprestamos.features.contact.domain.model.ContactMessage
import com.upchiapas.misprestamos.features.contact.domain.model.ContactTicket

interface ContactRepository {
    suspend fun sendContactMessage(contactMessage: ContactMessage): NetworkResult<Unit>
    suspend fun getContactMessages(): NetworkResult<List<ContactTicket>>
}
