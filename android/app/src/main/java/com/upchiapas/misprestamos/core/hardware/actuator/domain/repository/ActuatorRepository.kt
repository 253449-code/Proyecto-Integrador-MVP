package com.upchiapas.misprestamos.core.hardware.actuator.domain.repository

import com.upchiapas.misprestamos.core.hardware.actuator.domain.model.HapticPattern

interface ActuatorRepository {
    fun isActuatorAvailable(): Boolean
    fun trigger(pattern: HapticPattern): Result<Unit>
    fun cancel()
}
