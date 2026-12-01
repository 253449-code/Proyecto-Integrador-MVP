package com.upchiapas.misprestamos.core.hardware.camera.data

import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.FileProvider
import com.upchiapas.misprestamos.core.hardware.camera.domain.model.CapturedPhoto
import com.upchiapas.misprestamos.core.hardware.camera.domain.repository.CameraRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidCameraRepository @Inject constructor(
    @param:ApplicationContext private val context: Context
) : CameraRepository {

    override fun isCameraAvailable(): Boolean {
        return context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
    }

    override fun createTempPhotoUri(): Result<CapturedPhoto> = runCatching {
        val photosDir = File(context.cacheDir, "photos").apply {
            if (!exists()) mkdirs()
        }
        val timestamp = System.currentTimeMillis()
        val photoFile = File(photosDir, "loan_$timestamp.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            photoFile
        )
        CapturedPhoto(
            uri = uri.toString(),
            capturedAtMillis = timestamp
        )
    }

    override fun releaseResources() {
        // Sin recursos activos persistentes en cache
    }
}
