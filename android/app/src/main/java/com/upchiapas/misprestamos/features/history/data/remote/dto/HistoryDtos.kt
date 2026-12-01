@file:OptIn(ExperimentalSerializationApi::class)

package com.upchiapas.misprestamos.features.history.data.remote.dto

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

@Serializable
data class LoanStatisticsDto(
    @JsonNames("active_count", "active", "activos")
    val activeCount: Int = 0,
    @JsonNames("overdue_count", "overdue", "vencidos")
    val overdueCount: Int = 0,
    @JsonNames("returned_count", "returned", "devueltos")
    val returnedCount: Int = 0
)
