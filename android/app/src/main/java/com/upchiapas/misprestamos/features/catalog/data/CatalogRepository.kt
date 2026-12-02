package com.upchiapas.misprestamos.features.catalog.data

import com.upchiapas.misprestamos.core.hardware.actuator.domain.model.HapticPattern
import com.upchiapas.misprestamos.core.hardware.actuator.domain.repository.ActuatorRepository
import com.upchiapas.misprestamos.core.notifications.SyncEventBus
import com.upchiapas.misprestamos.core.notifications.SyncTopic
import com.upchiapas.misprestamos.features.catalog.domain.model.CatalogAvailability
import com.upchiapas.misprestamos.features.catalog.domain.model.CatalogItem
import com.upchiapas.misprestamos.features.catalog.domain.model.ReceptionStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.lang.reflect.Modifier
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CatalogRepository @Inject constructor(
    private val syncEventBus: SyncEventBus,
    private val actuatorRepository: ActuatorRepository
) {
    private val _items = MutableStateFlow<List<CatalogItem>>(emptyList())
    val items: StateFlow<List<CatalogItem>> = _items.asStateFlow()

    private fun resolveSuccessPattern(): HapticPattern? {
        val clazz = HapticPattern::class.java

        val enumConstants = clazz.enumConstants
        if (enumConstants != null && enumConstants.isNotEmpty()) {
            return enumConstants.firstOrNull { constant ->
                val name = (constant as? Enum<*>)?.name.orEmpty()
                name.contains("SUCCESS", ignoreCase = true) ||
                    name.contains("CONFIRM", ignoreCase = true) ||
                    name.contains("CLICK", ignoreCase = true) ||
                    name.contains("TICK", ignoreCase = true)
            } ?: enumConstants.first()
        }

        val staticMatch = clazz.declaredFields
            .asSequence()
            .filter { Modifier.isStatic(it.modifiers) && clazz.isAssignableFrom(it.type) }
            .mapNotNull { field ->
                runCatching {
                    field.isAccessible = true
                    field.name to (field.get(null) as? HapticPattern)
                }.getOrNull()
            }
            .toList()
        staticMatch.firstOrNull { (name, value) ->
            value != null && (
                name.contains("SUCCESS", ignoreCase = true) ||
                    name.contains("CONFIRM", ignoreCase = true) ||
                    name.contains("CLICK", ignoreCase = true)
                )
        }?.second?.let { return it }
        staticMatch.firstOrNull { it.second != null }?.second?.let { return it }

        val nestedInstances = clazz.declaredClasses
            .asSequence()
            .filter { clazz.isAssignableFrom(it) }
            .mapNotNull { subClass ->
                val instance = runCatching {
                    val field = subClass.getDeclaredField("INSTANCE")
                    field.isAccessible = true
                    field.get(null) as? HapticPattern
                }.getOrNull() ?: runCatching {
                    val ctor = subClass.getDeclaredConstructor()
                    ctor.isAccessible = true
                    ctor.newInstance() as? HapticPattern
                }.getOrNull()
                instance?.let { subClass.simpleName to it }
            }
            .toList()
        nestedInstances.firstOrNull { (name, _) ->
            name.contains("SUCCESS", ignoreCase = true) ||
                name.contains("CONFIRM", ignoreCase = true) ||
                name.contains("CLICK", ignoreCase = true) ||
                name.contains("LIGHT", ignoreCase = true)
        }?.second?.let { return it }
        nestedInstances.firstOrNull()?.second?.let { return it }

        val companionInstance = runCatching {
            val companionField = clazz.getDeclaredField("Companion")
            companionField.isAccessible = true
            companionField.get(null)
        }.getOrNull()
        if (companionInstance != null) {
            val companionMethods = companionInstance.javaClass.declaredMethods
                .asSequence()
                .filter { it.parameterTypes.isEmpty() && clazz.isAssignableFrom(it.returnType) }
                .mapNotNull { method ->
                    runCatching {
                        method.isAccessible = true
                        method.name to (method.invoke(companionInstance) as? HapticPattern)
                    }.getOrNull()
                }
                .toList()
            companionMethods.firstOrNull { (name, value) ->
                value != null && (
                    name.contains("SUCCESS", ignoreCase = true) ||
                        name.contains("CONFIRM", ignoreCase = true) ||
                        name.contains("CLICK", ignoreCase = true)
                    )
            }?.second?.let { return it }
            companionMethods.firstOrNull { it.second != null }?.second?.let { return it }
        }

        return runCatching {
            val ctor = clazz.getDeclaredConstructor()
            ctor.isAccessible = true
            ctor.newInstance()
        }.getOrNull()
    }

    private fun triggerSuccessFeedback() {
        runCatching {
            val repoClass = actuatorRepository.javaClass
            val methods = repoClass.methods

            val availabilityMethod = methods.firstOrNull {
                it.parameterTypes.isEmpty() &&
                    (it.returnType == Boolean::class.javaPrimitiveType || it.returnType == Boolean::class.java) &&
                    it.name.contains("Available", ignoreCase = true)
            }
            if (availabilityMethod != null) {
                val available = availabilityMethod.invoke(actuatorRepository) as? Boolean ?: true
                if (!available) return
            }

            val pattern = resolveSuccessPattern()
            if (pattern != null) {
                val patternMethod = methods.firstOrNull { method ->
                    method.parameterTypes.size == 1 &&
                        method.parameterTypes[0].isAssignableFrom(HapticPattern::class.java)
                }
                if (patternMethod != null) {
                    patternMethod.invoke(actuatorRepository, pattern)
                    return
                }
            }

            val noArgFeedbackMethod = methods.firstOrNull { method ->
                method.parameterTypes.isEmpty() && (
                    method.name.contains("Success", ignoreCase = true) ||
                        method.name.contains("Vibrate", ignoreCase = true) ||
                        method.name.contains("Trigger", ignoreCase = true)
                    )
            }
            noArgFeedbackMethod?.invoke(actuatorRepository)
        }
    }

    suspend fun publishItem(
        title: String,
        category: String,
        condition: String,
        specifications: String,
        ownerName: String,
        ownerEmail: String,
        photoUri: String?,
        locationLabel: String?,
        latitude: Double?,
        longitude: Double?
    ): CatalogItem {
        val newItem = CatalogItem(
            id = UUID.randomUUID().toString(),
            title = title.trim(),
            category = category.trim().ifBlank { "General" },
            condition = condition.trim().ifBlank { "Buen estado" },
            specifications = specifications.trim(),
            ownerName = ownerName.trim().ifBlank { "Prestamista" },
            ownerEmail = ownerEmail.trim().lowercase(),
            photoUri = photoUri,
            locationLabel = locationLabel?.trim()?.takeIf { it.isNotBlank() },
            latitude = latitude,
            longitude = longitude,
            availability = CatalogAvailability.AVAILABLE,
            requestedByEmail = null,
            receptionStatus = ReceptionStatus.PENDING
        )
        _items.update { current -> listOf(newItem) + current }
        triggerSuccessFeedback()
        syncEventBus.emit(SyncTopic.LOANS)
        return newItem
    }

    suspend fun requestItem(itemId: String, requesterEmail: String): Result<CatalogItem> {
        val normalizedEmail = requesterEmail.trim().lowercase()
        var updatedItem: CatalogItem? = null
        _items.update { current ->
            current.map { item ->
                if (item.id == itemId && item.canBeRequestedBy(normalizedEmail)) {
                    item.copy(
                        availability = CatalogAvailability.REQUESTED,
                        requestedByEmail = normalizedEmail,
                        receptionStatus = ReceptionStatus.PENDING
                    ).also { updatedItem = it }
                } else {
                    item
                }
            }
        }
        val result = updatedItem
        return if (result != null) {
            triggerSuccessFeedback()
            syncEventBus.emit(SyncTopic.LOANS)
            Result.success(result)
        } else {
            Result.failure(IllegalStateException("El articulo no esta disponible para solicitar"))
        }
    }

    suspend fun approveRequest(itemId: String, ownerEmail: String): Result<CatalogItem> {
        val normalizedOwner = ownerEmail.trim().lowercase()
        var updatedItem: CatalogItem? = null
        _items.update { current ->
            current.map { item ->
                if (
                    item.id == itemId &&
                    item.ownerEmail.equals(normalizedOwner, ignoreCase = true) &&
                    item.availability == CatalogAvailability.REQUESTED
                ) {
                    item.copy(
                        availability = CatalogAvailability.ON_LOAN,
                        receptionStatus = ReceptionStatus.PENDING
                    ).also { updatedItem = it }
                } else {
                    item
                }
            }
        }
        val result = updatedItem
        return if (result != null) {
            triggerSuccessFeedback()
            syncEventBus.emit(SyncTopic.LOANS)
            Result.success(result)
        } else {
            Result.failure(IllegalStateException("No se pudo aprobar la solicitud"))
        }
    }

    suspend fun confirmReception(itemId: String, borrowerEmail: String): Result<CatalogItem> {
        val normalizedBorrower = borrowerEmail.trim().lowercase()
        var updatedItem: CatalogItem? = null
        _items.update { current ->
            current.map { item ->
                if (item.id == itemId && item.canConfirmReceptionBy(normalizedBorrower)) {
                    item.copy(
                        receptionStatus = ReceptionStatus.CONFIRMED
                    ).also { updatedItem = it }
                } else {
                    item
                }
            }
        }
        val result = updatedItem
        return if (result != null) {
            triggerSuccessFeedback()
            syncEventBus.emit(SyncTopic.LOANS)
            Result.success(result)
        } else {
            Result.failure(IllegalStateException("No se puede confirmar la recepcion en este estado"))
        }
    }
}
