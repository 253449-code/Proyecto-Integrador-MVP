package com.upchiapas.misprestamos.features.extensions.data.remote.api

import com.upchiapas.misprestamos.features.extensions.data.remote.dto.RequestExtensionDto
import com.upchiapas.misprestamos.features.extensions.data.remote.dto.RespondExtensionDto
import kotlinx.serialization.json.JsonElement
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path

interface ExtensionApi {

    @GET("extensions")
    suspend fun getExtensions(): JsonElement

    @POST("extensions")
    suspend fun requestExtension(@Body request: RequestExtensionDto): JsonElement

    @PATCH("extensions/{id}")
    suspend fun respondExtension(
        @Path("id") id: String,
        @Body request: RespondExtensionDto
    ): JsonElement
}
