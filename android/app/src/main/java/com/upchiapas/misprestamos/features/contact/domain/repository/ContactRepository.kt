package com.upchiapas.misprestamos.features.contact.domain.repository

import com.upchiapas.misprestamos.core.network.NetworkResult
import com.upchiapas.misprestamos.features.contact.domain.model.ContactMessage
import com.upchiapas.misprestamos.features.contact.domain.model.ContactSendResult
import com.upchiapas.misprestamos.features.contact.domain.model.ContactTicket

interface ContactRepository {
    suspend fun sendContactMessage(contactMessage: ContactMessage): NetworkResult<ContactSendResult>
    suspend fun getContactMessages(): NetworkResult<List<ContactTicket>>
    suspend fun deleteContactMessage(id: String): NetworkResult<Unit>
}
