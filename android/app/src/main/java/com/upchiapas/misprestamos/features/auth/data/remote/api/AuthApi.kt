package com.upchiapas.misprestamos.features.auth.data.remote.api

import com.upchiapas.misprestamos.features.auth.data.remote.dto.LoginRequestDto
import com.upchiapas.misprestamos.features.auth.data.remote.dto.RegisterRequestDto
import kotlinx.serialization.json.JsonElement
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

interface AuthApi {

    @POST("auth/login")
    suspend fun login(@Body request: LoginRequestDto): JsonElement

    @POST("auth/register")
    suspend fun register(@Body request: RegisterRequestDto): JsonElement

    @GET("users/me")
    suspend fun getCurrentUser(): JsonElement

    @POST("auth/logout")
    suspend fun logout(): Response<ResponseBody>
}
