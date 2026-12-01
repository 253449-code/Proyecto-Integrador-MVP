package com.upchiapas.misprestamos.features.history.data.remote.mapper

import com.upchiapas.misprestamos.features.history.data.remote.dto.LoanStatisticsDto
import com.upchiapas.misprestamos.features.history.domain.model.LoanStatistics

fun LoanStatisticsDto.toDomain(): LoanStatistics {
    return LoanStatistics(
        activeCount = activeCount,
        overdueCount = overdueCount,
        returnedCount = returnedCount
    )
}
