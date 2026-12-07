package com.example.ishitr_t_mobile_android.data.network.api

import com.example.ishitr_t_mobile_android.data.network.AuthInterceptor
import com.example.ishitr_t_mobile_android.data.network.dto.LogoutRequest
import com.example.ishitr_t_mobile_android.data.network.dto.RequestCodeRequest
import com.example.ishitr_t_mobile_android.data.network.dto.RequestCodeResponse
import com.example.ishitr_t_mobile_android.data.network.dto.VerifyCodeRequest
import com.example.ishitr_t_mobile_android.data.network.dto.VerifyCodeResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST

internal const val LOGOUT_PATH = "api/v1/auth/logout"

interface AuthService {

    @Headers(AuthInterceptor.NO_AUTH_HEADER_VALUE)
    @POST("api/v1/auth/request-code")
    suspend fun requestCode(@Body request: RequestCodeRequest): RequestCodeResponse

    @Headers(AuthInterceptor.NO_AUTH_HEADER_VALUE)
    @POST("api/v1/auth/verify-code")
    suspend fun verifyCode(@Body request: VerifyCodeRequest): VerifyCodeResponse

    // Не подставлять Bearer из хранилища: он уже выбран вместе с refresh_token.
    @Headers(AuthInterceptor.NO_AUTH_HEADER_VALUE)
    @POST(LOGOUT_PATH)
    suspend fun logout(
        @Header("Authorization") authorization: String,
        @Body request: LogoutRequest
    ): Response<Unit>
}