package com.example.ishitr_t_mobile_android.data.network.api

import com.example.ishitr_t_mobile_android.data.network.dto.AddMemberRequest
import com.example.ishitr_t_mobile_android.data.network.dto.CreateGroupRequest
import com.example.ishitr_t_mobile_android.data.network.dto.GroupResponse
import com.example.ishitr_t_mobile_android.data.network.dto.SetLimitRequest
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

interface GroupService {

    @GET("api/v1/groups/current")
    suspend fun getCurrentGroup(): GroupResponse

    @POST("api/v1/groups")
    suspend fun createGroup(@Body request: CreateGroupRequest): GroupResponse

    @POST("api/v1/groups/{groupId}/members")
    suspend fun addMember(
        @Path("groupId") groupId: String,
        @Body request: AddMemberRequest
    ): GroupResponse

    @PUT("api/v1/groups/{groupId}/members/{memberId}/limit")
    suspend fun setLimit(
        @Path("groupId") groupId: String,
        @Path("memberId") memberId: String,
        @Body request: SetLimitRequest
    ): GroupResponse

    @DELETE("api/v1/groups/{groupId}/members/{memberId}")
    suspend fun removeMember(
        @Path("groupId") groupId: String,
        @Path("memberId") memberId: String
    ): GroupResponse

    @DELETE("api/v1/groups/{groupId}")
    suspend fun deleteGroup(@Path("groupId") groupId: String)
}