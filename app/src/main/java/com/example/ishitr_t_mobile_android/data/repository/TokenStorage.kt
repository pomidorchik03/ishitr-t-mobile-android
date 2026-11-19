package com.example.ishitr_t_mobile_android.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.IOException
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ishitr_t_mobile_android.data.model.AuthTokens
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map


private val Context.authDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "t_mobile_auth_tokens"
)

class TokenStorage(
    private val context: Context
) {
    private object PreferencesKeys {
        val ACCESS_TOKEN = stringPreferencesKey("access_token")
        val REFRESH_TOKEN = stringPreferencesKey("refresh_token")
        val EXPIRES_AT_MILLIS = longPreferencesKey("expires_at_millis")
    }

    val tokensFlow: Flow<AuthTokens> = context.authDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            AuthTokens(
                accessToken = preferences[PreferencesKeys.ACCESS_TOKEN],
                refreshToken = preferences[PreferencesKeys.REFRESH_TOKEN],
                expiresAtMillis = preferences[PreferencesKeys.EXPIRES_AT_MILLIS] ?: 0L
            )
        }

    val accessTokenFlow: Flow<String?> = tokensFlow.map { it.accessToken }

    val refreshTokenFlow: Flow<String?> = tokensFlow.map { it.refreshToken }

    val isAuthorizedFlow: Flow<Boolean> = tokensFlow.map { it.isAuthorized }

    suspend fun saveTokens(
        accessToken: String,
        refreshToken: String,
        expiresAtMillis: Long = System.currentTimeMillis() + DEFAULT_TOKEN_TTL_MILLIS
    ) {
        context.authDataStore.edit {preferences ->
            preferences[PreferencesKeys.ACCESS_TOKEN] = accessToken
            preferences[PreferencesKeys.REFRESH_TOKEN] = refreshToken
            preferences[PreferencesKeys.EXPIRES_AT_MILLIS] = expiresAtMillis
        }
    }

    suspend fun updateAccessToken(
        accessToken: String,
        expiresAtMillis: Long = System.currentTimeMillis() + DEFAULT_TOKEN_TTL_MILLIS
    ) {
        context.authDataStore.edit { preferences ->
            preferences[PreferencesKeys.ACCESS_TOKEN] = accessToken
            preferences[PreferencesKeys.EXPIRES_AT_MILLIS] = expiresAtMillis
        }
    }

    suspend fun hasValidSession(currentTimeMillis: Long = System.currentTimeMillis())
    : Boolean {
        val tokens = tokensFlow.first()
        if (!tokens.isAuthorized) {
            return false
        }
        if (!tokens.isValid(currentTimeMillis)) {
            clearTokens()
            return false
        }
        return true
    }

    suspend fun getAccessToken(): String? = accessTokenFlow.first()

    suspend fun getRefreshToken(): String? = refreshTokenFlow.first()

    suspend fun clearTokens() {
        context.authDataStore.edit { preferences ->
            preferences.remove(PreferencesKeys.ACCESS_TOKEN)
            preferences.remove(PreferencesKeys.REFRESH_TOKEN)
            preferences.remove(PreferencesKeys.EXPIRES_AT_MILLIS)
        }
    }

    companion object{
        const val DEFAULT_TOKEN_TTL_MILLIS: Long = 24L * 60L * 60L * 1000L
    }
}
