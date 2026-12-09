package com.example.ishitr_t_mobile_android.data.network.api

import com.example.ishitr_t_mobile_android.data.network.dto.AddMemberRequest
import com.example.ishitr_t_mobile_android.data.network.dto.BatchUpdateLimitsRequest
import com.example.ishitr_t_mobile_android.data.network.dto.BatchUpdateLimitsResponse
import com.example.ishitr_t_mobile_android.data.network.dto.ContactsResponse
import com.example.ishitr_t_mobile_android.data.network.dto.CreateGroupRequest
import com.example.ishitr_t_mobile_android.data.network.dto.GroupDetailResponse
import com.example.ishitr_t_mobile_android.data.network.dto.GroupLimitsResponse
import com.example.ishitr_t_mobile_android.data.network.dto.OwnershipTransferResponse
import com.example.ishitr_t_mobile_android.data.network.dto.PendingOwnershipTransfersResponse
import com.example.ishitr_t_mobile_android.data.network.dto.SetLimitRequest
import com.example.ishitr_t_mobile_android.data.network.dto.TransferOwnershipRequest
import com.example.ishitr_t_mobile_android.data.network.dto.UserLimitResponse
import com.example.ishitr_t_mobile_android.data.network.dto.UserSearchResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface GroupService {

    @GET("api/v1/groups/me")
    suspend fun getMyGroup(): GroupDetailResponse

    @POST("api/v1/groups")
    suspend fun createGroup(@Body request: CreateGroupRequest): GroupDetailResponse

    @GET("api/v1/contacts")
    suspend fun getContacts(): ContactsResponse

    @GET("api/v1/users/search")
    suspend fun searchUsers(@Query("phone") phone: String): UserSearchResponse

    @POST("api/v1/groups/{group_id}/members")
    suspend fun addMember(
        @Path("group_id") groupId: Int,
        @Body request: AddMemberRequest
    ): GroupDetailResponse

    @GET("api/v1/groups/{group_id}/limits")
    suspend fun getGroupLimits(
        @Path("group_id") groupId: Int
    ): GroupLimitsResponse

    @PUT("api/v1/groups/{group_id}/members/{user_id}/limits")
    suspend fun setMemberLimit(
        @Path("group_id") groupId: Int,
        @Path("user_id") userId: Int,
        @Body request: SetLimitRequest
    ): UserLimitResponse

    @PUT("api/v1/groups/{group_id}/limits")
    suspend fun batchUpdateLimits(
        @Path("group_id") groupId: Int,
        @Body request: BatchUpdateLimitsRequest
    ): BatchUpdateLimitsResponse

    @POST("api/v1/groups/{group_id}/members/{user_id}/exclude")
    suspend fun excludeMember(
        @Path("group_id") groupId: Int,
        @Path("user_id") userId: Int
    ): Response<Unit>

    @POST("api/v1/groups/{group_id}/leave")
    suspend fun leaveGroup(
        @Path("group_id") groupId: Int
    ): Response<Unit>

    @POST("api/v1/groups/{group_id}/disband")
    suspend fun disbandGroup(
        @Path("group_id") groupId: Int
    ): Response<Unit>

    @POST("api/v1/groups/{group_id}/transfer-ownership")
    suspend fun initiateOwnershipTransfer(
        @Path("group_id") groupId: Int,
        @Body request: TransferOwnershipRequest
    ): OwnershipTransferResponse

    @POST("api/v1/groups/{group_id}/transfer-ownership/{transfer_id}/accept")
    suspend fun acceptOwnershipTransfer(
        @Path("group_id") groupId: Int,
        @Path("transfer_id") transferId: Int
    ): OwnershipTransferResponse

    @POST("api/v1/groups/{group_id}/transfer-ownership/{transfer_id}/decline")
    suspend fun declineOwnershipTransfer(
        @Path("group_id") groupId: Int,
        @Path("transfer_id") transferId: Int
    ): Response<Unit>

    @DELETE("api/v1/groups/{group_id}/transfer-ownership/{transfer_id}")
    suspend fun cancelOwnershipTransfer(
        @Path("group_id") groupId: Int,
        @Path("transfer_id") transferId: Int
    ): Response<Unit>

    @GET("api/v1/groups/{group_id}/transfer-ownership/pending")
    suspend fun getPendingOwnershipTransfers(
        @Path("group_id") groupId: Int
    ): PendingOwnershipTransfersResponse
}