package com.upchiapas.misprestamos.core.session.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.upchiapas.misprestamos.core.session.domain.model.UserRole
import com.upchiapas.misprestamos.core.session.domain.model.UserSession
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.sessionDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "mis_prestamos_session"
)

@Singleton
class SessionDataStore @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    private object Keys {
        val TOKEN = stringPreferencesKey("auth_token")
        val USER_ID = stringPreferencesKey("user_id")
        val FULL_NAME = stringPreferencesKey("full_name")
        val EMAIL = stringPreferencesKey("email")
        val ROLE = stringPreferencesKey("user_role")
    }

    val sessionFlow: Flow<UserSession?> = context.sessionDataStore.data.map { prefs ->
        val token = prefs[Keys.TOKEN]
        val userId = prefs[Keys.USER_ID]
        val fullName = prefs[Keys.FULL_NAME]
        val email = prefs[Keys.EMAIL]
        val role = prefs[Keys.ROLE]
        if (token.isNullOrBlank() || userId.isNullOrBlank()) {
            null
        } else {
            UserSession(
                token = token,
                userId = userId,
                fullName = fullName.orEmpty(),
                email = email.orEmpty(),
                role = UserRole.fromRaw(role)
            )
        }
    }

    suspend fun readSession(): UserSession? = sessionFlow.first()

    suspend fun save(session: UserSession) {
        context.sessionDataStore.edit { prefs ->
            prefs[Keys.TOKEN] = session.token
            prefs[Keys.USER_ID] = session.userId
            prefs[Keys.FULL_NAME] = session.fullName
            prefs[Keys.EMAIL] = session.email
            prefs[Keys.ROLE] = session.role.name
        }
    }

    suspend fun clear() {
        context.sessionDataStore.edit { prefs ->
            prefs.clear()
        }
    }
}
