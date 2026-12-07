package com.example.ishitr_t_mobile_android.data.repository

import com.example.ishitr_t_mobile_android.data.model.RequestCodeResult
import com.example.ishitr_t_mobile_android.data.model.UserSession
import com.example.ishitr_t_mobile_android.data.network.NetworkError
import com.example.ishitr_t_mobile_android.data.network.NetworkResult
import com.example.ishitr_t_mobile_android.data.network.api.AuthService
import com.example.ishitr_t_mobile_android.data.network.dto.LogoutRequest
import com.example.ishitr_t_mobile_android.data.network.dto.RequestCodeRequest
import com.example.ishitr_t_mobile_android.data.network.dto.VerifyCodeRequest
import com.example.ishitr_t_mobile_android.data.network.safeApiCall
import com.example.ishitr_t_mobile_android.data.network.safeApiCallNoContent
import kotlinx.coroutines.flow.first

class AuthRepository(
    private val authService: AuthService,
    private val tokenStorage: TokenStorage
) {
    suspend fun requestCode(phone: String): NetworkResult<RequestCodeResult> {
        val normalizedPhone = normalizePhoneToE164(phone)
        return when (
            val result = safeApiCall {
                authService.requestCode(RequestCodeRequest(phoneNumber = normalizedPhone))
            }
        ) {
            is NetworkResult.Success -> NetworkResult.Success(
                RequestCodeResult(
                    sessionId = result.data.sessionId,
                    cooldownSeconds = result.data.cooldownSeconds,
                    codeTtlSeconds = result.data.codeTtlSeconds,
                    debugCode = result.data.code
                )
            )
            is NetworkResult.Error -> result
        }
    }

    suspend fun verifyCode(sessionId: String, code: String): NetworkResult<UserSession> {
        return when (
            val result = safeApiCall {
                authService.verifyCode(VerifyCodeRequest(sessionId = sessionId, code = code))
            }
        ) {
            is NetworkResult.Success -> {
                val data = result.data
                val now = System.currentTimeMillis()
                tokenStorage.saveTokens(
                    accessToken = data.tokens.accessToken,
                    refreshToken = data.tokens.refreshToken,
                    expiresAtMillis = now + data.tokens.accessTokenTtlSeconds * 1000L,
                    refreshExpiresAtMillis = now + data.tokens.refreshTokenTtlSeconds * 1000L
                )
                NetworkResult.Success(
                    UserSession(
                        user = data.user.toDomain(),
                        group = data.group?.toDomain(),
                        isNewUser = data.isNewUser
                    )
                )
            }
            is NetworkResult.Error -> result
        }
    }

    suspend fun logout(): NetworkResult<Unit> {
        return try {
            val tokens = tokenStorage.tokensFlow.first()
            val accessToken = tokens.accessToken
            val refreshToken = tokens.refreshToken
            if (accessToken.isNullOrBlank() || refreshToken.isNullOrBlank()) {
                // Без пары возможен только локальный выход, не серверный отзыв.
                NetworkResult.Error(NetworkError.Unauthorized())
            } else {
                safeApiCallNoContent {
                    authService.logout(
                        authorization = "Bearer $accessToken",
                        request = LogoutRequest(refreshToken = refreshToken)
                    )
                }
            }
        } finally {
            // Токены очищаются атомарно даже если сервер недоступен или вернул ошибку
            tokenStorage.clearTokens()
        }
    }

    private fun normalizePhoneToE164(raw: String): String {
        val digits = raw.filter(Char::isDigit)
        return when {
            digits.length == 11 && digits.startsWith("8") -> "+7${digits.drop(1)}"
            digits.length == 11 && digits.startsWith("7") -> "+$digits"
            digits.length == 10 -> "+7$digits"
            raw.trim().startsWith("+") -> "+$digits"
            else -> raw.trim()
        }
    }
}