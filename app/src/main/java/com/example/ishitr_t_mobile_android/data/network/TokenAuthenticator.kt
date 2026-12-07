package com.example.ishitr_t_mobile_android.data.network

import com.example.ishitr_t_mobile_android.data.network.api.LOGOUT_PATH
import com.example.ishitr_t_mobile_android.data.network.api.TokenRefreshService
import com.example.ishitr_t_mobile_android.data.network.dto.LogoutRequest
import com.example.ishitr_t_mobile_android.data.network.dto.RefreshRequest
import com.example.ishitr_t_mobile_android.data.repository.TokenStorage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.Authenticator
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.Route
import retrofit2.HttpException

/**
 * OkHttp Authenticator: при 401 обновляет пару токенов и повторяет запрос с новым Bearer.
 * Параллельные 401 сериализуются через refreshLock, а double-check по токену в хранилище
 * не даёт вызвать /refresh повторно, если токен уже обновлён другим потоком.
 * При 400 или 401 от /refresh очищает токены и отправляет [SessionEvent.Unauthorized].
 * При отмене пробрасывает [CancellationException]. При остальных ошибках обновления
 * сохраняет сессию и возвращает `null`, чтобы OkHttp передал исходный 401 вызывающему коду.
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

        val isLogout = originalRequest.method == "POST" &&
            originalRequest.url.encodedPath.endsWith("/$LOGOUT_PATH")

        synchronized(refreshLock) {
            val staleAccessToken = originalRequest.header(AUTHORIZATION_HEADER)
                ?.removePrefix(BEARER_PREFIX)
                ?.trim()

            val logoutTokens = if (isLogout) runBlocking { tokenStorage.tokensFlow.first() } else null
            val currentAccessToken = if (logoutTokens != null) logoutTokens.accessToken
            else runBlocking { tokenStorage.getAccessToken() }

            // Double-check: токен уже обновлён другим потоком — повторяем запрос без /refresh.
            if (!currentAccessToken.isNullOrBlank() && currentAccessToken != staleAccessToken) {
                return retryRequest(originalRequest, currentAccessToken, isLogout, logoutTokens?.refreshToken)
            }

            val refreshToken = if (logoutTokens != null) logoutTokens.refreshToken
            else runBlocking { tokenStorage.getRefreshToken() }
            if (refreshToken.isNullOrBlank()) {
                invalidateSession()
                return null
            }

            // Только 400/401 от /refresh означают, что сервер отверг refresh-токен.
            // При остальных сбоях оставляем токены для следующей попытки.
            val refreshed = try {
                runBlocking { tokenRefreshService.refresh(RefreshRequest(refreshToken)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                if (e.code() == 400 || e.code() == 401) {
                    invalidateSession()
                }
                return null
            } catch (_: Exception) {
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

            return retryRequest(originalRequest, tokens.accessToken, isLogout, tokens.refreshToken)
        }
    }

    private fun retryRequest(
        originalRequest: Request,
        accessToken: String,
        isLogout: Boolean,
        refreshToken: String?
    ): Request? {
        val builder = originalRequest.newBuilder()
            .header(AUTHORIZATION_HEADER, "$BEARER_PREFIX$accessToken")
        if (isLogout) {
            if (accessToken.isBlank() || refreshToken.isNullOrBlank()) return null
            // Logout отзывает сессию по refresh_token. После ротации нельзя повторять старое тело.
            val body = Json.encodeToString(LogoutRequest.serializer(), LogoutRequest(refreshToken))
                .toRequestBody("application/json".toMediaType())
            builder.post(body)
        }
        return builder.build()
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
