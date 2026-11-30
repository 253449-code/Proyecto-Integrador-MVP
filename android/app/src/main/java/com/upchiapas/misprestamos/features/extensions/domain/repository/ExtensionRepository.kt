package com.upchiapas.misprestamos.features.extensions.domain.repository

import com.upchiapas.misprestamos.core.network.NetworkResult
import com.upchiapas.misprestamos.features.extensions.domain.model.LoanExtension
import java.time.LocalDate

interface ExtensionRepository {
    suspend fun getExtensions(): NetworkResult<List<LoanExtension>>
    suspend fun requestExtension(
        loanId: String,
        requestedDate: LocalDate,
        reason: String
    ): NetworkResult<LoanExtension>
    suspend fun respondExtension(
        extensionId: String,
        approve: Boolean,
        responseNote: String?
    ): NetworkResult<LoanExtension>
}
