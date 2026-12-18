package com.example.ishitr_t_mobile_android.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ishitr_t_mobile_android.data.model.GroupContext
import com.example.ishitr_t_mobile_android.data.model.UserProfile
import com.example.ishitr_t_mobile_android.data.model.UserSession
import com.example.ishitr_t_mobile_android.data.network.api.StatsService
import com.example.ishitr_t_mobile_android.data.network.dto.DailyUsageEntryDto
import com.example.ishitr_t_mobile_android.data.network.dto.ForecastResponse
import com.example.ishitr_t_mobile_android.data.network.dto.GroupDetailResponse
import com.example.ishitr_t_mobile_android.data.network.dto.HistoryResponse
import com.example.ishitr_t_mobile_android.data.network.dto.MemberForecastDto
import com.example.ishitr_t_mobile_android.data.network.dto.MemberUsageStatDto
import com.example.ishitr_t_mobile_android.data.network.dto.PeriodInfoDto
import com.example.ishitr_t_mobile_android.data.network.dto.PeriodListResponse
import com.example.ishitr_t_mobile_android.data.network.dto.StatisticsResponse
import com.example.ishitr_t_mobile_android.data.repository.GroupRepository
import com.example.ishitr_t_mobile_android.data.repository.GroupTestFixtures.FakeGroupService
import com.example.ishitr_t_mobile_android.data.repository.GroupTestFixtures.sampleGroupResponse
import com.example.ishitr_t_mobile_android.data.repository.StatsRepository
import com.example.ishitr_t_mobile_android.ui.family.FamilyGroupViewModel
import com.example.ishitr_t_mobile_android.ui.history.HistoryViewModel
import com.example.ishitr_t_mobile_android.ui.main.MainViewModel
import com.example.ishitr_t_mobile_android.ui.stats.StatisticsUiEvent
import com.example.ishitr_t_mobile_android.ui.stats.StatisticsViewModel
import com.example.ishitr_t_mobile_android.ui.stats.StatsChartMode
import com.example.ishitr_t_mobile_android.ui.stats.StatsMetricType
import com.example.ishitr_t_mobile_android.ui.stats.StatsPeriod
import com.example.ishitr_t_mobile_android.ui.theme.UserRole
import kotlinx.coroutines.CompletableDeferred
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
import java.time.LocalDate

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
        val stats = StatisticsViewModel(statsRepository, groupRepository).track()
        val reopenedHistory = HistoryViewModel(statsRepository, groupRepository).track()
        runCurrent()
        assertEquals(1, groupCalls)
        assertEquals(2, FakeStatsService.historyCalls)
        fun assertRoles(role: UserRole) {
            assertEquals(role, main.uiState.value.userRole)
            assertEquals(role, family.uiState.value.userRole)
            assertEquals(role, history.uiState.value.userRole)
            assertEquals(role, stats.uiState.value.userRole)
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
        assertNull(stats.uiState.value.groupId)
    }

    @Test
    fun stats_truncateTrafficLegendDailyBreakdownAndForecastButNotMinutes() = runTest {
        val date = "2026-11-17"
        val service = object : StatsService by FakeStatsService {
            override suspend fun getStatistics(groupId: Int, periodId: Int?, resourceType: String?) =
                StatisticsResponse(groupId, periodId ?: 1, "2026-11-01", "2026-11-30", members = listOf(
                    MemberUsageStatDto(1, "test-1", "Мама", 12.39, 97,
                        listOf(DailyUsageEntryDto(date, 1.99, 52)))
                ))

            override suspend fun getForecast(groupId: Int, resourceType: String?) =
                ForecastResponse(groupId, resourceType ?: "TRAFFIC", 17.61, 2.39, "2026-11-25", true,
                    "2026-11-30", listOf(MemberForecastDto(1, "test-1", "Мама", 1.99, "2026-11-25", true)))
        }
        groupRepository.startSession(group.ownerId)
        val stats = StatisticsViewModel(StatsRepository(service), groupRepository).track()
        runCurrent()

        val dataset = stats.uiState.value.dataset
        assertEquals("12.3 ГБ", dataset.shares.single().formattedValue)
        assertEquals("ср. 1.9 ГБ/день", dataset.shares.single().averageDailyText)
        assertEquals("1.9 ГБ", dataset.recentDays.single().totalText)
        assertEquals("Мама 1.9 ГБ", dataset.recentDays.single().breakdownText)
        assertEquals("При текущем темпе (2.3 ГБ/день) пакет закончится 25 ноября", dataset.forecastSubtitle)
        stats.onEvent(StatisticsUiEvent.OnChartModeSelected(StatsChartMode.BAR))
        assertEquals("1.9 ГБ", stats.uiState.value.activeShares.single().formattedValue)
        assertEquals(1f, stats.uiState.value.activeShares.single().fraction)
        assertEquals("15.11", stats.uiState.value.activePeriodBars.single { it.id == stats.uiState.value.selectedBarId }.label)

        stats.onEvent(StatisticsUiEvent.OnMetricSelected(StatsMetricType.MINUTES))
        runCurrent()
        val minutes = stats.uiState.value.dataset
        assertEquals("97 мин", minutes.shares.single().formattedValue)
        assertEquals("ср. 2.0 мин/день", minutes.shares.single().averageDailyText)
        assertEquals("52 мин", minutes.recentDays.single().totalText)
        assertEquals("При текущем темпе (2.4 мин/день) пакет закончится 25 ноября", minutes.forecastSubtitle)

        for (period in listOf(StatsPeriod.WEEK, StatsPeriod.YEAR)) {
            stats.onEvent(StatisticsUiEvent.OnPeriodSelected(period))
            runCurrent()
            val periodDataset = stats.uiState.value.dataset
            assertEquals(minutes.forecastTitle, periodDataset.forecastTitle)
            assertEquals(minutes.forecastSubtitle, periodDataset.forecastSubtitle)
        }
    }

    @Test
    fun stats_periodsUseCalendarWindowsAndBillingTotals() = runTest {
        val service = PeriodStatsService()
        groupRepository.startSession(group.ownerId)
        val stats = StatisticsViewModel(StatsRepository(service), groupRepository, StatsMetricType.MINUTES) {
            LocalDate.parse("2026-03-04")
        }.track()
        runCurrent()
        assertEquals("100 мин", stats.uiState.value.dataset.shares.single().formattedValue)
        assertEquals(listOf("01.03", "08.03", "15.03", "22.03", "29.03"), stats.uiState.value.activePeriodBars.map { it.label })

        assertEquals(listOf(3, 2, 1, 0), stats.uiState.value.periodOptions.map { it.id })
        assertEquals(listOf(2026, 2026, 2025, 2025), stats.uiState.value.periodOptions.map { it.year })
        assertEquals(listOf("Март", "Февраль", "Март", "Февраль"), stats.uiState.value.periodOptions.map { it.label })

        stats.onEvent(StatisticsUiEvent.OnPeriodSelected(StatsPeriod.WEEK))
        runCurrent()
        assertEquals("26.02–04.03", stats.uiState.value.periodOptions.first().label)
        val week = stats.uiState.value.dataset
        assertEquals("10 мин", week.shares.single().formattedValue)
        assertEquals(listOf("26.02", "27.02", "28.02", "01.03", "02.03", "03.03", "04.03"), week.periodBars.map { it.label })
        assertEquals(listOf("7 мин", "3 мин"), week.recentDays.map { it.totalText })
        assertEquals("2026-03-04", stats.uiState.value.selectedBarId)
        assertEquals(0f, week.periodBars.first().totalRatio)

        service.calls.clear()
        stats.onEvent(StatisticsUiEvent.OnPeriodSelected(StatsPeriod.YEAR))
        runCurrent()
        val year = stats.uiState.value.dataset
        assertEquals(listOf("2026", "2025"), stats.uiState.value.periodOptions.map { it.label })
        assertEquals(true, stats.uiState.value.hasChartData)
        assertEquals(listOf(3, 2, 1), service.calls.map { it.first })
        assertEquals(setOf("MINUTES"), service.calls.map { it.second }.toSet())
        assertEquals("30 мин", year.shares.single().formattedValue)
        assertEquals(listOf("2025-03-01", "2026-03-01"), listOf(year.periodBars.first().id, year.periodBars.last().id))
        assertEquals(listOf("7 мин", "3 мин", "4 мин", "8 мин"), year.recentDays.map { it.totalText })
        assertEquals("8 мин", year.periodBars.first().shares.single().formattedValue)

        stats.onEvent(StatisticsUiEvent.OnBillingPeriodSelected(1))
        assertEquals(1, stats.uiState.value.selectedPeriodId)
        stats.onEvent(StatisticsUiEvent.OnBillingPeriodSelected(-1))
        assertEquals(1, stats.uiState.value.selectedPeriodId)
        stats.onEvent(StatisticsUiEvent.OnPeriodSelected(StatsPeriod.WEEK))
        runCurrent()
        assertEquals(false, stats.uiState.value.hasChartData)
        stats.onEvent(StatisticsUiEvent.OnChartModeSelected(StatsChartMode.BAR))
        assertEquals(false, stats.uiState.value.hasChartData)

        stats.onEvent(StatisticsUiEvent.OnBillingPeriodSelected(2))
        runCurrent()
        assertEquals(true, stats.uiState.value.hasChartData)
        assertEquals("2026-02-28", stats.uiState.value.activePeriodBars.last().id)
        assertEquals(null, stats.uiState.value.dataset.forecastTitle)
        assertEquals("3 мин", stats.uiState.value.dataset.shares.single().formattedValue)
    }

    @Test
    fun stats_yearReportsArchiveErrorsAndCannotOverwriteNewSelection() = runTest {
        val service = PeriodStatsService()
        service.failPeriodList = true
        groupRepository.startSession(group.ownerId)
        val stats = StatisticsViewModel(StatsRepository(service), groupRepository, StatsMetricType.MINUTES) {
            LocalDate.parse("2026-03-04")
        }.track()
        runCurrent()
        assertEquals("100 мин", stats.uiState.value.dataset.shares.single().formattedValue)
        stats.onEvent(StatisticsUiEvent.OnPeriodSelected(StatsPeriod.YEAR))
        runCurrent()
        assertEquals(true, stats.uiState.value.errorMessage?.contains("архив периодов"))
        assertEquals(true, stats.uiState.value.dataset.shares.isEmpty())

        service.failPeriodList = false
        service.failArchive = true
        stats.onEvent(StatisticsUiEvent.OnRefresh)
        runCurrent()
        assertEquals(true, stats.uiState.value.errorMessage?.contains("статистику архивного периода"))
        assertEquals(false, stats.uiState.value.isLoading)

        service.failArchive = false
        val waiting = CompletableDeferred<Unit>()
        service.archiveGate = waiting
        stats.onEvent(StatisticsUiEvent.OnRefresh)
        runCurrent()
        assertEquals(true, stats.uiState.value.isLoading)
        stats.onEvent(StatisticsUiEvent.OnPeriodSelected(StatsPeriod.MONTH))
        waiting.complete(Unit)
        runCurrent()
        assertEquals(StatsPeriod.MONTH, stats.uiState.value.selectedPeriod)
        assertEquals("100 мин", stats.uiState.value.dataset.shares.single().formattedValue)
        assertNull(stats.uiState.value.errorMessage)
    }

    private class PeriodStatsService : StatsService by FakeStatsService {
        val calls = mutableListOf<Pair<Int, String?>>()
        var failPeriodList = false
        var failArchive = false
        var archiveGate: CompletableDeferred<Unit>? = null
        private val periods = listOf(
            PeriodInfoDto(3, "2026-03-01", "2026-03-31", "ACTIVE", true, 1, "Тест"),
            PeriodInfoDto(2, "2026-02-01", "2026-02-28", "ARCHIVED", false, 1, "Тест"),
            PeriodInfoDto(1, "2025-03-01", "2025-03-31", "ARCHIVED", false, 1, "Тест"),
            PeriodInfoDto(0, "2025-02-01", "2025-02-28", "ARCHIVED", false, 1, "Тест")
        )

        override suspend fun getPeriods(groupId: Int): PeriodListResponse {
            if (failPeriodList) throw SocketTimeoutException()
            return PeriodListResponse(groupId, periods)
        }

        override suspend fun getStatistics(groupId: Int, periodId: Int?, resourceType: String?): StatisticsResponse {
            val id = periodId ?: 3
            calls += id to resourceType
            if (id == 2) {
                archiveGate?.await()
                if (failArchive) throw SocketTimeoutException()
            }
            val period = periods.single { it.periodId == id }
            val (total, daily) = when (id) {
                3 -> 100 to listOf("2026-03-04" to 7, "2026-03-08" to 93)
                2 -> 15 to listOf("2026-02-28" to 3, "2026-02-01" to 4)
                1 -> 90 to listOf("2025-03-04" to 82, "2025-03-05" to 8)
                else -> error("A non-overlapping period was requested")
            }
            return StatisticsResponse(groupId, id, period.periodStart, period.periodEnd, !period.isCurrent, listOf(
                MemberUsageStatDto(1, "test-1", "Анна", totalMinutes = total,
                    daily = daily.map { (date, minutes) -> DailyUsageEntryDto(date, minutes = minutes) })
            ))
        }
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
