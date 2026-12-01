package com.upchiapas.misprestamos.features.extensions.data.repository

import com.upchiapas.misprestamos.core.network.ApiErrorMapper
import com.upchiapas.misprestamos.core.network.JsonParsers
import com.upchiapas.misprestamos.core.network.NetworkResult
import com.upchiapas.misprestamos.features.extensions.data.remote.api.ExtensionApi
import com.upchiapas.misprestamos.features.extensions.data.remote.dto.LoanExtensionDto
import com.upchiapas.misprestamos.features.extensions.data.remote.dto.RequestExtensionDto
import com.upchiapas.misprestamos.features.extensions.data.remote.dto.RespondExtensionDto
import com.upchiapas.misprestamos.features.extensions.data.remote.mapper.toDomain
import com.upchiapas.misprestamos.features.extensions.domain.model.ExtensionStatus
import com.upchiapas.misprestamos.features.extensions.domain.model.LoanExtension
import com.upchiapas.misprestamos.features.extensions.domain.repository.ExtensionRepository
import kotlinx.serialization.json.Json
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ExtensionRepositoryImpl @Inject constructor(
    private val extensionApi: ExtensionApi,
    private val apiErrorMapper: ApiErrorMapper,
    private val json: Json
) : ExtensionRepository {

    override suspend fun getExtensions(): NetworkResult<List<LoanExtension>> {
        return try {
            val raw = extensionApi.getExtensions()
            val dtos = JsonParsers.decodeList<LoanExtensionDto>(json, raw, "extensions", "data")
            NetworkResult.Success(dtos.map { it.toDomain() })
        } catch (t: Throwable) {
            apiErrorMapper.map(t)
        }
    }

    override suspend fun requestExtension(
        loanId: String,
        requestedDate: LocalDate,
        reason: String
    ): NetworkResult<LoanExtension> {
        return try {
            val raw = extensionApi.requestExtension(
                RequestExtensionDto(
                    loanId = loanId,
                    requestedDate = requestedDate.toString(),
                    reason = reason.trim()
                )
            )
            val dto = JsonParsers.decodeObject<LoanExtensionDto>(json, raw, "extension", "data")
            NetworkResult.Success(dto.toDomain())
        } catch (t: Throwable) {
            apiErrorMapper.map(t)
        }
    }

    override suspend fun respondExtension(
        extensionId: String,
        approve: Boolean,
        responseNote: String?
    ): NetworkResult<LoanExtension> {
        return try {
            val status = if (approve) ExtensionStatus.APROBADA.name else ExtensionStatus.RECHAZADA.name
            val raw = extensionApi.respondExtension(
                id = extensionId,
                request = RespondExtensionDto(
                    approve = approve,
                    status = status,
                    responseNote = responseNote?.trim()?.takeIf { it.isNotBlank() }
                )
            )
            val dto = JsonParsers.decodeObject<LoanExtensionDto>(json, raw, "extension", "data")
            NetworkResult.Success(dto.toDomain())
        } catch (t: Throwable) {
            apiErrorMapper.map(t)
        }
    }
}
