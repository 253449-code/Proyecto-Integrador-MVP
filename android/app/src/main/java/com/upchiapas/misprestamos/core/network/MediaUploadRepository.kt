package com.upchiapas.misprestamos.core.network

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import javax.inject.Inject
import javax.inject.Singleton

interface MediaUploadRepository {
    suspend fun uploadPhotoIfLocal(photoUri: String?): String?
}

@Singleton
class MediaUploadRepositoryImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val uploadApi: UploadApi
) : MediaUploadRepository {

    override suspend fun uploadPhotoIfLocal(photoUri: String?): String? {
        val trimmed = photoUri?.trim()?.takeIf { it.isNotBlank() } ?: return null
        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return trimmed
        }

        return runCatching {
            val uri = Uri.parse(trimmed)
            val mimeType = context.contentResolver.getType(uri) ?: "image/jpeg"
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return trimmed
            if (bytes.isEmpty()) return trimmed

            val ext = when {
                mimeType.contains("png", ignoreCase = true) -> "png"
                mimeType.contains("webp", ignoreCase = true) -> "webp"
                else -> "jpg"
            }
            val requestBody = bytes.toRequestBody(mimeType.toMediaTypeOrNull())
            val part = MultipartBody.Part.createFormData("file", "photo.$ext", requestBody)
            val response = uploadApi.uploadPhoto(part)
            response.url.takeIf { it.isNotBlank() } ?: trimmed
        }.getOrElse {
            // Respaldo graceful si se captura offline o falla temporalmente la subida
            trimmed
        }
    }
}
