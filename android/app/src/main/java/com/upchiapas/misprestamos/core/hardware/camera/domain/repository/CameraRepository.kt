package com.upchiapas.misprestamos.core.hardware.camera.domain.repository

import com.upchiapas.misprestamos.core.hardware.camera.domain.model.CapturedPhoto

interface CameraRepository {
    fun isCameraAvailable(): Boolean
    fun createTempPhotoUri(): Result<CapturedPhoto>
    fun releaseResources()
}
