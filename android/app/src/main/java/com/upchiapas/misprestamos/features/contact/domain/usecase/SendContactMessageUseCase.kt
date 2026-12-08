package com.upchiapas.misprestamos.features.contact.domain.usecase

import com.upchiapas.misprestamos.core.network.NetworkResult
import com.upchiapas.misprestamos.features.contact.domain.model.ContactMessage
import com.upchiapas.misprestamos.features.contact.domain.model.ContactSendResult
import com.upchiapas.misprestamos.features.contact.domain.repository.ContactRepository
import javax.inject.Inject

class SendContactMessageUseCase @Inject constructor(
    private val contactRepository: ContactRepository
) {
    suspend operator fun invoke(subject: String, message: String): NetworkResult<ContactSendResult> {
        return contactRepository.sendContactMessage(
            ContactMessage(subject = subject, message = message)
        )
    }
}
