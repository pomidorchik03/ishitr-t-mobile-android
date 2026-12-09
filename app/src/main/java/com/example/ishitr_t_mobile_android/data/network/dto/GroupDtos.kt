package com.example.ishitr_t_mobile_android.data.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CreateGroupRequest(
    val name: String? = null,
    @SerialName("member_ids") val memberIds: List<Int>
)
@Serializable
data class AddMemberRequest(
    @SerialName("user_id") val userId: Int? = null,
    @SerialName("phone_number") val phoneNumber: String? = null
)

@Serializable
data class SetLimitRequest(
    @SerialName("resource_type") val resourceType: String, // "TRAFFIC" | "MINUTES"
    @SerialName("limit_value") val limitValue: Double
)

@Serializable
data class LimitUpdateItemDto(
    @SerialName("user_id") val userId: Int,
    val limits: List<SetLimitRequest>
)

@Serializable
data class BatchUpdateLimitsRequest(
    val updates: List<LimitUpdateItemDto>
)

@Serializable
data class TransferOwnershipRequest(
    @SerialName("new_owner_id") val newOwnerId: Int
)

@Serializable
data class UserLimitDetailDto(
    @SerialName("resource_type") val resourceType: String, // "TRAFFIC" | "MINUTES"
    @SerialName("limit_value") val limitValue: Double,
    @SerialName("used_value") val usedValue: Double,
    val status: String // "NOT_SET" | "ACTIVE" | "BLOCKED"
)

@Serializable
data class UserLimitResponse(
    @SerialName("user_id") val userId: Int,
    @SerialName("group_id") val groupId: Int,
    @SerialName("resource_type") val resourceType: String,
    @SerialName("limit_value") val limitValue: Double,
    @SerialName("used_value") val usedValue: Double,
    val status: String,
    @SerialName("min_allowed") val minAllowed: Double,
    @SerialName("max_allowed") val maxAllowed: Double
)

@Serializable
data class MemberLimitsDto(
    @SerialName("user_id") val userId: Int,
    @SerialName("phone_number") val phoneNumber: String,
    val name: String? = null,
    val role: String,
    val limits: List<UserLimitDetailDto> = emptyList()
)

@Serializable
data class GroupLimitsResponse(
    @SerialName("group_id") val groupId: Int,
    val members: List<MemberLimitsDto> = emptyList()
)

@Serializable
data class MemberLimitResultDto(
    @SerialName("user_id") val userId: Int,
    @SerialName("resource_type") val resourceType: String,
    val status: String, // "APPLIED" | "REJECTED"
    @SerialName("error_code") val errorCode: String? = null,
    val limit: UserLimitDetailDto? = null
)

@Serializable
data class BatchUpdateLimitsResponse(
    @SerialName("group_id") val groupId: Int,
    val results: List<MemberLimitResultDto> = emptyList()
)

@Serializable
data class PackageInfoDto(
    @SerialName("package_id") val packageId: Int,
    val name: String,
    @SerialName("total_traffic_gb") val totalTrafficGb: Double,
    @SerialName("total_minutes") val totalMinutes: Int,
    @SerialName("period_start") val periodStart: String,
    @SerialName("period_end") val periodEnd: String
)

@Serializable
data class OwnershipTransferInfoDto(
    @SerialName("transfer_id") val transferId: Int,
    @SerialName("group_id") val groupId: Int,
    @SerialName("from_user_id") val fromUserId: Int,
    @SerialName("to_user_id") val toUserId: Int,
    val status: String, // "PENDING" | "ACCEPTED" | "DECLINED" | "CANCELLED" | "EXPIRED"
    @SerialName("created_at") val createdAt: String,
    @SerialName("expires_at") val expiresAt: String,
    @SerialName("responded_at") val respondedAt: String? = null
)

@Serializable
data class OwnershipTransferResponse(
    @SerialName("group_id") val groupId: Int,
    val transfer: OwnershipTransferInfoDto
)

@Serializable
data class PendingOwnershipTransfersResponse(
    @SerialName("group_id") val groupId: Int,
    val transfers: List<OwnershipTransferInfoDto> = emptyList()
)

@Serializable
data class GroupMemberDetailDto(
    @SerialName("user_id") val userId: Int,
    @SerialName("phone_number") val phoneNumber: String,
    val name: String? = null,
    val role: String, // "OWNER" | "MEMBER"
    val status: String, // "ACTIVE" | "LEFT" | "EXCLUDED"
    @SerialName("joined_at") val joinedAt: String,
    @SerialName("left_at") val leftAt: String? = null,
    val limits: List<UserLimitDetailDto> = emptyList()
)

@Serializable
data class GroupDetailResponse(
    @SerialName("group_id") val groupId: Int,
    val name: String? = null,
    @SerialName("owner_id") val ownerId: Int,
    val status: String, // "ACTIVE" | "DISBANDED"
    @SerialName("created_at") val createdAt: String,
    @SerialName("member_count") val memberCount: Int,
    @SerialName("transfer_pending") val transferPending: OwnershipTransferInfoDto? = null,
    val members: List<GroupMemberDetailDto> = emptyList(),
    @SerialName("package") val tariffPackage: PackageInfoDto
)

@Serializable
data class ContactDto(
    @SerialName("user_id") val userId: Int,
    @SerialName("phone_number") val phoneNumber: String,
    val name: String? = null
)

@Serializable
data class ContactsResponse(
    val contacts: List<ContactDto> = emptyList()
)

@Serializable
data class UserSearchResultDto(
    @SerialName("user_id") val userId: Int,
    @SerialName("phone_number") val phoneNumber: String,
    val name: String? = null
)

@Serializable
data class UserSearchResponse(
    val results: List<UserSearchResultDto> = emptyList()
)