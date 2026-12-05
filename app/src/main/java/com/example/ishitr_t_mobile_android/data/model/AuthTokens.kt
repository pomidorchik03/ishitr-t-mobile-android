package com.example.ishitr_t_mobile_android.data.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Immutable
@Serializable
data class AuthTokens(
    val accessToken: String? = null,
    val refreshToken: String? = null,
    val expiresAtMillis: Long = 0L,
    val refreshExpiresAtMillis: Long = 0L

) {
    val isAuthorized: Boolean
        get() = !accessToken.isNullOrBlank() && !refreshToken.isNullOrBlank()

    fun isValid(currentTimeMillis: Long = System.currentTimeMillis()): Boolean {
        return isAuthorized && expiresAtMillis > currentTimeMillis
    }
    fun isRefreshValid(currentTimeMillis: Long = System.currentTimeMillis()): Boolean {
        return isAuthorized && refreshExpiresAtMillis > currentTimeMillis
    }
}
