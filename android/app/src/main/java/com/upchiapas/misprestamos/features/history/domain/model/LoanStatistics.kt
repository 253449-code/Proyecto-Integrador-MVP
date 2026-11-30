package com.upchiapas.misprestamos.features.history.domain.model

data class LoanStatistics(
    val activeCount: Int,
    val overdueCount: Int,
    val returnedCount: Int
)
