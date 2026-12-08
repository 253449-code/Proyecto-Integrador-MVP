package com.upchiapas.misprestamos.features.contact.data.remote.api

import com.upchiapas.misprestamos.features.contact.data.remote.dto.ContactMessageDto
import kotlinx.serialization.json.JsonElement
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

interface ContactApi {

    @POST("contact")
    suspend fun sendContactMessage(@Body request: ContactMessageDto): JsonElement

    @GET("contact")
    suspend fun getContactMessages(): JsonElement

    @DELETE("contact/{id}")
    suspend fun deleteContactMessage(@Path("id") id: String): Response<ResponseBody>
}
