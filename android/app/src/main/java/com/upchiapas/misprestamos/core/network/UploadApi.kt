package com.upchiapas.misprestamos.core.network

import kotlinx.serialization.Serializable
import okhttp3.MultipartBody
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part

@Serializable
data class UploadResponseDto(
    val url: String = "",
    val path: String = ""
)

interface UploadApi {
    @Multipart
    @POST("uploads")
    suspend fun uploadPhoto(@Part file: MultipartBody.Part): UploadResponseDto
}
