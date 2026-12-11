package com.example.ishitr_t_mobile_android.data.model

import androidx.compose.runtime.Immutable
import com.example.ishitr_t_mobile_android.ui.theme.UserRole

@Immutable
data class RequestCodeResult(
    val sessionId: String,
    val cooldownSeconds: Int,
    val codeTtlSeconds: Int,
    val debugCode: String
)

@Immutable
data class UserProfile(
    val userId: Int,
    val phoneNumber: String,
    val name: String?,
    val createdAt: String
)

@Immutable
data class GroupContext(
    val groupId: Int,
    val role: UserRole,
    val memberCount: Int
)

@Immutable
data class UserSession(
    val user: UserProfile,
    val group: GroupContext? = null,
    val isNewUser: Boolean = false
) {
    val activeRole: UserRole
        get() = group?.role ?: UserRole.CLIENT

    val activeGroupId: Int?
        get() = group?.groupId

    val needsOnboarding: Boolean
        get() = isNewUser || user.name.isNullOrBlank()
}