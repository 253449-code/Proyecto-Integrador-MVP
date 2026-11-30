package com.upchiapas.misprestamos.core.hardware.actuator.domain.model

sealed interface HapticPattern {
    data class SinglePulse(val durationMillis: Long) : HapticPattern
    data class Waveform(val timings: LongArray, val repeatIndex: Int = -1) : HapticPattern
}
