package com.example.ishitr_t_mobile_android.data.repository

import com.example.ishitr_t_mobile_android.data.network.NetworkResult
import com.example.ishitr_t_mobile_android.data.network.api.GroupService
import com.example.ishitr_t_mobile_android.data.network.dto.AddMemberRequest
import com.example.ishitr_t_mobile_android.data.network.dto.CreateGroupRequest
import com.example.ishitr_t_mobile_android.data.network.dto.GroupMemberDto
import com.example.ishitr_t_mobile_android.data.network.dto.GroupResponse
import com.example.ishitr_t_mobile_android.data.network.dto.SetLimitRequest
import com.example.ishitr_t_mobile_android.data.network.safeApiCall
import com.example.ishitr_t_mobile_android.ui.family.FamilyGroupUiState
import com.example.ishitr_t_mobile_android.ui.family.FamilyMemberRole
import com.example.ishitr_t_mobile_android.ui.family.FamilyMemberUiModel
import com.example.ishitr_t_mobile_android.ui.main.MemberAvatarColor
import com.example.ishitr_t_mobile_android.ui.main.MetricAccentType
import com.example.ishitr_t_mobile_android.ui.theme.UserRole
import java.util.Locale

class GroupRepository(
    private val groupService: GroupService
) {
    suspend fun getCurrentGroup(viewerRole: UserRole): NetworkResult<FamilyGroupUiState> {
        return mapGroupResponse(viewerRole) { groupService.getCurrentGroup() }
    }

    suspend fun createGroup(
        name: String,
        tariffId: String,
        viewerRole: UserRole
    ): NetworkResult<FamilyGroupUiState> {
        return mapGroupResponse(viewerRole) {
            groupService.createGroup(CreateGroupRequest(name = name, tariffId = tariffId))
        }
    }

    suspend fun addMember(
        groupId: String,
        phone: String,
        name: String,
        viewerRole: UserRole
    ): NetworkResult<FamilyGroupUiState> {
        return mapGroupResponse(viewerRole) {
            groupService.addMember(
                groupId = groupId,
                request = AddMemberRequest(phone = phone, name = name)
            )
        }
    }

    suspend fun setLimit(
        groupId: String,
        memberId: String,
        gbLimit: Double?,
        minutesLimit: Int?,
        viewerRole: UserRole
    ): NetworkResult<FamilyGroupUiState> {
        return mapGroupResponse(viewerRole) {
            groupService.setLimit(
                groupId = groupId,
                memberId = memberId,
                request = SetLimitRequest(gbLimit = gbLimit, minutesLimit = minutesLimit)
            )
        }
    }

    suspend fun removeMember(
        groupId: String,
        memberId: String,
        viewerRole: UserRole
    ): NetworkResult<FamilyGroupUiState> {
        return mapGroupResponse(viewerRole) {
            groupService.removeMember(groupId = groupId, memberId = memberId)
        }
    }

    suspend fun deleteGroup(groupId: String): NetworkResult<Unit> {
        return safeApiCall { groupService.deleteGroup(groupId = groupId) }
    }

    private suspend fun mapGroupResponse(
        viewerRole: UserRole,
        call: suspend () -> GroupResponse
    ): NetworkResult<FamilyGroupUiState> {
        return when (val result = safeApiCall(call)) {
            is NetworkResult.Success -> {
                val dto = result.data
                val mappedMembers = dto.members.mapIndexed { index, memberDto ->
                    memberDto.toUiModel(index = index)
                }
                NetworkResult.Success(
                    FamilyGroupUiState(
                        groupId = dto.id,
                        userRole = viewerRole,
                        maxMembers = dto.maxMembers,
                        members = mappedMembers
                    )
                )
            }
            is NetworkResult.Error -> result
        }
    }

    private fun GroupMemberDto.toUiModel(index: Int): FamilyMemberUiModel {
        val memberRole = if (role.equals("OWNER", ignoreCase = true)) {
            FamilyMemberRole.OWNER
        } else {
            FamilyMemberRole.MEMBER
        }
        val avatarPalette = listOf(
            MemberAvatarColor.RED,
            MemberAvatarColor.GREEN,
            MemberAvatarColor.YELLOW,
            MemberAvatarColor.ORANGE
        )
        val initials = name.trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank { "?" }

        val limitText = if (gbLimit != null) {
            val sharePercent = ((gbLimit / 30.0) * 100).toInt()
            "Лимит: ${gbLimit.toInt()} ГБ ($sharePercent%)"
        } else {
            "Лимит: без ограничений"
        }

        val usageRatio = if (gbLimit != null && gbLimit > 0.0) gbUsed / gbLimit else 0.0
        val usageText = if (gbLimit != null && gbLimit > 0) {
            val usedPercent = ((gbUsed / gbLimit) * 100).toInt()
            "Использовано ${String.format(Locale.US, "%.1f", gbUsed)} ГБ ($usedPercent%)"
        } else {
            "Использовано: ${String.format(Locale.US, "%.1f", gbUsed)} ГБ"
        }
        val accent = when {
            isBlocked || (gbLimit != null && gbUsed >= gbLimit) -> MetricAccentType.TERTIARY_CORAL
            gbLimit != null && gbUsed / gbLimit >= 0.8 -> MetricAccentType.PRIMARY_YELLOW
            else -> MetricAccentType.SECONDARY_MINT
        }

        return FamilyMemberUiModel(
            id = id,
            initials = initials,
            avatarColor = avatarPalette[index % avatarPalette.size],
            name = name,
            role = memberRole,
            limitText = limitText,
            usageText = usageText,
            usageAccent = accent,
            isBlocked = isBlocked,
            isCurrentUserForClientRole = !memberRole.isOwner && id == "dad"
        )
    }

    private fun formatCleanGb(value: Double): String {
        return if (value % 1.0 == 0.0) {
            "${value.toInt()} ГБ"
        } else {
            String.format(Locale.US, "%.1f ГБ", value)
        }
    }

    private fun formatUsageGb(value: Double): String {
        return String.format(Locale.US, "%.1f ГБ", value)
    }

    private companion object {
        const val TOTAL_GROUP_GB_POOL = 30.0
    }
}