package com.example.ishitr_t_mobile_android.data.repository

import com.example.ishitr_t_mobile_android.data.model.GroupContext
import com.example.ishitr_t_mobile_android.data.model.UserProfile
import com.example.ishitr_t_mobile_android.data.model.UserSession
import com.example.ishitr_t_mobile_android.data.network.NetworkResult
import com.example.ishitr_t_mobile_android.data.network.api.UserService
import com.example.ishitr_t_mobile_android.data.network.dto.GroupContextDto
import com.example.ishitr_t_mobile_android.data.network.dto.UpdateUserRequest
import com.example.ishitr_t_mobile_android.data.network.dto.UserProfileDto
import com.example.ishitr_t_mobile_android.data.network.safeApiCall
import com.example.ishitr_t_mobile_android.ui.theme.UserRole

open class UserRepository(
    private val userService: UserService
) {
    open suspend fun getMe(): NetworkResult<UserSession> {
        return when (val result = safeApiCall { userService.getMe() }) {
            is NetworkResult.Success -> NetworkResult.Success(
                UserSession(
                    user = result.data.user.toDomain(),
                    group = result.data.group?.toDomain(),
                    isNewUser = result.data.user.name.isNullOrBlank()
                )
            )
            is NetworkResult.Error -> result
        }
    }

    suspend fun updateName(name: String): NetworkResult<UserSession> {
        return when (
            val result = safeApiCall {
                userService.updateMe(UpdateUserRequest(name = name.trim()))
            }
        ) {
            is NetworkResult.Success -> NetworkResult.Success(
                UserSession(
                    user = result.data.user.toDomain(),
                    group = result.data.group?.toDomain(),
                    isNewUser = false
                )
            )
            is NetworkResult.Error -> result
        }
    }
}

internal fun UserProfileDto.toDomain(): UserProfile = UserProfile(
    userId = userId,
    phoneNumber = phoneNumber,
    name = name,
    createdAt = createdAt
)

internal fun GroupContextDto.toDomain(): GroupContext = GroupContext(
    groupId = groupId,
    role = if (role.equals("OWNER", ignoreCase = true)) UserRole.OWNER else UserRole.CLIENT,
    memberCount = memberCount
)