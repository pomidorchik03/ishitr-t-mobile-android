package com.example.ishitr_t_mobile_android.data.repository

import com.example.ishitr_t_mobile_android.data.model.LimitChange
import com.example.ishitr_t_mobile_android.data.model.ResourceType
import com.example.ishitr_t_mobile_android.data.network.NetworkError
import com.example.ishitr_t_mobile_android.data.network.dto.BatchUpdateLimitsRequest
import com.example.ishitr_t_mobile_android.data.network.dto.BatchUpdateLimitsResponse
import com.example.ishitr_t_mobile_android.data.network.dto.ContactDto
import com.example.ishitr_t_mobile_android.data.network.dto.ContactsResponse
import com.example.ishitr_t_mobile_android.data.network.dto.GroupLimitsResponse
import com.example.ishitr_t_mobile_android.data.network.dto.MemberLimitResultDto
import com.example.ishitr_t_mobile_android.data.network.dto.MemberLimitsDto
import com.example.ishitr_t_mobile_android.data.network.dto.UserLimitDetailDto
import com.example.ishitr_t_mobile_android.data.network.dto.UserSearchResponse
import com.example.ishitr_t_mobile_android.data.network.NetworkResult
import com.example.ishitr_t_mobile_android.data.network.dto.GroupDetailResponse
import com.example.ishitr_t_mobile_android.data.repository.GroupTestFixtures.FakeGroupService
import com.example.ishitr_t_mobile_android.data.repository.GroupTestFixtures.sampleGroupResponse
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.net.SocketTimeoutException

@OptIn(ExperimentalCoroutinesApi::class)
class GroupRepositoryTest {
    @Test
    fun memberKeepsRosterButOnlyOwnLimits_evenWhenLimitsEndpointFails() = runTest {
        val response = sampleGroupResponse()
        var calls = 0
        val repo = GroupRepository(object : FakeGroupService(response) {
            override suspend fun getGroupLimits(groupId: Int): GroupLimitsResponse {
                if (++calls > 1) throw SocketTimeoutException()
                return GroupLimitsResponse(groupId, response.members.map {
                    MemberLimitsDto(it.userId, it.phoneNumber, it.name, it.role,
                        listOf(UserLimitDetailDto("TRAFFIC", 9.5, 2.0, "ACTIVE")))
                })
            }
        }, StandardTestDispatcher(testScheduler))
        repo.startSession(1)
        runCurrent()
        assertTrue(requireNotNull(repo.group.value).members.all { it.limits.isNotEmpty() })
        assertEquals(0, calls)
        repo.startSession(2)
        runCurrent()
        val members = requireNotNull(repo.group.value).members
        assertEquals(listOf(1, 2), members.map { it.userId })
        assertTrue(members.first().limits.isEmpty())
        assertEquals(9.5, members.last().trafficLimit?.limitValue)
        repo.refresh()
        assertTrue(requireNotNull(repo.group.value).members.first().limits.isEmpty())
        assertEquals(10.0, repo.group.value?.members?.last()?.trafficLimit?.limitValue)
        repo.clearSession()
    }

    @Test
    fun memberLimits401PropagatesUnauthorizedWithTrace() = runTest {
        val repo = GroupRepository(object : FakeGroupService(sampleGroupResponse()) {
            override suspend fun getGroupLimits(groupId: Int): GroupLimitsResponse {
                val body = """{"error_code":"TOKEN_EXPIRED","trace_id":"limits-401"}"""
                throw HttpException(Response.error<Unit>(401, body.toResponseBody()))
            }
        }, StandardTestDispatcher(testScheduler))
        try {
            repo.startSession(2)
            runCurrent()

            assertEquals(
                NetworkError.Unauthorized(traceId = "limits-401", errorCode = "TOKEN_EXPIRED"),
                repo.state.value.error
            )
            assertNull(repo.group.value)
        } finally {
            repo.clearSession()
        }
    }

    @Test
    fun partialWriteSurvivesRefreshFailure() = runTest {
        val response = sampleGroupResponse()
        var reads = 0
        val repo = GroupRepository(object : FakeGroupService(response) {
            override suspend fun getMyGroup(): GroupDetailResponse {
                if (++reads > 1) throw SocketTimeoutException()
                return response
            }
            override suspend fun batchUpdateLimits(groupId: Int, request: BatchUpdateLimitsRequest) =
                BatchUpdateLimitsResponse(groupId, listOf(
                    MemberLimitResultDto(2, "MINUTES", "REJECTED", "INVALID_LIMIT_VALUE"),
                    MemberLimitResultDto(2, "TRAFFIC", "APPLIED", limit = UserLimitDetailDto("TRAFFIC", 5.5, 8.2, "BLOCKED"))
                ))
        }, StandardTestDispatcher(testScheduler))
        repo.startSession(1)
        runCurrent()
        val result = repo.updateMemberLimits(7, 2, 5.5, 1) as NetworkResult.Success
        assertEquals(LimitChange.Applied, result.data[ResourceType.TRAFFIC])
        assertTrue(result.data[ResourceType.MINUTES] is LimitChange.Rejected)
        assertEquals(NetworkError.Timeout, repo.state.value.error)
        val member = requireNotNull(repo.group.value).members.last()
        assertEquals(5.5, member.trafficLimit?.limitValue)
        assertTrue(member.trafficLimit?.isBlocked == true)
        assertEquals(200.0, member.minutesLimit?.limitValue)
        repo.clearSession()
    }

    @Test
    fun contactsRequireLocalMatch_manualSearchUsesNationalDigitCount() = runTest {
        var contactCalls = 0
        var phones = emptySet<String>()
        val queries = mutableListOf<String>()
        val repo = GroupRepository(object : FakeGroupService(sampleGroupResponse()) {
            override suspend fun getContacts(): ContactsResponse {
                contactCalls++
                return ContactsResponse(listOf(
                    ContactDto(1, "+79991112233", null), ContactDto(3, "+79001112233", null),
                    ContactDto(4, "+79001112234", null), ContactDto(3, "+79001112233", null)
                ))
            }
            override suspend fun searchUsers(phone: String): UserSearchResponse {
                queries += phone
                return UserSearchResponse()
            }
        }, StandardTestDispatcher(testScheduler), readPhones = { phones })
        repo.startSession(1)
        runCurrent()
        assertTrue((repo.getContacts() as NetworkResult.Success).data.isEmpty())
        assertEquals(0, contactCalls)
        phones = setOf("+79991112233", requireNotNull(invitationPhone("8 (900) 111-22-33")))
        assertEquals(listOf(3), (repo.getContacts() as NetworkResult.Success).data.map { it.userId })
        listOf("+7 900", "+7 900 1", "8 900", "9002").forEach { repo.searchUsersByPhone(it) }
        assertEquals(listOf("+79001", "+79002"), queries)
        repo.clearSession()
    }
}
