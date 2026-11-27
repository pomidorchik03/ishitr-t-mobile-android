package com.example.ishitr_t_mobile_android.data.repository

import com.example.ishitr_t_mobile_android.data.network.NetworkResult
import com.example.ishitr_t_mobile_android.data.network.api.AuthService
import com.example.ishitr_t_mobile_android.data.network.dto.RequestCodeRequest
import com.example.ishitr_t_mobile_android.data.network.dto.VerifyCodeRequest
import com.example.ishitr_t_mobile_android.data.network.safeApiCall

class AuthRepository(
    private val authService: AuthService,
    private val tokenStorage: TokenStorage
) {
    suspend fun requestCode(phone: String): NetworkResult<Unit> {
        return when (val result = safeApiCall { authService.requestCode(RequestCodeRequest(phone)) }) {
            is NetworkResult.Success -> NetworkResult.Success(Unit)
            is NetworkResult.Error -> result
        }
    }

    suspend fun verifyCode(phone: String, code: String): NetworkResult<Unit> {
        return when (val result = safeApiCall { authService.verifyCode(VerifyCodeRequest(phone, code)) }) {
            is NetworkResult.Success -> {
                val expiresAt = System.currentTimeMillis() + result.data.expiresInSec * 1000L
                tokenStorage.saveTokens(
                    accessToken = result.data.accessToken,
                    refreshToken = result.data.refreshToken,
                    expiresAtMillis = expiresAt
                )
                NetworkResult.Success(Unit)
            }
            is NetworkResult.Error -> result
        }
    }

    suspend fun logout(): NetworkResult<Unit> {
        val result = safeApiCall { authService.logout() }
        // Токены очищаются атомарно даже если сервер недоступен
        tokenStorage.clearTokens()
        return result
    }
}