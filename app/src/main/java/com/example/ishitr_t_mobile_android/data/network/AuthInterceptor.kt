package com.example.ishitr_t_mobile_android.data.network

import com.example.ishitr_t_mobile_android.data.repository.TokenStorage
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response

class AuthInterceptor(
    private val tokenStorage: TokenStorage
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

        // 401 здесь не обрабатывается: очистку токенов и ретрай делает TokenAuthenticator.
        return chain.proceed(requestBuilder.build())
    }

    companion object {
        const val NO_AUTH_HEADER = "No-Auth"
        const val NO_AUTH_HEADER_VALUE = "$NO_AUTH_HEADER: true"
    }
}
