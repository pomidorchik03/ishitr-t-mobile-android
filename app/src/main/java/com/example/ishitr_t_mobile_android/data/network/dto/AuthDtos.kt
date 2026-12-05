package com.example.ishitr_t_mobile_android.data.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class RequestCodeRequest(
    @SerialName("phone_number") val phoneNumber: String
)

@Serializable
data class RequestCodeResponse(
    @SerialName("session_id") val sessionId: String,
    val code: String,
    @SerialName("code_ttl_seconds") val codeTtlSeconds: Int,
    @SerialName("cooldown_seconds") val cooldownSeconds: Int,
    @SerialName("expires_at") val expiresAt: String? = null
)

@Serializable
data class VerifyCodeRequest(
    @SerialName("session_id") val sessionId: String,
    val code: String
)

@Serializable
data class VerifyCodeResponse(
    val tokens: TokenPair,
    val user: UserProfileDto,
    @SerialName("is_new_user") val isNewUser: Boolean,
    val group: GroupContextDto? = null
)

@Serializable
data class RefreshRequest(
    @SerialName("refresh_token") val refreshToken: String
)

@Serializable
data class TokenPair(
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String,
    @SerialName("access_token_ttl_seconds") val accessTokenTtlSeconds: Long = 900L,
    @SerialName("refresh_token_ttl_seconds") val refreshTokenTtlSeconds: Long = 2592000L,
    @SerialName("access_token_expires_at") val accessTokenExpiresAt: String? = null,
    @SerialName("refresh_token_expires_at") val refreshTokenExpiresAt: String? = null
)

@Serializable
data class RefreshResponse(
    val tokens: TokenPair
)

@Serializable
data class LogoutRequest(
    @SerialName("refresh_token") val refreshToken: String
)