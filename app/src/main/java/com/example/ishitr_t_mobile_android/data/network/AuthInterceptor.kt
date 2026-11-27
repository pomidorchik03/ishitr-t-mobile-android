package com.example.ishitr_t_mobile_android.data.network

import com.example.ishitr_t_mobile_android.data.repository.TokenStorage
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response

class AuthInterceptor(
    private val tokenStorage: TokenStorage,
    private val sessionEventBus: SessionEventBus
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val isPublicEndpoint = originalRequest.header(NO_AUTH_HEADER) != null

        val requestBuilder = originalRequest.newBuilder()
            .removeHeader(NO_AUTH_HEADER)

        if (!isPublicEndpoint) {
            val token = runBlocking { tokenStorage.getAccessToken() }
            if (!token.isNullOrBlank()) {
                requestBuilder.header("Authorization", "Bearer $token")
            }
        }

        val response = chain.proceed(requestBuilder.build())

        if (response.code == 401 && !isPublicEndpoint) {
            runBlocking { tokenStorage.clearTokens() }
            sessionEventBus.emitUnauthorized()
        }

        return response
    }

    companion object {
        const val NO_AUTH_HEADER = "No-Auth"
        const val NO_AUTH_HEADER_VALUE = "$NO_AUTH_HEADER: true"
    }
}