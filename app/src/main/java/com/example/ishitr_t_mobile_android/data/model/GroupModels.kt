package com.example.ishitr_t_mobile_android.data.model

import androidx.compose.runtime.Immutable
import com.example.ishitr_t_mobile_android.ui.theme.UserRole

enum class ResourceType(val apiValue: String) {
    TRAFFIC("TRAFFIC"),
    MINUTES("MINUTES");

    companion object {
        fun fromApi(value: String): ResourceType =
            entries.find { it.apiValue.equals(value, ignoreCase = true) } ?: TRAFFIC
    }
}

sealed interface LimitChange {
    data object Applied : LimitChange
    data class Rejected(val errorCode: String?, val reason: String?) : LimitChange
    data object Unconfirmed : LimitChange
}

enum class LimitStatus {
    NOT_SET,
    ACTIVE,
    BLOCKED;

    companion object {
        fun fromApi(value: String): LimitStatus =
            entries.find { it.name.equals(value, ignoreCase = true) } ?: NOT_SET
    }
}

enum class OwnershipTransferStatus {
    PENDING,
    ACCEPTED,
    DECLINED,
    CANCELLED,
    EXPIRED;

    companion object {
        fun fromApi(value: String): OwnershipTransferStatus =
            entries.find { it.name.equals(value, ignoreCase = true) } ?: PENDING
    }
}

@Immutable
data class ResourceLimit(
    val resourceType: ResourceType,
    val limitValue: Double,
    val usedValue: Double,
    val status: LimitStatus
) {
    val isPersonalLimitSet: Boolean
        get() = status != LimitStatus.NOT_SET

    val isBlocked: Boolean
        get() = status == LimitStatus.BLOCKED

    val remainingValue: Double
        get() = (limitValue - usedValue).coerceAtLeast(0.0)

    val usageProgress: Float
        get() = if (limitValue > 0.0) (usedValue / limitValue).toFloat().coerceIn(0f, 1f) else 0f
}

@Immutable
data class TariffPackage(
    val packageId: Int,
    val name: String,
    val totalTrafficGb: Double,
    val totalMinutes: Int,
    val periodStart: String,
    val periodEnd: String
)

@Immutable
data class OwnershipTransfer(
    val transferId: Int,
    val groupId: Int,
    val fromUserId: Int,
    val toUserId: Int,
    val status: OwnershipTransferStatus,
    val createdAt: String,
    val expiresAt: String,
    val respondedAt: String? = null
)

@Immutable
data class GroupMember(
    val userId: Int,
    val phoneNumber: String,
    val name: String,
    val role: UserRole,
    val isActive: Boolean,
    val joinedAt: String,
    val limits: List<ResourceLimit>
) {
    val trafficLimit: ResourceLimit?
        get() = limits.find { it.resourceType == ResourceType.TRAFFIC }

    val minutesLimit: ResourceLimit?
        get() = limits.find { it.resourceType == ResourceType.MINUTES }
}

@Immutable
data class GroupUsage(val trafficGb: Double, val minutes: Double)

@Immutable
data class GroupDetail(
    val groupId: Int,
    val name: String,
    val ownerId: Int,
    val isActive: Boolean,
    val createdAt: String,
    val memberCount: Int,
    val maxMembers: Int = MAX_GROUP_MEMBERS,
    val transferPending: OwnershipTransfer? = null,
    val members: List<GroupMember>,
    val tariffPackage: TariffPackage?,
    // Usage from group detail before participant limits are filtered or replaced for clients.
    val reportedGroupUsage: GroupUsage? = null
) {
    val totalTrafficUsedGb: Double
        get() = reportedGroupUsage?.trafficGb ?: members.sumOf { it.trafficLimit?.usedValue ?: 0.0 }

    val totalMinutesUsed: Double
        get() = reportedGroupUsage?.minutes ?: members.sumOf { it.minutesLimit?.usedValue ?: 0.0 }

    fun roleForUser(userId: Int?): UserRole =
        if (userId != null && ownerId == userId) UserRole.OWNER else UserRole.CLIENT

    fun toGroupContext(currentUserId: Int?): GroupContext = GroupContext(
        groupId = groupId,
        role = roleForUser(currentUserId),
        memberCount = memberCount
    )

    companion object {
        const val MAX_GROUP_MEMBERS = 4
    }
}

@Immutable
data class InvitableUser(
    val userId: Int,
    val phoneNumber: String,
    val name: String
)