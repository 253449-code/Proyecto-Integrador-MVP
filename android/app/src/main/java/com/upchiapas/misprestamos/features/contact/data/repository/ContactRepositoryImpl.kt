package com.upchiapas.misprestamos.features.contact.data.repository

import com.upchiapas.misprestamos.core.network.ApiErrorMapper
import com.upchiapas.misprestamos.core.network.JsonParsers
import com.upchiapas.misprestamos.core.network.NetworkResult
import com.upchiapas.misprestamos.features.contact.data.remote.api.ContactApi
import com.upchiapas.misprestamos.features.contact.data.remote.dto.ContactTicketDto
import com.upchiapas.misprestamos.features.contact.data.remote.mapper.toDomain
import com.upchiapas.misprestamos.features.contact.data.remote.mapper.toDto
import com.upchiapas.misprestamos.features.contact.domain.model.ContactMessage
import com.upchiapas.misprestamos.features.contact.domain.model.ContactTicket
import com.upchiapas.misprestamos.features.contact.domain.repository.ContactRepository
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ContactRepositoryImpl @Inject constructor(
    private val contactApi: ContactApi,
    private val apiErrorMapper: ApiErrorMapper,
    private val json: Json
) : ContactRepository {

    override suspend fun sendContactMessage(contactMessage: ContactMessage): NetworkResult<Unit> {
        return try {
            val response = contactApi.sendContactMessage(contactMessage.toDto())
            if (!response.isSuccessful) {
                throw HttpException(response)
            }
            NetworkResult.Success(Unit)
        } catch (t: Throwable) {
            apiErrorMapper.map(t)
        }
    }

    override suspend fun getContactMessages(): NetworkResult<List<ContactTicket>> {
        return try {
            val raw = contactApi.getContactMessages()
            val dtos = JsonParsers.decodeList<ContactTicketDto>(
                json = json,
                element = raw,
                "messages",
                "contacts",
                "tickets",
                "data"
            )
            NetworkResult.Success(dtos.map { it.toDomain() })
        } catch (t: Throwable) {
            apiErrorMapper.map(t)
        }
    }
}
