package com.upchiapas.misprestamos.features.contact.domain.usecase

import com.upchiapas.misprestamos.core.network.NetworkResult
import com.upchiapas.misprestamos.features.contact.domain.model.ContactTicket
import com.upchiapas.misprestamos.features.contact.domain.repository.ContactRepository
import javax.inject.Inject

class GetContactMessagesUseCase @Inject constructor(
    private val contactRepository: ContactRepository
) {
    suspend operator fun invoke(): NetworkResult<List<ContactTicket>> {
        return contactRepository.getContactMessages()
    }
}
