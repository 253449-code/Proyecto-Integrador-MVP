package com.upchiapas.misprestamos.core.notifications

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.POST
import retrofit2.http.Path

interface DeviceApi {

    @POST("devices")
    suspend fun registerDevice(@Body request: RegisterDeviceRequestDto): Response<ResponseBody>

    @DELETE("devices/{token}")
    suspend fun unregisterDevice(@Path("token") token: String): Response<ResponseBody>
}
