package com.upchiapas.misprestamos.features.extensions.domain.model

import java.time.LocalDate

data class LoanExtension(
    val id: String,
    val loanId: String,
    val itemName: String,
    val requesterName: String,
    val requestedDate: LocalDate,
    val reason: String,
    val status: ExtensionStatus,
    val responseNote: String?,
    val createdAtMillis: Long
)
