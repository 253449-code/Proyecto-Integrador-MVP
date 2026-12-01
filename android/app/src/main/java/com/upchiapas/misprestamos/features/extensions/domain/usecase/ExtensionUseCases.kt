package com.upchiapas.misprestamos.features.extensions.domain.usecase

import com.upchiapas.misprestamos.core.network.NetworkResult
import com.upchiapas.misprestamos.features.extensions.domain.model.LoanExtension
import com.upchiapas.misprestamos.features.extensions.domain.repository.ExtensionRepository
import java.time.LocalDate
import javax.inject.Inject

class GetExtensionsUseCase @Inject constructor(
    private val extensionRepository: ExtensionRepository
) {
    suspend operator fun invoke(): NetworkResult<List<LoanExtension>> {
        return extensionRepository.getExtensions()
    }
}

class RequestExtensionUseCase @Inject constructor(
    private val extensionRepository: ExtensionRepository
) {
    suspend operator fun invoke(
        loanId: String,
        requestedDate: LocalDate,
        reason: String
    ): NetworkResult<LoanExtension> {
        return extensionRepository.requestExtension(
            loanId = loanId,
            requestedDate = requestedDate,
            reason = reason
        )
    }
}

class RespondExtensionUseCase @Inject constructor(
    private val extensionRepository: ExtensionRepository
) {
    suspend operator fun invoke(
        extensionId: String,
        approve: Boolean,
        responseNote: String? = null
    ): NetworkResult<LoanExtension> {
        return extensionRepository.respondExtension(
            extensionId = extensionId,
            approve = approve,
            responseNote = responseNote
        )
    }
}
