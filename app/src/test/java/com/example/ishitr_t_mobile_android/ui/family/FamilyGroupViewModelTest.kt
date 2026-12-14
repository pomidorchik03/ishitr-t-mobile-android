package com.example.ishitr_t_mobile_android.ui.family

import androidx.lifecycle.viewModelScope
import app.cash.turbine.test
import com.example.ishitr_t_mobile_android.data.model.InvitableUser
import com.example.ishitr_t_mobile_android.data.network.dto.AddMemberRequest
import com.example.ishitr_t_mobile_android.data.network.dto.BatchUpdateLimitsRequest
import com.example.ishitr_t_mobile_android.data.network.dto.BatchUpdateLimitsResponse
import com.example.ishitr_t_mobile_android.data.network.dto.MemberLimitResultDto
import com.example.ishitr_t_mobile_android.data.network.dto.GroupDetailResponse
import com.example.ishitr_t_mobile_android.data.network.dto.GroupMemberDetailDto
import com.example.ishitr_t_mobile_android.data.network.dto.OwnershipTransferInfoDto
import com.example.ishitr_t_mobile_android.data.network.dto.OwnershipTransferResponse
import com.example.ishitr_t_mobile_android.data.network.dto.PackageInfoDto
import com.example.ishitr_t_mobile_android.data.network.dto.UserLimitDetailDto
import com.example.ishitr_t_mobile_android.data.repository.GroupRepository
import com.example.ishitr_t_mobile_android.data.repository.GroupTestFixtures
import com.example.ishitr_t_mobile_android.ui.theme.UserRole
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Response

private const val GROUP_ID = 7
private const val OWNER_ID = 1
private const val MEMBER_ID = 2
private const val CANDIDATE_ID = 3

/**
 * Гонки загрузки и защита от двойных нажатий в FamilyGroupViewModel.
 *
 * Фейк сделан на уровне GroupService, поэтому проверяется реальная связка
 * GroupRepository + ViewModel.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FamilyGroupViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private lateinit var backend: FakeGroupService
    private lateinit var repository: GroupRepository
    private lateinit var viewModel: FamilyGroupViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        if (::viewModel.isInitialized) viewModel.viewModelScope.cancel()
        if (::repository.isInitialized) repository.clearSession()
        dispatcher.scheduler.runCurrent()
        Dispatchers.resetMain()
    }

    // --- гонки загрузки ---------------------------------------------------

    @Test
    fun repeatedRefresh_joinsInitialLoad() = runTest {
        start(defaultGroup())
        backend.loadDelays[1] = 1_000
        backend.groupsByCall[1] = groupResponse(groupId = 8, name = "Свежий состав")

        runCurrent()
        assertEquals(1, backend.getMyGroupCalls)
        assertTrue(viewModel.uiState.value.isLoading)

        viewModel.refreshGroup()
        viewModel.refreshGroup()
        advanceUntilIdle()

        assertEquals(1, backend.getMyGroupCalls)
        assertEquals(0, backend.cancelledLoads)
        assertEquals(8, viewModel.uiState.value.groupId)
        assertEquals("Свежий состав", viewModel.uiState.value.groupName)
        assertEquals(2, viewModel.uiState.value.members.size)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun accountChange_ignoresLateResultReturnedByService() = runTest {
        start(defaultGroup())
        backend.loadDelays[1] = 1_000
        backend.lateResponseDelayAfterCancellation = 500
        backend.groupsByCall[1] = groupResponse(name = "Старый состав", transferPending = pendingTransfer())
        backend.groupsByCall[2] = groupResponse(ownerId = MEMBER_ID, name = "Свежий состав", memberIds = listOf(MEMBER_ID))

        viewModel.uiState.test {
            assertTrue(awaitItem().isLoading)
            runCurrent()
            assertEquals(1, backend.getMyGroupCalls)

            repository.startSession(MEMBER_ID)
            runCurrent()
            val fresh = expectMostRecentItem()
            assertEquals("Свежий состав", fresh.groupName)
            assertEquals(UserRole.OWNER, fresh.userRole)
            assertEquals(listOf(MEMBER_ID), fresh.members.map { it.userId })
            assertNull(fresh.pendingTransfer)
            assertEquals(1, backend.cancelledLoads)
            assertEquals(0, backend.lateResponses)

            advanceUntilIdle()
            assertEquals(1, backend.lateResponses)
            assertEquals(fresh, viewModel.uiState.value)
            expectNoEvents()
        }
    }

    @Test
    fun lateResult_doesNotResetLoadingInNewSession() = runTest {
        start(defaultGroup())
        backend.loadDelays[1] = 1_000
        backend.loadDelays[2] = 2_000
        backend.groupsByCall[1] = groupResponse(name = "Старый состав")
        backend.lateResponseDelayAfterCancellation = 500

        runCurrent()
        repository.startSession(MEMBER_ID)
        runCurrent()

        assertEquals(1, backend.cancelledLoads)
        // Первая корутина завершается после старта второго запроса, но до его ответа.
        advanceTimeBy(500)
        runCurrent()
        assertEquals(1, backend.lateResponses)
        assertTrue(viewModel.uiState.value.isLoading)

        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isLoading)
    }

    // --- двойные нажатия по передаче прав --------------------------------

    @Test
    fun doubleTapAcceptTransfer_sendsExactlyOneRequest() = runTest {
        startGroupWithIncomingTransfer()
        backend.acceptGate = CompletableDeferred()

        viewModel.onEvent(FamilyGroupUiEvent.OnAcceptTransferClick)
        assertTrue(viewModel.uiState.value.isLoading)
        viewModel.onEvent(FamilyGroupUiEvent.OnAcceptTransferClick)
        assertEquals(0, backend.acceptCalls)
        runCurrent()
        assertEquals(1, backend.acceptCalls)

        backend.acceptGate?.complete(Unit)
        advanceUntilIdle()
        assertEquals(1, backend.acceptCalls)
    }

    @Test
    fun doubleTapDeclineTransfer_sendsExactlyOneRequest() = runTest {
        startGroupWithIncomingTransfer()
        backend.declineGate = CompletableDeferred()

        viewModel.onEvent(FamilyGroupUiEvent.OnDeclineTransferClick)
        assertTrue(viewModel.uiState.value.isLoading)
        viewModel.onEvent(FamilyGroupUiEvent.OnDeclineTransferClick)
        assertEquals(0, backend.declineCalls)
        runCurrent()
        assertEquals(1, backend.declineCalls)

        backend.declineGate?.complete(Unit)
        advanceUntilIdle()
        assertEquals(1, backend.declineCalls)
    }

    @Test
    fun doubleTapCancelTransfer_sendsExactlyOneRequest() = runTest {
        startGroupWithIncomingTransfer()
        backend.cancelGate = CompletableDeferred()

        viewModel.onEvent(FamilyGroupUiEvent.OnCancelTransferClick)
        assertTrue(viewModel.uiState.value.isLoading)
        viewModel.onEvent(FamilyGroupUiEvent.OnCancelTransferClick)
        assertEquals(0, backend.cancelCalls)
        runCurrent()
        assertEquals(1, backend.cancelCalls)

        backend.cancelGate?.complete(Unit)
        advanceUntilIdle()
        assertEquals(1, backend.cancelCalls)
    }

    // --- двойные нажатия в диалоге добавления участника -------------------

    @Test
    fun doubleTapSelectUserToAdd_sendsExactlyOneAddMemberRequest() = runTest {
        startOpenAddMemberDialog()
        assertFalse(requireNotNull(viewModel.uiState.value.addMemberDialog).isLoading)
        backend.addMemberGate = CompletableDeferred()
        val candidate = InvitableUser(
            userId = CANDIDATE_ID,
            phoneNumber = "+79990000003",
            name = "Новый участник"
        )

        viewModel.onEvent(FamilyGroupUiEvent.OnSelectUserToAdd(candidate))
        assertTrue(requireNotNull(viewModel.uiState.value.addMemberDialog).isLoading)
        viewModel.onEvent(FamilyGroupUiEvent.OnSelectUserToAdd(candidate))
        assertEquals(0, backend.addMemberCalls)
        runCurrent()
        assertEquals(1, backend.addMemberCalls)
        assertEquals(AddMemberRequest(userId = CANDIDATE_ID), backend.lastAddMemberRequest)

        backend.addMemberGate?.complete(Unit)
        advanceUntilIdle()
        assertEquals(1, backend.addMemberCalls)
    }

    @Test
    fun doubleTapAddByPhone_sendsExactlyOneAddMemberRequest() = runTest {
        startOpenAddMemberDialog()
        backend.addMemberGate = CompletableDeferred()
        val phone = "+79990000003"
        viewModel.onEvent(FamilyGroupUiEvent.OnAddMemberPhoneChanged(phone))
        runCurrent()

        viewModel.onEvent(FamilyGroupUiEvent.OnSubmitAddMemberByPhone)
        assertTrue(requireNotNull(viewModel.uiState.value.addMemberDialog).isLoading)
        viewModel.onEvent(FamilyGroupUiEvent.OnSubmitAddMemberByPhone)
        assertEquals(0, backend.addMemberCalls)
        runCurrent()
        assertEquals(1, backend.addMemberCalls)
        assertEquals(AddMemberRequest(phoneNumber = phone), backend.lastAddMemberRequest)

        backend.addMemberGate?.complete(Unit)
        advanceUntilIdle()
        assertEquals(1, backend.addMemberCalls)
    }

    // --- регрессии --------------------------------------------------------

    @Test
    fun successfulAcceptTransfer_refreshesGroupAndKeepsStatusMessage() = runTest {
        startGroupWithIncomingTransfer()
        // После принятия владельцем становится текущий пользователь, pendingTransfer исчезает.
        backend.groupsByCall[2] = groupResponse(ownerId = MEMBER_ID, transferPending = null)

        viewModel.onEvent(FamilyGroupUiEvent.OnAcceptTransferClick)
        advanceUntilIdle()

        assertEquals(1, backend.acceptCalls)
        assertEquals(UserRole.OWNER, viewModel.uiState.value.userRole)
        assertNull(viewModel.uiState.value.pendingTransfer)
        assertFalse(viewModel.uiState.value.isLoading)

        viewModel.uiState.test {
            assertEquals(
                "Вы стали владельцем семейной группы",
                expectMostRecentItem().statusMessage
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun manualRefresh_joinsAcceptRefresh_andKeepsSuccessStatus() = runTest {
        startGroupWithIncomingTransfer()
        backend.loadDelays[2] = 1_000
        backend.groupsByCall[2] = groupResponse(ownerId = MEMBER_ID)

        viewModel.onEvent(FamilyGroupUiEvent.OnAcceptTransferClick)
        runCurrent()
        assertEquals(1, backend.acceptCalls)
        assertEquals(2, backend.getMyGroupCalls)
        assertTrue(viewModel.uiState.value.isLoading)

        viewModel.onEvent(FamilyGroupUiEvent.OnRefresh)
        advanceUntilIdle()

        assertEquals(2, backend.getMyGroupCalls)
        assertEquals(0, backend.cancelledLoads)
        val state = viewModel.uiState.value
        assertEquals(UserRole.OWNER, state.userRole)
        assertNull(state.pendingTransfer)
        assertEquals("Вы стали владельцем семейной группы", state.statusMessage)
        assertFalse(state.isLoading)
    }

    @Test
    fun executeDangerActionWhileLoading_doesNotSendRequest() = runTest {
        start(defaultGroup())
        advanceUntilIdle()
        assertEquals(GROUP_ID, viewModel.uiState.value.groupId)

        backend.loadDelays[2] = 1_000
        viewModel.refreshGroup()
        runCurrent()
        assertTrue(viewModel.uiState.value.isLoading)

        viewModel.onEvent(FamilyGroupUiEvent.OnConfirmDangerAction)
        runCurrent()

        assertEquals(0, backend.dangerCalls)
        advanceUntilIdle()
        assertEquals(0, backend.dangerCalls)
    }

    // --- окружение --------------------------------------------------------

    @Test
    fun mixedBatch_refreshesGroupAndReportsBothResources() = runTest {
        val group = defaultGroup()
        start(group)
        runCurrent()
        backend.groupsByCall[2] = group.copy(members = group.members.map { member ->
            if (member.userId != MEMBER_ID) member else member.copy(limits = member.limits.map {
                if (it.resourceType == "MINUTES") it.copy(limitValue = 150.0, status = "ACTIVE") else it
            })
        })
        backend.batchResults = listOf(
            MemberLimitResultDto(MEMBER_ID, "TRAFFIC", "REJECTED", "INVALID_LIMIT_VALUE"),
            MemberLimitResultDto(MEMBER_ID, "MINUTES", "APPLIED")
        )
        viewModel.onEvent(FamilyGroupUiEvent.OnEditMemberClick(MEMBER_ID))
        viewModel.onEvent(FamilyGroupUiEvent.OnTrafficLimitInputChanged("5"))
        viewModel.onEvent(FamilyGroupUiEvent.OnMinutesLimitInputChanged("150"))
        repeat(2) { viewModel.onEvent(FamilyGroupUiEvent.OnSaveMemberLimits) }
        advanceUntilIdle()
        val state = viewModel.uiState.value
        assertEquals(1, backend.batchRequests.size)
        assertEquals(2, backend.getMyGroupCalls)
        assertNull(state.editMemberDialog)
        assertTrue(state.statusMessage.orEmpty().contains("Трафик — отклонено"))
        assertTrue(state.statusMessage.orEmpty().contains("Минуты — сохранено"))
        val member = state.members.single { it.userId == MEMBER_ID }
        assertTrue(member.limitText.contains("Трафик: общий пакет"))
        assertTrue(member.limitText.contains("Минуты: 150 мин"))
    }

    @Test
    fun editingMinutesAlone_preservesExactTrafficAndSendsOnlyMinutes() = runTest {
        val group = defaultGroup()
        start(group.copy(members = group.members.map { member -> member.copy(limits = member.limits.map {
            if (it.resourceType == "TRAFFIC") it.copy(limitValue = 7.125, usedValue = 1.99, status = "ACTIVE") else it
        }) }))
        runCurrent()
        val member = viewModel.uiState.value.members.single { it.userId == MEMBER_ID }
        assertEquals("Трафик: 7.1 ГБ\nМинуты: общий пакет", member.limitText)
        assertEquals("Использовано: 1.9 ГБ · 10 мин", member.usageText)
        viewModel.onEvent(FamilyGroupUiEvent.OnEditMemberClick(MEMBER_ID))
        assertEquals("7.125", viewModel.uiState.value.editMemberDialog?.trafficInput)
        viewModel.onEvent(FamilyGroupUiEvent.OnSaveMemberLimits)
        backend.batchResults = listOf(MemberLimitResultDto(MEMBER_ID, "MINUTES", "REJECTED"))
        viewModel.onEvent(FamilyGroupUiEvent.OnMinutesLimitInputChanged("170"))
        viewModel.onEvent(FamilyGroupUiEvent.OnSaveMemberLimits)
        advanceUntilIdle()
        assertEquals("MINUTES", backend.batchRequests.single().updates.single().limits.single().resourceType)
        assertEquals("Минуты — отклонено.", viewModel.uiState.value.editMemberDialog?.errorMessage)
        assertEquals(1, backend.getMyGroupCalls)
    }

    private fun start(group: GroupDetailResponse, userId: Int = OWNER_ID) {
        backend = FakeGroupService(group)
        repository = GroupRepository(backend, dispatcher)
        repository.startSession(userId)
        viewModel = FamilyGroupViewModel(repository)
    }

    private fun startGroupWithIncomingTransfer() {
        start(groupResponse(transferPending = pendingTransfer()), userId = MEMBER_ID)
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(GROUP_ID, viewModel.uiState.value.groupId)
        assertFalse(viewModel.uiState.value.isLoading)
        assertTrue(viewModel.uiState.value.isIncomingTransferForCurrentUser)
    }

    private fun startOpenAddMemberDialog() {
        start(defaultGroup())
        dispatcher.scheduler.advanceUntilIdle()

        viewModel.onEvent(FamilyGroupUiEvent.OnEmptySlotClick)
        dispatcher.scheduler.advanceUntilIdle()

        assertTrue(viewModel.uiState.value.canShowAddMemberControls)
        assertTrue(viewModel.uiState.value.addMemberDialog != null)
    }

    private fun defaultGroup(): GroupDetailResponse = groupResponse()

    private fun pendingTransfer(): OwnershipTransferInfoDto = OwnershipTransferInfoDto(
        transferId = 5,
        groupId = GROUP_ID,
        fromUserId = OWNER_ID,
        toUserId = MEMBER_ID,
        status = "PENDING",
        createdAt = "2026-12-01T00:00:00Z",
        expiresAt = "2026-12-08T00:00:00Z"
    )

    private fun groupResponse(
        groupId: Int = GROUP_ID,
        ownerId: Int = OWNER_ID,
        name: String = "Семья",
        transferPending: OwnershipTransferInfoDto? = null,
        memberIds: List<Int> = listOf(OWNER_ID, MEMBER_ID)
    ): GroupDetailResponse = GroupDetailResponse(
        groupId = groupId,
        name = name,
        ownerId = ownerId,
        status = "ACTIVE",
        createdAt = "2026-12-01T00:00:00Z",
        memberCount = memberIds.size,
        transferPending = transferPending,
        members = memberIds.map { userId ->
            GroupMemberDetailDto(
                userId = userId,
                phoneNumber = "+7999000000$userId",
                name = "Участник $userId",
                role = if (userId == ownerId) "OWNER" else "MEMBER",
                status = "ACTIVE",
                joinedAt = "2026-12-01T00:00:00Z",
                limits = listOf(
                    UserLimitDetailDto("TRAFFIC", 15.0, 1.0, "NOT_SET"),
                    UserLimitDetailDto("MINUTES", 300.0, 10.0, "NOT_SET")
                )
            )
        },
        tariffPackage = PackageInfoDto(
            packageId = 3,
            name = "Семейный",
            totalTrafficGb = 30.0,
            totalMinutes = 600,
            periodStart = "2026-12-01T00:00:00Z",
            periodEnd = "2026-12-31T23:59:59Z"
        )
    )

    /**
     * Фейк сетевого слоя: считает запросы, умеет задерживать ответы и висеть на «воротах»,
     * чтобы воспроизвести двойной тап до сброса isLoading.
     */
    private class FakeGroupService(
        group: GroupDetailResponse
    ) : GroupTestFixtures.FakeGroupService(group) {

        var batchResults = emptyList<MemberLimitResultDto>()
        val batchRequests = mutableListOf<BatchUpdateLimitsRequest>()
        override suspend fun batchUpdateLimits(groupId: Int, request: BatchUpdateLimitsRequest): BatchUpdateLimitsResponse {
            batchRequests += request
            return BatchUpdateLimitsResponse(groupId, batchResults)
        }

        var getMyGroupCalls = 0
            private set
        var cancelledLoads = 0
            private set
        var lateResponses = 0
            private set
        var acceptCalls = 0
            private set
        var declineCalls = 0
            private set
        var cancelCalls = 0
            private set
        var addMemberCalls = 0
            private set
        var lastAddMemberRequest: AddMemberRequest? = null
            private set
        var dangerCalls = 0
            private set

        val loadDelays = mutableMapOf<Int, Long>()
        val groupsByCall = mutableMapOf<Int, GroupDetailResponse>()
        var lateResponseDelayAfterCancellation: Long? = null

        var acceptGate: CompletableDeferred<Unit>? = null
        var declineGate: CompletableDeferred<Unit>? = null
        var cancelGate: CompletableDeferred<Unit>? = null
        var addMemberGate: CompletableDeferred<Unit>? = null

        override suspend fun getMyGroup(): GroupDetailResponse {
            val callIndex = ++getMyGroupCalls
            try {
                loadDelays[callIndex]?.let { delay(it) }
                return groupsByCall[callIndex] ?: super.getMyGroup()
            } catch (e: CancellationException) {
                cancelledLoads++
                val lateDelay = lateResponseDelayAfterCancellation ?: throw e
                val response = groupsByCall.getValue(callIndex)
                // Имитируем источник, который замечает отмену, но всё равно отдаёт старый результат.
                withContext(NonCancellable) { delay(lateDelay) }
                lateResponses++
                return response
            }
        }

        override suspend fun acceptOwnershipTransfer(
            groupId: Int,
            transferId: Int
        ): OwnershipTransferResponse {
            acceptCalls++
            acceptGate?.await()
            return super.acceptOwnershipTransfer(groupId, transferId)
        }

        override suspend fun declineOwnershipTransfer(groupId: Int, transferId: Int): Response<Unit> {
            declineCalls++
            declineGate?.await()
            return super.declineOwnershipTransfer(groupId, transferId)
        }

        override suspend fun cancelOwnershipTransfer(groupId: Int, transferId: Int): Response<Unit> {
            cancelCalls++
            cancelGate?.await()
            return super.cancelOwnershipTransfer(groupId, transferId)
        }

        override suspend fun addMember(groupId: Int, request: AddMemberRequest): GroupDetailResponse {
            addMemberCalls++
            lastAddMemberRequest = request
            addMemberGate?.await()
            return super.addMember(groupId, request)
        }

        override suspend fun disbandGroup(groupId: Int): Response<Unit> {
            dangerCalls++
            return super.disbandGroup(groupId)
        }

        override suspend fun leaveGroup(groupId: Int): Response<Unit> {
            dangerCalls++
            return super.leaveGroup(groupId)
        }
    }
}
