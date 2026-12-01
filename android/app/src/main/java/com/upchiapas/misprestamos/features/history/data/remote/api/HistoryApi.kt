package com.upchiapas.misprestamos.features.history.data.remote.api

import kotlinx.serialization.json.JsonElement
import retrofit2.http.GET

interface HistoryApi {

    @GET("loans/history")
    suspend fun getHistory(): JsonElement

    @GET("loans/stats")
    suspend fun getStatistics(): JsonElement
}
