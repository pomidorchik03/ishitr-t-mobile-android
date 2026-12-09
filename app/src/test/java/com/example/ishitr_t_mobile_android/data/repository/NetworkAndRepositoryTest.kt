package com.example.ishitr_t_mobile_android.data.repository

import com.example.ishitr_t_mobile_android.data.model.LimitStatus
import com.example.ishitr_t_mobile_android.data.model.LimitChange
import com.example.ishitr_t_mobile_android.data.model.ResourceType
import com.example.ishitr_t_mobile_android.data.network.NetworkError
import com.example.ishitr_t_mobile_android.data.network.NetworkResult
import com.example.ishitr_t_mobile_android.data.network.api.GroupService
import com.example.ishitr_t_mobile_android.data.network.api.StatsService
import com.example.ishitr_t_mobile_android.data.network.dto.AddMemberRequest
import com.example.ishitr_t_mobile_android.data.network.dto.BatchUpdateLimitsRequest
import com.example.ishitr_t_mobile_android.data.network.dto.BatchUpdateLimitsResponse
import com.example.ishitr_t_mobile_android.data.network.dto.ContactsResponse
import com.example.ishitr_t_mobile_android.data.network.dto.CreateGroupRequest
import com.example.ishitr_t_mobile_android.data.network.dto.ErrorCodes
import com.example.ishitr_t_mobile_android.data.network.dto.ForecastResponse
import com.example.ishitr_t_mobile_android.data.network.dto.GroupDetailResponse
import com.example.ishitr_t_mobile_android.data.network.dto.GroupLimitsResponse
import com.example.ishitr_t_mobile_android.data.network.dto.GroupMemberDetailDto
import com.example.ishitr_t_mobile_android.data.network.dto.HistoryResponse
import com.example.ishitr_t_mobile_android.data.network.dto.MemberLimitResultDto
import com.example.ishitr_t_mobile_android.data.network.dto.OwnershipTransferInfoDto
import com.example.ishitr_t_mobile_android.data.network.dto.OwnershipTransferResponse
import com.example.ishitr_t_mobile_android.data.network.dto.PackageInfoDto
import com.example.ishitr_t_mobile_android.data.network.dto.PendingOwnershipTransfersResponse
import com.example.ishitr_t_mobile_android.data.network.dto.SetLimitRequest
import com.example.ishitr_t_mobile_android.data.network.dto.TransferOwnershipRequest
import com.example.ishitr_t_mobile_android.data.network.dto.UserLimitDetailDto
import com.example.ishitr_t_mobile_android.data.network.dto.UserLimitResponse
import com.example.ishitr_t_mobile_android.data.network.dto.UserSearchResponse
import com.example.ishitr_t_mobile_android.data.network.safeApiCall
import com.example.ishitr_t_mobile_android.data.repository.GroupTestFixtures.FakeGroupService
import com.example.ishitr_t_mobile_android.data.repository.GroupTestFixtures.sampleGroupResponse
import com.example.ishitr_t_mobile_android.ui.theme.UserRole
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.net.SocketTimeoutException
import com.example.ishitr_t_mobile_android.data.network.dto.HistoryItemDto
import com.example.ishitr_t_mobile_android.data.network.dto.MemberShareDto
import com.example.ishitr_t_mobile_android.data.network.dto.StatsResponse
import com.example.ishitr_t_mobile_android.ui.stats.StatsMetricType
import com.example.ishitr_t_mobile_android.ui.stats.StatsPeriod

internal object GroupTestFixtures {
    fun sampleGroupResponse(): GroupDetailResponse = GroupDetailResponse(
        groupId = 7,
        name = "Семья",
        ownerId = 1,
        status = "ACTIVE",
        createdAt = "2026-11-10T09:00:00Z",
        memberCount = 2,
        members = listOf(
            GroupMemberDetailDto(
                userId = 1,
                phoneNumber = "+79991112233",
                name = "Мама",
                role = "OWNER",
                status = "ACTIVE",
                joinedAt = "2026-11-10T09:00:00Z",
                limits = listOf(
                    UserLimitDetailDto("TRAFFIC", 30.0, 11.2, "NOT_SET"),
                    UserLimitDetailDto("MINUTES", 600.0, 198.0, "NOT_SET")
                )
            ),
            GroupMemberDetailDto(
                userId = 2,
                phoneNumber = "+79994445566",
                name = "Папа",
                role = "MEMBER",
                status = "ACTIVE",
                joinedAt = "2026-11-10T09:05:00Z",
                limits = listOf(
                    UserLimitDetailDto("TRAFFIC", 10.0, 8.2, "ACTIVE"),
                    UserLimitDetailDto("MINUTES", 200.0, 74.0, "ACTIVE")
                )
            )
        ),
        tariffPackage = PackageInfoDto(
            packageId = 3,
            name = "Семейный",
            totalTrafficGb = 30.0,
            totalMinutes = 600,
            periodStart = "2026-11-01T00:00:00Z",
            periodEnd = "2026-11-30T23:59:59Z"
        )
    )

    open class FakeGroupService(
        private val groupResponse: GroupDetailResponse
    ) : GroupService {
        override suspend fun getMyGroup(): GroupDetailResponse = groupResponse
        override suspend fun createGroup(request: CreateGroupRequest): GroupDetailResponse = groupResponse
        override suspend fun getContacts(): ContactsResponse = ContactsResponse()
        override suspend fun searchUsers(phone: String): UserSearchResponse = UserSearchResponse()
        override suspend fun addMember(groupId: Int, request: AddMemberRequest): GroupDetailResponse = groupResponse
        override suspend fun getGroupLimits(groupId: Int): GroupLimitsResponse = GroupLimitsResponse(groupId)
        override suspend fun setMemberLimit(groupId: Int, userId: Int, request: SetLimitRequest): UserLimitResponse =
            UserLimitResponse(userId, groupId, request.resourceType, request.limitValue, 0.0, "ACTIVE", 1.5, 30.0)
        override suspend fun batchUpdateLimits(groupId: Int, request: BatchUpdateLimitsRequest): BatchUpdateLimitsResponse =
            BatchUpdateLimitsResponse(groupId = groupId)
        override suspend fun excludeMember(groupId: Int, userId: Int): Response<Unit> = Response.success(null)
        override suspend fun leaveGroup(groupId: Int): Response<Unit> = Response.success(null)
        override suspend fun disbandGroup(groupId: Int): Response<Unit> = Response.success(null)
        override suspend fun initiateOwnershipTransfer(groupId: Int, request: TransferOwnershipRequest): OwnershipTransferResponse =
            OwnershipTransferResponse(
                groupId = groupId,
                transfer = OwnershipTransferInfoDto(1, groupId, 1, request.newOwnerId, "PENDING", "", "")
            )
        override suspend fun acceptOwnershipTransfer(groupId: Int, transferId: Int): OwnershipTransferResponse =
            OwnershipTransferResponse(
                groupId = groupId,
                transfer = OwnershipTransferInfoDto(transferId, groupId, 1, 2, "ACCEPTED", "", "")
            )
        override suspend fun declineOwnershipTransfer(groupId: Int, transferId: Int): Response<Unit> = Response.success(null)
        override suspend fun cancelOwnershipTransfer(groupId: Int, transferId: Int): Response<Unit> = Response.success(null)
        override suspend fun getPendingOwnershipTransfers(groupId: Int): PendingOwnershipTransfersResponse =
            PendingOwnershipTransfersResponse(groupId)
    }
}

class NetworkAndRepositoriesTest {

    private fun httpError(code: Int, bodyJson: String = """{"message":"error"}"""): HttpException {
        val body = bodyJson.toResponseBody("application/json".toMediaType())
        return HttpException(Response.error<Any>(code, body))
    }

    @Test
    fun safeApiCall_mapsTimeoutUnauthorizedAndServerError() = runBlocking {
        val timeout = safeApiCall<Unit> { throw SocketTimeoutException("timeout") }
        assertTrue(timeout is NetworkResult.Error && timeout.error is NetworkError.Timeout)

        val unauth = safeApiCall<Unit> { throw httpError(401) }
        assertTrue(unauth is NetworkResult.Error && unauth.error is NetworkError.Unauthorized)

        val server = safeApiCall<Unit> { throw httpError(502) }
        assertTrue(server is NetworkResult.Error && server.error == NetworkError.ServerError(502))
    }

    @Test
    fun groupRepository_mapsMembersLimitsAndRoles() = runBlocking {
        val repo = GroupRepository(FakeGroupService(sampleGroupResponse()))
        repo.startSession(userId = 1)
        val result = repo.refresh()
        assertEquals((result as? NetworkResult.Success)?.data, repo.group.value)

        assertTrue(result is NetworkResult.Success)
        val group = (result as NetworkResult.Success).data!!
        assertEquals(7, group.groupId)
        assertEquals(2, group.members.size)
        assertEquals("Мама", group.members.first().name)
        assertEquals(UserRole.OWNER, group.roleForUser(1))
        assertEquals(UserRole.CLIENT, group.roleForUser(2))
        assertEquals(UserRole.CLIENT, group.roleForUser(null))
        assertEquals(LimitStatus.NOT_SET, group.members[0].trafficLimit?.status)
        assertEquals(LimitStatus.ACTIVE, group.members[1].trafficLimit?.status)
        assertEquals(19.4, group.totalTrafficUsedGb, 0.01)
    }

    @Test
    fun groupRepository_returnsNullWhenGroupNotFound() = runBlocking {
        val fakeService = object : FakeGroupService(sampleGroupResponse()) {
            override suspend fun getMyGroup(): GroupDetailResponse {
                throw httpError(
                    code = 404,
                    bodyJson = """{"error_code":"GROUP_NOT_FOUND","message":"No active group"}"""
                )
            }
        }

        val repo = GroupRepository(fakeService)
        repo.startSession(userId = 1)
        val result = repo.refresh()

        assertTrue(result is NetworkResult.Success)
        assertNull((result as NetworkResult.Success).data)
    }

    @Test
    fun groupRepository_keepsRejectionCodeAndDoesNotAssumeMissingResultApplied() = runBlocking {
        val fakeService = object : FakeGroupService(sampleGroupResponse()) {
            override suspend fun batchUpdateLimits(
                groupId: Int,
                request: BatchUpdateLimitsRequest
            ): BatchUpdateLimitsResponse = BatchUpdateLimitsResponse(
                groupId = groupId,
                results = listOf(
                    MemberLimitResultDto(
                        userId = 2,
                        resourceType = "TRAFFIC",
                        status = "REJECTED",
                        errorCode = ErrorCodes.INVALID_LIMIT_VALUE
                    )
                )
            )
        }

        val repo = GroupRepository(fakeService)
        repo.startSession(userId = 1)
        val result = repo.updateMemberLimits(
            groupId = 7,
            userId = 2,
            trafficLimitGb = 0.5,
            minutesLimit = 200
        )

        val changes = (result as NetworkResult.Success).data
        val rejection = changes[ResourceType.TRAFFIC] as LimitChange.Rejected
        assertEquals(ErrorCodes.INVALID_LIMIT_VALUE, rejection.errorCode)
        assertEquals(LimitChange.Unconfirmed, changes[ResourceType.MINUTES])
        repo.clearSession()
    }

    @Test
    fun statsRepository_mapsSharesForecastAndHistory() = runBlocking {
        val fakeStatsService = object : StatsService {
            override suspend fun getStats(metric: String, period: String, month: String?) = StatsResponse(
                metric = metric,
                period = period,
                shares = listOf(
                    MemberShareDto("mom", "Мама", 33, 9.9, 0.45)
                )
            )
            override suspend fun getForecast(metric: String) = ForecastResponse(
                title = "Прогноз",
                subtitle = "Хватит надолго"
            )
            override suspend fun getHistory(metric: String, period: String) = HistoryResponse(
                items = listOf(HistoryItemDto("5 октября", 3.9, "Мама 2.1 ГБ · Папа 1.8 ГБ"))
            )
        }

        val repo = StatsRepository(fakeStatsService)
        val result = repo.loadDataset(
            userRole = UserRole.OWNER,
            metric = StatsMetricType.GIGABYTES,
            period = StatsPeriod.MONTH,
            month = "Сентябрь"
        )

        assertTrue(result is NetworkResult.Success)
        val dataset = (result as NetworkResult.Success).data
        assertEquals(1, dataset.shares.size)
        assertEquals("9.9 ГБ", dataset.shares.first().formattedValue)
        assertEquals("Прогноз", dataset.forecastTitle)
    }

    @Test
    fun groupRepository_addMemberUsesResponseWithoutExtraGetMyGroup() = runBlocking {
        var getMyGroupCalls = 0
        val groupResponse = sampleGroupResponse()
        val service = object : FakeGroupService(groupResponse) {
            override suspend fun getMyGroup(): GroupDetailResponse {
                getMyGroupCalls++
                return groupResponse
            }
        }

        val repo = GroupRepository(service)
        repo.startSession(userId = 1)
        repo.refresh()
        val callsBeforeAddingMember = getMyGroupCalls
        val result = repo.addMemberByUserId(groupId = 7, userId = 2)

        assertTrue(result is NetworkResult.Success)
        assertEquals(2, (result as NetworkResult.Success).data?.memberCount)
        assertEquals(callsBeforeAddingMember, getMyGroupCalls)
    }

    @Test
    fun createGroupRequest_serializesWithoutOwnerId() {
        val json = Json.encodeToString(
            CreateGroupRequest.serializer(),
            CreateGroupRequest(name = "Семья", memberIds = listOf(101, 102))
        )

        assertTrue(json.contains("\"member_ids\""))
        assertFalse(json.contains("owner_id"))
    }
}
