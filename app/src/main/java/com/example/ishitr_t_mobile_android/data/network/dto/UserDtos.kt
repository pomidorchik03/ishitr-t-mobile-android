package com.example.ishitr_t_mobile_android.data.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class UserProfileDto(
    @SerialName("user_id") val userId: Int,
    @SerialName("phone_number") val phoneNumber: String,
    val name: String? = null,
    @SerialName("created_at") val createdAt: String
)

@Serializable
data class GroupContextDto(
    @SerialName("group_id") val groupId: Int,
    val role: String, // "OWNER" | "MEMBER"
    @SerialName("member_count") val memberCount: Int
)

@Serializable
data class UserProfileResponse(
    val user: UserProfileDto,
    val group: GroupContextDto? = null
)

@Serializable
data class UpdateUserRequest(
    val name: String
)