package com.upchiapas.misprestamos.features.catalog.data

import com.upchiapas.misprestamos.core.database.dao.CatalogDao
import com.upchiapas.misprestamos.core.hardware.actuator.domain.model.HapticPattern
import com.upchiapas.misprestamos.core.hardware.actuator.domain.repository.ActuatorRepository
import com.upchiapas.misprestamos.core.network.ApiErrorMapper
import com.upchiapas.misprestamos.core.network.JsonParsers
import com.upchiapas.misprestamos.core.network.MediaUploadRepository
import com.upchiapas.misprestamos.core.network.NetworkResult
import com.upchiapas.misprestamos.core.notifications.SyncEventBus
import com.upchiapas.misprestamos.core.notifications.SyncTopic
import com.upchiapas.misprestamos.features.catalog.data.remote.api.CatalogApi
import com.upchiapas.misprestamos.features.catalog.data.remote.dto.ApproveCatalogRequestDto
import com.upchiapas.misprestamos.features.catalog.data.remote.dto.CatalogItemDto
import com.upchiapas.misprestamos.features.catalog.data.remote.dto.CreateCatalogItemRequestDto
import com.upchiapas.misprestamos.features.catalog.data.remote.mapper.toDomain
import com.upchiapas.misprestamos.features.catalog.data.remote.mapper.toEntity
import com.upchiapas.misprestamos.features.catalog.domain.model.CatalogItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import javax.inject.Inject
import javax.inject.Singleton

interface CatalogRepository {
    val items: Flow<List<CatalogItem>>

    suspend fun syncCatalog(): NetworkResult<List<CatalogItem>>

    suspend fun publishItem(
        title: String,
        category: String,
        condition: String,
        specifications: String,
        photoUri: String?,
        locationLabel: String?,
        latitude: Double?,
        longitude: Double?
    ): NetworkResult<CatalogItem>

    suspend fun requestItem(itemId: String): NetworkResult<CatalogItem>

    suspend fun approveRequest(
        itemId: String,
        promisedReturnDate: String? = null
    ): NetworkResult<CatalogItem>

    suspend fun rejectRequest(itemId: String): NetworkResult<CatalogItem>

    suspend fun confirmReception(itemId: String): NetworkResult<CatalogItem>

    suspend fun deleteItem(itemId: String): NetworkResult<Unit>
}

@Singleton
class CatalogRepositoryImpl @Inject constructor(
    private val catalogApi: CatalogApi,
    private val catalogDao: CatalogDao,
    private val mediaUploadRepository: MediaUploadRepository,
    private val syncEventBus: SyncEventBus,
    private val actuatorRepository: ActuatorRepository,
    private val apiErrorMapper: ApiErrorMapper,
    private val json: Json
) : CatalogRepository {

    override val items: Flow<List<CatalogItem>> = catalogDao.observeAll().map { entities ->
        entities.map { it.toDomain() }
    }

    override suspend fun syncCatalog(): NetworkResult<List<CatalogItem>> {
        return try {
            val raw = catalogApi.getCatalogItems(onlyAvailable = false)
            val dtos = JsonParsers.decodeList<CatalogItemDto>(json, raw, "items", "data")
            val mapped = dtos.map { it.toDomain() }
            catalogDao.replaceAll(mapped.map { it.toEntity() })
            NetworkResult.Success(mapped)
        } catch (t: Throwable) {
            apiErrorMapper.map(t)
        }
    }

    override suspend fun publishItem(
        title: String,
        category: String,
        condition: String,
        specifications: String,
        photoUri: String?,
        locationLabel: String?,
        latitude: Double?,
        longitude: Double?
    ): NetworkResult<CatalogItem> {
        return try {
            val uploadedPhotoUrl = mediaUploadRepository.uploadPhotoIfLocal(photoUri)
            val raw = catalogApi.createCatalogItem(
                CreateCatalogItemRequestDto(
                    title = title.trim(),
                    category = category.trim().ifBlank { "General" },
                    condition = condition.trim().ifBlank { "Buen estado" },
                    specifications = specifications.trim(),
                    photoUri = uploadedPhotoUrl,
                    locationLabel = locationLabel?.trim()?.takeIf { it.isNotBlank() },
                    latitude = latitude,
                    longitude = longitude
                )
            )
            val dto = JsonParsers.decodeObject<CatalogItemDto>(json, raw, "item", "data")
            val item = dto.toDomain()
            catalogDao.upsert(item.toEntity())
            actuatorRepository.trigger(HapticPattern.SinglePulse(50L))
            syncEventBus.emit(SyncTopic.CATALOG)
            NetworkResult.Success(item)
        } catch (t: Throwable) {
            apiErrorMapper.map(t)
        }
    }

    override suspend fun requestItem(itemId: String): NetworkResult<CatalogItem> {
        return try {
            val raw = catalogApi.requestCatalogItem(itemId)
            val dto = JsonParsers.decodeObject<CatalogItemDto>(json, raw, "item", "data")
            val item = dto.toDomain()
            catalogDao.upsert(item.toEntity())
            actuatorRepository.trigger(HapticPattern.SinglePulse(50L))
            syncEventBus.emit(SyncTopic.CATALOG)
            NetworkResult.Success(item)
        } catch (t: Throwable) {
            apiErrorMapper.map(t)
        }
    }

    override suspend fun approveRequest(
        itemId: String,
        promisedReturnDate: String?
    ): NetworkResult<CatalogItem> {
        return try {
            val raw = catalogApi.approveCatalogItem(
                id = itemId,
                request = ApproveCatalogRequestDto(promisedReturnDate = promisedReturnDate)
            )
            val dto = JsonParsers.decodeObject<CatalogItemDto>(json, raw, "item", "data")
            val item = dto.toDomain()
            catalogDao.upsert(item.toEntity())
            actuatorRepository.trigger(HapticPattern.SinglePulse(50L))
            syncEventBus.emit(SyncTopic.CATALOG)
            syncEventBus.emit(SyncTopic.LOANS)
            NetworkResult.Success(item)
        } catch (t: Throwable) {
            apiErrorMapper.map(t)
        }
    }

    override suspend fun rejectRequest(itemId: String): NetworkResult<CatalogItem> {
        return try {
            val raw = catalogApi.rejectCatalogItem(itemId)
            val dto = JsonParsers.decodeObject<CatalogItemDto>(json, raw, "item", "data")
            val item = dto.toDomain()
            catalogDao.upsert(item.toEntity())
            actuatorRepository.trigger(HapticPattern.SinglePulse(50L))
            syncEventBus.emit(SyncTopic.CATALOG)
            NetworkResult.Success(item)
        } catch (t: Throwable) {
            apiErrorMapper.map(t)
        }
    }

    override suspend fun confirmReception(itemId: String): NetworkResult<CatalogItem> {
        return try {
            val raw = catalogApi.confirmReception(itemId)
            val dto = JsonParsers.decodeObject<CatalogItemDto>(json, raw, "item", "data")
            val item = dto.toDomain()
            catalogDao.upsert(item.toEntity())
            actuatorRepository.trigger(HapticPattern.SinglePulse(50L))
            syncEventBus.emit(SyncTopic.CATALOG)
            NetworkResult.Success(item)
        } catch (t: Throwable) {
            apiErrorMapper.map(t)
        }
    }

    override suspend fun deleteItem(itemId: String): NetworkResult<Unit> {
        return try {
            val response = catalogApi.deleteCatalogItem(itemId)
            if (!response.isSuccessful) {
                throw HttpException(response)
            }
            catalogDao.deleteById(itemId)
            syncEventBus.emit(SyncTopic.CATALOG)
            NetworkResult.Success(Unit)
        } catch (t: Throwable) {
            apiErrorMapper.map(t)
        }
    }
}
