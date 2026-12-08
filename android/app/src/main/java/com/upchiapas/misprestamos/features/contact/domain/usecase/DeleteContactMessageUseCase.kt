package com.upchiapas.misprestamos.features.contact.domain.usecase

import com.upchiapas.misprestamos.core.network.NetworkResult
import com.upchiapas.misprestamos.features.contact.domain.repository.ContactRepository
import javax.inject.Inject

class DeleteContactMessageUseCase @Inject constructor(
    private val contactRepository: ContactRepository
) {
    suspend operator fun invoke(id: String): NetworkResult<Unit> {
        return contactRepository.deleteContactMessage(id)
    }
}
