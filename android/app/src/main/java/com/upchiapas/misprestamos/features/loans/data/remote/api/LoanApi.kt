package com.upchiapas.misprestamos.features.loans.data.remote.api

import com.upchiapas.misprestamos.features.loans.data.remote.dto.CreateLoanRequestDto
import com.upchiapas.misprestamos.features.loans.data.remote.dto.RateLoanRequestDto
import com.upchiapas.misprestamos.features.loans.data.remote.dto.ReturnLoanRequestDto
import com.upchiapas.misprestamos.features.loans.data.remote.dto.UpdateLoanRequestDto
import kotlinx.serialization.json.JsonElement
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface LoanApi {

    @GET("loans")
    suspend fun getLoans(
        @Query("includeReturned") includeReturned: Boolean = true
    ): JsonElement

    @GET("loans/{id}")
    suspend fun getLoanById(@Path("id") id: String): JsonElement

    @POST("loans")
    suspend fun createLoan(@Body request: CreateLoanRequestDto): JsonElement

    @PUT("loans/{id}")
    suspend fun updateLoan(
        @Path("id") id: String,
        @Body request: UpdateLoanRequestDto
    ): JsonElement

    @PATCH("loans/{id}/return")
    suspend fun markAsReturned(
        @Path("id") id: String,
        @Body request: ReturnLoanRequestDto
    ): JsonElement

    @PATCH("loans/{id}/rate")
    suspend fun rateLoan(
        @Path("id") id: String,
        @Body request: RateLoanRequestDto
    ): JsonElement

    @DELETE("loans/{id}")
    suspend fun deleteLoan(@Path("id") id: String): Response<ResponseBody>
}
