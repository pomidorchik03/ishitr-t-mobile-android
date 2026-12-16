package com.example.ishitr_t_mobile_android.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ishitr_t_mobile_android.data.model.GroupContext
import com.example.ishitr_t_mobile_android.data.model.UserProfile
import com.example.ishitr_t_mobile_android.data.model.UserSession
import com.example.ishitr_t_mobile_android.data.network.api.StatsService
import com.example.ishitr_t_mobile_android.data.network.dto.ForecastResponse
import com.example.ishitr_t_mobile_android.data.network.dto.GroupDetailResponse
import com.example.ishitr_t_mobile_android.data.network.dto.HistoryResponse
import com.example.ishitr_t_mobile_android.data.network.dto.PeriodListResponse
import com.example.ishitr_t_mobile_android.data.network.dto.StatisticsResponse
import com.example.ishitr_t_mobile_android.data.repository.GroupRepository
import com.example.ishitr_t_mobile_android.data.repository.GroupTestFixtures.FakeGroupService
import com.example.ishitr_t_mobile_android.data.repository.GroupTestFixtures.sampleGroupResponse
import com.example.ishitr_t_mobile_android.data.repository.StatsRepository
import com.example.ishitr_t_mobile_android.ui.family.FamilyGroupViewModel
import com.example.ishitr_t_mobile_android.ui.history.HistoryViewModel
import com.example.ishitr_t_mobile_android.ui.main.MainViewModel
import com.example.ishitr_t_mobile_android.ui.theme.UserRole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.net.SocketTimeoutException

@OptIn(ExperimentalCoroutinesApi::class)
class UserRoleRegressionTest {
    private val group = sampleGroupResponse()
    private val dispatcher = StandardTestDispatcher()
    private val viewModels = mutableListOf<ViewModel>()
    private var groupCalls = 0
    private var groupResponse = group
    private val groupRepository = GroupRepository(object : FakeGroupService(group) {
        override suspend fun getMyGroup(): GroupDetailResponse {
            groupCalls++
            return groupResponse
        }
    }, dispatcher)
    private val statsRepository = StatsRepository(FakeStatsService)
    private val sessionWithoutGroup = UserSession(
        user = UserProfile(userId = group.ownerId, phoneNumber = "+79990000001", name = "Анна", createdAt = "2026-11-01"),
        group = null
    )
    private val ownerSession = sessionWithoutGroup.copy(
        group = GroupContext(groupId = group.groupId, role = UserRole.OWNER, memberCount = group.memberCount)
    )

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() {
        viewModels.forEach { it.viewModelScope.cancel() }
        groupRepository.clearSession()
        dispatcher.scheduler.runCurrent()
        Dispatchers.resetMain()
    }

    private fun <T : ViewModel> T.track(): T = apply { viewModels.add(this) }

    @Test
    fun loginWithGroupWithSparseUsage_showsRosterAndSharedBalances() = runTest {
        groupResponse = kotlinx.serialization.json.Json.decodeFromString<GroupDetailResponse>("""
            {"group_id":7,"owner_id":1,"status":"ACTIVE","created_at":"2026-09-01T09:00:00Z","member_count":2,
             "package":{"package_id":1,"name":"Тест","total_traffic_gb":30.0,"total_minutes":600,"period_start":"2026-09-01T00:00:00Z","period_end":"2026-09-30T23:59:59Z"},
             "members":[{"user_id":1,"phone_number":"test-1","name":null,"role":"OWNER","status":"ACTIVE",
               "joined_at":"2026-09-01T09:00:00Z","limits":[{"resource_type":"TRAFFIC","limit_value":0.0,"used_value":0.0,"status":"NOT_SET"}]},
               {"user_id":2,"phone_number":"test-2","name":"Тест","role":"MEMBER","status":"ACTIVE",
               "joined_at":"2026-09-01T09:00:00Z","limits":[{"resource_type":"MINUTES","limit_value":150.0,"used_value":0.0,"status":"ACTIVE"}]}]}
        """.trimIndent())
        groupRepository.startSession(ownerSession.user.userId)
        val main = MainViewModel(groupRepository).track().also { it.bindSession(ownerSession) }
        val family = FamilyGroupViewModel(groupRepository).track()
        runCurrent()
        val state = main.uiState.value
        assertEquals(false, state.isLoading)
        assertNull(state.errorMessage)
        assertEquals(true, state.hasActiveGroup)
        assertEquals(2, state.familyGroup?.membersCount)
        assertEquals("30", state.trafficMetric?.mainValue)
        assertEquals("600", state.minutesMetric?.mainValue)
        assertEquals(listOf(1, 2), family.uiState.value.members.map { it.userId })
        assertEquals(true, family.uiState.value.members.last().limitText.contains("150 мин"))
    }

    @Test
    fun sessionWithoutGroup_hasClientRole() {
        assertEquals(UserRole.CLIENT, sessionWithoutGroup.activeRole)
    }

    @Test
    fun allScreens_observeSharedGroup_andDoNotReloadOnRecreation() = runTest {
        groupRepository.startSession(group.ownerId)
        runCurrent()
        assertEquals(1, groupCalls)

        val main = MainViewModel(groupRepository).track().also { it.bindSession(sessionWithoutGroup) }
        val family = FamilyGroupViewModel(groupRepository).track()
        val history = HistoryViewModel(statsRepository, groupRepository).track()
        val reopenedHistory = HistoryViewModel(statsRepository, groupRepository).track()
        runCurrent()
        assertEquals(1, groupCalls)
        assertEquals(2, FakeStatsService.historyCalls)
        fun assertRoles(role: UserRole) {
            assertEquals(role, main.uiState.value.userRole)
            assertEquals(role, family.uiState.value.userRole)
            assertEquals(role, history.uiState.value.userRole)
            assertEquals(role, reopenedHistory.uiState.value.userRole)
        }
        assertRoles(UserRole.OWNER)

        groupResponse = group.copy(name = "Новое название", ownerId = 2)
        groupRepository.refresh()
        runCurrent()
        assertEquals(2, groupCalls)
        assertRoles(UserRole.CLIENT)
        assertEquals("Новое название", main.uiState.value.familyGroup?.title)
        assertEquals("Новое название", family.uiState.value.groupName)
        assertEquals("Новое название", history.uiState.value.groupName)

        groupRepository.clearSession()
        main.bindSession(ownerSession) // Даже если Compose ещё передаёт старый профиль.
        runCurrent()
        assertRoles(UserRole.CLIENT)
        assertNull(main.uiState.value.familyGroup)
        assertNull(family.uiState.value.groupId)
        assertNull(history.uiState.value.groupName)
    }

    private object FakeStatsService : StatsService {
        var historyCalls = 0
        override suspend fun getHistory(groupId: Int, limit: Int, offset: Int): HistoryResponse {
            historyCalls++
            return HistoryResponse()
        }
        override suspend fun getPeriods(groupId: Int) = PeriodListResponse(groupId)
        override suspend fun getStatistics(groupId: Int, periodId: Int?, resourceType: String?) =
            StatisticsResponse(groupId, periodId ?: 1, periodStart = "2026-11-01", periodEnd = "2026-11-30")
        override suspend fun getForecast(groupId: Int, resourceType: String?): ForecastResponse =
            throw SocketTimeoutException()
    }
}
