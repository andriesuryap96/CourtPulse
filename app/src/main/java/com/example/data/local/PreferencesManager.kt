package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "courtpulse_prefs")

data class CloudSession(
    val accessToken: String = "",
    val refreshToken: String = "",
    val userId: String = "",
    val email: String = "",
    val lastSyncMs: Long = 0L
) {
    val isSignedIn: Boolean get() = accessToken.isNotBlank() && userId.isNotBlank()
}

class PreferencesManager(private val context: Context) {

    private val keyVoiceDefault = booleanPreferencesKey("voice_default")
    private val keyAccessToken = stringPreferencesKey("sb_access_token")
    private val keyRefreshToken = stringPreferencesKey("sb_refresh_token")
    private val keyUserId = stringPreferencesKey("sb_user_id")
    private val keyEmail = stringPreferencesKey("sb_email")
    private val keyLastSyncMs = longPreferencesKey("sb_last_sync_ms")

    val voiceDefaultEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[keyVoiceDefault] ?: false
    }

    val cloudSession: Flow<CloudSession> = context.dataStore.data.map { prefs ->
        CloudSession(
            accessToken = prefs[keyAccessToken].orEmpty(),
            refreshToken = prefs[keyRefreshToken].orEmpty(),
            userId = prefs[keyUserId].orEmpty(),
            email = prefs[keyEmail].orEmpty(),
            lastSyncMs = prefs[keyLastSyncMs] ?: 0L
        )
    }

    suspend fun setVoiceDefault(enabled: Boolean) {
        context.dataStore.edit { it[keyVoiceDefault] = enabled }
    }

    suspend fun saveSession(session: CloudSession) {
        context.dataStore.edit {
            it[keyAccessToken] = session.accessToken
            it[keyRefreshToken] = session.refreshToken
            it[keyUserId] = session.userId
            it[keyEmail] = session.email
            it[keyLastSyncMs] = session.lastSyncMs
        }
    }

    suspend fun updateLastSync(timestampMs: Long) {
        context.dataStore.edit { it[keyLastSyncMs] = timestampMs }
    }

    suspend fun clearSession() {
        context.dataStore.edit {
            it.remove(keyAccessToken)
            it.remove(keyRefreshToken)
            it.remove(keyUserId)
            it.remove(keyEmail)
        }
    }
}
