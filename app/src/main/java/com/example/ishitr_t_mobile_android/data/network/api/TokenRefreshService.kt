package com.example.ishitr_t_mobile_android.data.network.api

import com.example.ishitr_t_mobile_android.data.network.AuthInterceptor
import com.example.ishitr_t_mobile_android.data.network.dto.RefreshRequest
import com.example.ishitr_t_mobile_android.data.network.dto.RefreshResponse
import retrofit2.http.Body
import retrofit2.http.Headers
import retrofit2.http.POST

/**
 * Обновление пары токенов. Запрос выполняется без Authorization (No-Auth)
 * на отдельном OkHttpClient без TokenAuthenticator — иначе получился бы цикл.
 */
interface TokenRefreshService {

    @Headers(AuthInterceptor.NO_AUTH_HEADER_VALUE)
    @POST("api/v1/auth/refresh")
    suspend fun refresh(@Body request: RefreshRequest): RefreshResponse
}
