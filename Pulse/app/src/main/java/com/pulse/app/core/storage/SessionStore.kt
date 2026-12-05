package com.pulse.app.core.storage

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.dataStore by preferencesDataStore(name = "pulse_session")

class SessionStore(private val context: Context) {
    private val tokenKey = stringPreferencesKey("access_token")
    private val userIdKey = stringPreferencesKey("user_id")
    private val nameKey = stringPreferencesKey("user_name")
    private val emailKey = stringPreferencesKey("user_email")
    private val phoneKey = stringPreferencesKey("user_phone")
    private val photoKey = stringPreferencesKey("user_photo")
    private val screenKey = stringPreferencesKey("last_screen")

    suspend fun saveSession(
        token: String,
        userId: String,
        name: String,
        email: String?,
        phone: String?,
        photo: String?
    ) {
        context.dataStore.edit { preferences ->
            preferences[tokenKey] = token
            preferences[userIdKey] = userId
            preferences[nameKey] = name
            preferences[emailKey] = email.orEmpty()
            preferences[phoneKey] = phone.orEmpty()
            preferences[photoKey] = photo.orEmpty()
        }
        SessionCache.token = token
    }

    suspend fun token(): String? = context.dataStore.data.first()[tokenKey]

    suspend fun user(): Map<String, String> {
        val preferences = context.dataStore.data.first()
        return mapOf(
            "user_id" to (preferences[userIdKey] ?: ""),
            "name" to (preferences[nameKey] ?: ""),
            "email" to (preferences[emailKey] ?: ""),
            "phone" to (preferences[phoneKey] ?: ""),
            "photo" to (preferences[photoKey] ?: "")
        )
    }

    suspend fun saveScreen(screen: String) {
        context.dataStore.edit { preferences -> preferences[screenKey] = screen }
    }

    suspend fun lastScreen(): String = context.dataStore.data.first()[screenKey] ?: "home"

    suspend fun clear() {
        context.dataStore.edit { preferences -> preferences.clear() }
        SessionCache.token = null
    }
}

object SessionCache {
    @Volatile
    var token: String? = null
}
