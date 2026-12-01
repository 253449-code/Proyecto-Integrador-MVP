package com.upchiapas.misprestamos.features.extensions.data.remote.mapper

import com.upchiapas.misprestamos.core.network.JsonParsers
import com.upchiapas.misprestamos.features.extensions.data.remote.dto.LoanExtensionDto
import com.upchiapas.misprestamos.features.extensions.domain.model.ExtensionStatus
import com.upchiapas.misprestamos.features.extensions.domain.model.LoanExtension

fun LoanExtensionDto.toDomain(): LoanExtension {
    val parsedStatus = when (status.uppercase()) {
        "APROBADA", "APPROVED" -> ExtensionStatus.APROBADA
        "RECHAZADA", "REJECTED" -> ExtensionStatus.RECHAZADA
        else -> ExtensionStatus.PENDIENTE
    }
    return LoanExtension(
        id = id,
        loanId = loanId,
        itemName = itemName.ifBlank { "Prestamo #$loanId" },
        requesterName = requesterName,
        requestedDate = JsonParsers.parseLocalDate(requestedDate),
        reason = reason,
        status = parsedStatus,
        responseNote = responseNote,
        createdAtMillis = JsonParsers.parseTimestampMillis(createdAt, createdAtMillis)
    )
}
