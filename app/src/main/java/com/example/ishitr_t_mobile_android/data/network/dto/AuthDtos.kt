package com.example.ishitr_t_mobile_android.data.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class RequestCodeRequest(
    val phone: String
)

@Serializable
data class RequestCodeResponse(
    val message: String,
    @SerialName("retry_after_sec") val retryAfterSec: Int = 60
)

@Serializable
data class VerifyCodeRequest(
    val phone: String,
    val code: String
)

@Serializable
data class VerifyCodeResponse(
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String,
    @SerialName("expires_in_sec") val expiresInSec: Long = 86400L
)