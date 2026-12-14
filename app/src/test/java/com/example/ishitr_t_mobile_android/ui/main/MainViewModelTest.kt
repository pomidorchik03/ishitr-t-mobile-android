package com.example.ishitr_t_mobile_android.ui.main

import androidx.lifecycle.viewModelScope
import com.example.ishitr_t_mobile_android.data.model.UserProfile
import com.example.ishitr_t_mobile_android.data.model.UserSession
import com.example.ishitr_t_mobile_android.data.network.dto.GroupDetailResponse
import com.example.ishitr_t_mobile_android.data.repository.GroupRepository
import com.example.ishitr_t_mobile_android.data.repository.GroupTestFixtures.FakeGroupService
import com.example.ishitr_t_mobile_android.data.repository.GroupTestFixtures.sampleGroupResponse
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.SocketTimeoutException

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private var group = sampleGroupResponse()
    private var groupCalls = 0
    private var failGroup = false
    private var now = 0L
    private var waitForGroup: CompletableDeferred<Unit>? = null
    private val groups = GroupRepository(object : FakeGroupService(group) {
        override suspend fun getMyGroup(): GroupDetailResponse {
            groupCalls++
            waitForGroup?.await()
            if (failGroup) throw SocketTimeoutException()
            return group
        }
    }, dispatcher)
    private lateinit var main: MainViewModel
    private val state get() = main.uiState.value

    @Before fun setUp() {
        Dispatchers.setMain(dispatcher)
        main = MainViewModel(groups) { now }
    }

    @After fun tearDown() {
        main.viewModelScope.cancel()
        groups.clearSession()
        dispatcher.scheduler.runCurrent()
        Dispatchers.resetMain()
    }

    private fun login(id: Int) {
        groups.startSession(id)
        main.bindSession(UserSession(UserProfile(id, "test", "Тест", "2026-11-01")))
    }

    @Test fun ownerSeesSharedTariffBalancesAndRefreshesWhenOnlyUsageChanges() = runTest {
        login(1)
        runCurrent()
        assertSharedBalances()
        assertEquals("Интернет · Семейный", state.trafficMetric?.label)
        group = group.copy(members = group.members.map { member ->
            if (member.userId != 2) member else member.copy(limits = member.limits.map {
                it.copy(usedValue = if (it.resourceType == "TRAFFIC") 9.05 else 102.0)
            })
        })
        repeat(3) { main.onEvent(MainUiEvent.OnRefresh) }
        runCurrent()
        assertEquals(2, groupCalls)
        assertEquals("9.7", state.trafficMetric?.mainValue)
        assertEquals("300", state.minutesMetric?.mainValue)
        assertFalse(state.isLoading)
        assertNull(state.errorMessage)

        failGroup = true
        main.onEvent(MainUiEvent.OnRefresh)
        runCurrent()
        assertEquals("9.7", state.trafficMetric?.mainValue)
        assertEquals("300", state.minutesMetric?.mainValue)
        assertTrue(state.hasActiveGroup)
        assertTrue(state.errorMessage.orEmpty().contains("группу"))
    }

    @Test fun fractionalTariffCapacityIsTruncatedOnlyForDisplay() = runTest {
        group = group.copy(tariffPackage = group.tariffPackage.copy(totalTrafficGb = 30.39))
        login(1)
        runCurrent()

        assertEquals("осталось из 30.3 ГБ", state.trafficMetric?.suffix)
        assertEquals("10.9", state.trafficMetric?.mainValue)
        assertEquals((10.99 / 30.39).toFloat(), requireNotNull(state.trafficMetric?.progress), 0.00001f)
    }

    @Test fun memberSeesSharedTariffEvenWithPersonalLimits() = runTest {
        login(2)
        runCurrent()
        assertSharedBalances()
        assertEquals("Интернет · общий пакет", state.trafficMetric?.label)
        assertEquals("Минуты · общий пакет", state.minutesMetric?.label)
        assertTrue(state.alertBanner?.title.orEmpty().contains("82%"))
    }

    private fun assertSharedBalances() {
        assertEquals("10.6", state.trafficMetric?.mainValue)
        assertEquals("328", state.minutesMetric?.mainValue)
        assertEquals("осталось из 30 ГБ", state.trafficMetric?.suffix)
        assertEquals("осталось из 600 мин", state.minutesMetric?.suffix)
        assertEquals("Использовано 19.4 ГБ", state.trafficMetric?.statusText)
        assertEquals("Использовано 272 мин", state.minutesMetric?.statusText)
        assertEquals(10.6f / 30f, requireNotNull(state.trafficMetric?.progress), 0.001f)
        assertEquals(328f / 600f, requireNotNull(state.minutesMetric?.progress), 0.001f)
        assertFalse(state.isLoading)
        assertNull(state.errorMessage)
    }

    @Test fun emptyUsageShowsFullBalancesAndOverageClampsRemainingToZero() = runTest {
        val members = group.members
        group = group.copy(members = members.map { it.copy(limits = emptyList()) })
        login(1)
        runCurrent()
        assertEquals("30", state.trafficMetric?.mainValue)
        assertEquals("600", state.minutesMetric?.mainValue)
        assertEquals(1f, state.trafficMetric?.progress)
        assertEquals(1f, state.minutesMetric?.progress)
        assertEquals(MetricAccentType.PRIMARY_YELLOW, state.trafficMetric?.accentType)
        assertEquals(MetricAccentType.SECONDARY_MINT, state.minutesMetric?.accentType)

        group = group.copy(members = listOf(members.first().let { member ->
            member.copy(limits = member.limits.map {
                it.copy(usedValue = if (it.resourceType == "TRAFFIC") 25.5 else 700.0)
            })
        }, members.last().copy(limits = emptyList())))
        main.onEvent(MainUiEvent.OnRefresh)
        runCurrent()
        assertEquals("4.5", state.trafficMetric?.mainValue)
        assertEquals("0", state.minutesMetric?.mainValue)
        assertEquals("Использовано 700 мин", state.minutesMetric?.statusText)
        assertEquals(0.15f, state.trafficMetric?.progress)
        assertEquals(0f, state.minutesMetric?.progress)
        assertEquals(MetricAccentType.TERTIARY_CORAL, state.trafficMetric?.accentType)
        assertEquals(MetricAccentType.TERTIARY_CORAL, state.minutesMetric?.accentType)
    }

    @Test fun resumeIsThrottledAndManualRefreshDoesNotDuplicatePendingRequests() = runTest {
        login(1)
        runCurrent()
        now = 59_999
        main.onResume()
        runCurrent()
        assertEquals(1, groupCalls)
        now++
        val gate = CompletableDeferred<Unit>()
        waitForGroup = gate
        main.onResume()
        runCurrent()
        assertTrue(state.isLoading)
        main.onEvent(MainUiEvent.OnRefresh)
        runCurrent()
        assertEquals(2, groupCalls)
        assertEquals("10.6", state.trafficMetric?.mainValue)
        gate.complete(Unit)
        runCurrent()
        assertFalse(state.isLoading)
    }

    @Test fun accountSwitchDoesNotShowPreviousAccountsBalances() = runTest {
        login(1)
        runCurrent()
        assertSharedBalances()
        val gate = CompletableDeferred<Unit>()
        waitForGroup = gate
        groups.startSession(2)
        runCurrent()
        assertNull(state.trafficMetric)
        assertNull(state.minutesMetric)
        login(2)
        runCurrent()
        assertTrue(state.isLoading)
        assertNull(state.trafficMetric)
        gate.complete(Unit)
        runCurrent()
        assertSharedBalances()
        groups.clearSession()
        runCurrent()
        assertNull(state.trafficMetric)
        assertNull(state.minutesMetric)
    }
}
