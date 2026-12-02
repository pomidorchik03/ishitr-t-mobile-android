package com.example.ishitr_t_mobile_android.data.repository

import com.example.ishitr_t_mobile_android.data.network.NetworkError
import com.example.ishitr_t_mobile_android.data.network.NetworkResult
import com.example.ishitr_t_mobile_android.data.network.api.GroupService
import com.example.ishitr_t_mobile_android.data.network.api.StatsService
import com.example.ishitr_t_mobile_android.data.network.dto.AddMemberRequest
import com.example.ishitr_t_mobile_android.data.network.dto.CreateGroupRequest
import com.example.ishitr_t_mobile_android.data.network.dto.ForecastResponse
import com.example.ishitr_t_mobile_android.data.network.dto.GroupMemberDto
import com.example.ishitr_t_mobile_android.data.network.dto.GroupResponse
import com.example.ishitr_t_mobile_android.data.network.dto.HistoryItemDto
import com.example.ishitr_t_mobile_android.data.network.dto.HistoryResponse
import com.example.ishitr_t_mobile_android.data.network.dto.MemberShareDto
import com.example.ishitr_t_mobile_android.data.network.dto.SetLimitRequest
import com.example.ishitr_t_mobile_android.data.network.dto.StatsResponse
import com.example.ishitr_t_mobile_android.data.network.safeApiCall
import com.example.ishitr_t_mobile_android.ui.stats.StatsMetricType
import com.example.ishitr_t_mobile_android.ui.stats.StatsPeriod
import com.example.ishitr_t_mobile_android.ui.theme.UserRole
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.net.SocketTimeoutException

class NetworkAndRepositoriesTest {

    private fun httpError(code: Int): HttpException {
        val body = """{"message":"error"}""".toResponseBody("application/json".toMediaType())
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
    fun groupRepository_mapsMembersAndPreservesRole() = runBlocking {
        val fakeService = object : GroupService {
            override suspend fun getCurrentGroup(): GroupResponse = GroupResponse(
                id = "group_1",
                name = "Семья",
                maxMembers = 4,
                members = listOf(
                    GroupMemberDto("mom", "Мама", "+79991112233", "OWNER", gbUsed = 11.2, minutesUsed = 198),
                    GroupMemberDto("dad", "Папа", "+79994445566", "MEMBER", gbLimit = 10.0, gbUsed = 8.2, minutesLimit = 200, minutesUsed = 74)
                )
            )
            override suspend fun createGroup(request: CreateGroupRequest): GroupResponse = getCurrentGroup()
            override suspend fun addMember(groupId: String, request: AddMemberRequest): GroupResponse = getCurrentGroup()
            override suspend fun setLimit(groupId: String, memberId: String, request: SetLimitRequest): GroupResponse = getCurrentGroup()
            override suspend fun removeMember(groupId: String, memberId: String): GroupResponse = getCurrentGroup()
            override suspend fun deleteGroup(groupId: String) = Unit
        }

        val repo = GroupRepository(fakeService)
        val result = repo.getCurrentGroup(UserRole.CLIENT)

        assertTrue(result is NetworkResult.Success)
        val state = (result as NetworkResult.Success).data
        assertEquals(UserRole.CLIENT, state.userRole)
        assertEquals(2, state.members.size)
        assertEquals("Мама", state.members.first().name)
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
}