package com.example.ishitr_t_mobile_android.data.network.api

import com.example.ishitr_t_mobile_android.data.network.dto.UpdateUserRequest
import com.example.ishitr_t_mobile_android.data.network.dto.UserProfileResponse
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH

interface UserService {

    @GET("api/v1/users/me")
    suspend fun getMe(): UserProfileResponse

    @PATCH("api/v1/users/me")
    suspend fun updateMe(@Body request: UpdateUserRequest): UserProfileResponse
}