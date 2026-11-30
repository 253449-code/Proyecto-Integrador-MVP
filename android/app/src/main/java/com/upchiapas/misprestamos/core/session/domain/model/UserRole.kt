package com.upchiapas.misprestamos.core.session.domain.model

enum class UserRole {
    PRESTAMISTA,
    PRESTATARIO;

    companion object {
        fun fromRaw(value: String?): UserRole {
            return entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: PRESTATARIO
        }
    }
}
