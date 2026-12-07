package com.upchiapas.misprestamos.features.catalog.data.remote.api

import com.upchiapas.misprestamos.features.catalog.data.remote.dto.ApproveCatalogRequestDto
import com.upchiapas.misprestamos.features.catalog.data.remote.dto.CreateCatalogItemRequestDto
import kotlinx.serialization.json.JsonElement
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface CatalogApi {

    @GET("catalog")
    suspend fun getCatalogItems(
        @Query("onlyAvailable") onlyAvailable: Boolean = false
    ): JsonElement

    @POST("catalog")
    suspend fun createCatalogItem(@Body request: CreateCatalogItemRequestDto): JsonElement

    @POST("catalog/{id}/request")
    suspend fun requestCatalogItem(@Path("id") id: String): JsonElement

    @PATCH("catalog/{id}/approve")
    suspend fun approveCatalogItem(
        @Path("id") id: String,
        @Body request: ApproveCatalogRequestDto = ApproveCatalogRequestDto()
    ): JsonElement

    @PATCH("catalog/{id}/reject")
    suspend fun rejectCatalogItem(@Path("id") id: String): JsonElement

    @PATCH("catalog/{id}/confirm-reception")
    suspend fun confirmReception(@Path("id") id: String): JsonElement

    @DELETE("catalog/{id}")
    suspend fun deleteCatalogItem(@Path("id") id: String): Response<ResponseBody>
}
