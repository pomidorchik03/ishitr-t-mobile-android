package com.example.ishitr_t_mobile_android.data.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CreateGroupRequest(
    val name: String,
    @SerialName("tariff_id") val tariffId: String
)

@Serializable
data class AddMemberRequest(
    val phone: String,
    val name: String
)

@Serializable
data class SetLimitRequest(
    @SerialName("gb_limit") val gbLimit: Double?,
    @SerialName("minutes_limit") val minutesLimit: Int?
)

@Serializable
data class GroupMemberDto(
    val id: String,
    val name: String,
    val phone: String,
    val role: String, // "OWNER" | "MEMBER"
    @SerialName("gb_limit") val gbLimit: Double? = null,
    @SerialName("gb_used") val gbUsed: Double = 0.0,
    @SerialName("minutes_limit") val minutesLimit: Int? = null,
    @SerialName("minutes_used") val minutesUsed: Int = 0,
    @SerialName("is_blocked") val isBlocked: Boolean = false
)

@Serializable
data class GroupResponse(
    val id: String,
    val name: String,
    @SerialName("max_members") val maxMembers: Int = 4,
    val members: List<GroupMemberDto> = emptyList()
)