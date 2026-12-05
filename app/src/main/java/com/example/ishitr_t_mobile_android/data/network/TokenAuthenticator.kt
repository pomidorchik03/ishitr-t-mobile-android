package com.example.ishitr_t_mobile_android.data.network

import com.example.ishitr_t_mobile_android.data.network.api.TokenRefreshService
import com.example.ishitr_t_mobile_android.data.network.dto.RefreshRequest
import com.example.ishitr_t_mobile_android.data.repository.TokenStorage
import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route

/**
 * OkHttp Authenticator: при 401 обновляет пару токенов и повторяет запрос с новым Bearer.
 * Параллельные 401 сериализуются через refreshLock, а double-check по токену в хранилище
 * не даёт вызвать /refresh повторно, если токен уже обновлён другим потоком.
 */
class TokenAuthenticator(
    private val tokenStorage: TokenStorage,
    private val tokenRefreshService: TokenRefreshService,
    private val sessionEventBus: SessionEventBus
) : Authenticator {

    private val refreshLock = Any()

    override fun authenticate(route: Route?, response: Response): Request? {
        val originalRequest = response.request

        // Public-запросы (без Bearer) не имеют смысла рефрешить.
        if (originalRequest.header(AUTHORIZATION_HEADER) == null) {
            return null
        }

        // Защита от бесконечного цикла: после одного ретрая второй 401 уже не обрабатываем.
        if (retryCount(response) >= MAX_RETRIES) {
            invalidateSession()
            return null
        }

        synchronized(refreshLock) {
            val staleAccessToken = originalRequest.header(AUTHORIZATION_HEADER)
                ?.removePrefix(BEARER_PREFIX)
                ?.trim()

            val currentAccessToken = runBlocking { tokenStorage.getAccessToken() }

            // Double-check: токен уже обновлён другим потоком — повторяем запрос без /refresh.
            if (!currentAccessToken.isNullOrBlank() && currentAccessToken != staleAccessToken) {
                return originalRequest.newBuilder()
                    .header(AUTHORIZATION_HEADER, "$BEARER_PREFIX$currentAccessToken")
                    .build()
            }

            val refreshToken = runBlocking { tokenStorage.getRefreshToken() }
            if (refreshToken.isNullOrBlank()) {
                invalidateSession()
                return null
            }

            val refreshed = runBlocking {
                runCatching { tokenRefreshService.refresh(RefreshRequest(refreshToken)) }
            }.getOrNull()

            if (refreshed == null) {
                // Refresh-токен отозван/невалиден или стенд недоступен — сессию сбрасываем.
                invalidateSession()
                return null
            }

            val tokens = refreshed.tokens
            val expiresAtMillis = System.currentTimeMillis() + tokens.accessTokenTtlSeconds * 1000L
            val refreshExpiresAtMillis = System.currentTimeMillis() + tokens.refreshTokenTtlSeconds * 1000L
            runBlocking {
                tokenStorage.saveTokens(
                    accessToken = tokens.accessToken,
                    refreshToken = tokens.refreshToken,
                    expiresAtMillis = expiresAtMillis,
                    refreshExpiresAtMillis = refreshExpiresAtMillis
                )
            }

            return originalRequest.newBuilder()
                .header(AUTHORIZATION_HEADER, "$BEARER_PREFIX${tokens.accessToken}")
                .build()
        }
    }

    private fun invalidateSession() {
        runBlocking { tokenStorage.clearTokens() }
        sessionEventBus.emitUnauthorized()
    }

    private fun retryCount(response: Response): Int {
        var count = 1
        var prior = response.priorResponse
        while (prior != null) {
            count++
            prior = prior.priorResponse
        }
        return count
    }

    companion object {
        private const val AUTHORIZATION_HEADER = "Authorization"
        private const val BEARER_PREFIX = "Bearer "
        private const val MAX_RETRIES = 2
    }
}
