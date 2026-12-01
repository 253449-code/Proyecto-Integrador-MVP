package com.upchiapas.misprestamos.core.hardware.actuator.data

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.upchiapas.misprestamos.core.hardware.actuator.domain.model.HapticPattern
import com.upchiapas.misprestamos.core.hardware.actuator.domain.repository.ActuatorRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidActuatorRepository @Inject constructor(
    @param:ApplicationContext private val context: Context
) : ActuatorRepository {

    private val vibrator: Vibrator? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    override fun isActuatorAvailable(): Boolean {
        return vibrator?.hasVibrator() == true
    }

    override fun trigger(pattern: HapticPattern): Result<Unit> = runCatching {
        val deviceVibrator = vibrator ?: return@runCatching
        if (!deviceVibrator.hasVibrator()) return@runCatching
        val effect = when (pattern) {
            is HapticPattern.SinglePulse -> VibrationEffect.createOneShot(
                pattern.durationMillis.coerceAtLeast(10L),
                VibrationEffect.DEFAULT_AMPLITUDE
            )
            is HapticPattern.Waveform -> VibrationEffect.createWaveform(
                pattern.timings,
                pattern.repeatIndex
            )
        }
        deviceVibrator.vibrate(effect)
    }

    override fun cancel() {
        runCatching { vibrator?.cancel() }
    }
}
