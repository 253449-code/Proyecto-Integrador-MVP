package com.upchiapas.misprestamos.features.contact.data.remote.api

import com.upchiapas.misprestamos.features.contact.data.remote.dto.ContactMessageDto
import kotlinx.serialization.json.JsonElement
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

interface ContactApi {

    @POST("contact")
    suspend fun sendContactMessage(@Body request: ContactMessageDto): Response<ResponseBody>

    @GET("contact")
    suspend fun getContactMessages(): JsonElement
}
