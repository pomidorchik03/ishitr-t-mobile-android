package com.example.ishitr_t_mobile_android.ui.family

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ishitr_t_mobile_android.data.model.GroupDetail
import com.example.ishitr_t_mobile_android.data.model.GroupMember
import com.example.ishitr_t_mobile_android.data.model.InvitableUser
import com.example.ishitr_t_mobile_android.data.model.LimitChange
import com.example.ishitr_t_mobile_android.data.model.ResourceLimit
import com.example.ishitr_t_mobile_android.data.model.ResourceType
import com.example.ishitr_t_mobile_android.data.model.OwnershipTransfer
import com.example.ishitr_t_mobile_android.data.network.NetworkResult
import com.example.ishitr_t_mobile_android.data.repository.GroupRepository
import com.example.ishitr_t_mobile_android.data.repository.invitationPhone
import com.example.ishitr_t_mobile_android.ui.common.formatTrafficAmount
import com.example.ishitr_t_mobile_android.ui.main.MemberAvatarColor
import com.example.ishitr_t_mobile_android.ui.main.MetricAccentType
import com.example.ishitr_t_mobile_android.ui.theme.UserRole
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.ceil

enum class FamilyMemberRole(val label: String, val isOwner: Boolean) {
    OWNER(label = "Владелец", isOwner = true),
    MEMBER(label = "Участник", isOwner = false)
}

@Immutable
data class FamilyMemberUiModel(
    val userId: Int,
    val initials: String,
    val avatarColor: MemberAvatarColor,
    val name: String,
    val phoneNumber: String,
    val role: FamilyMemberRole,
    val limitText: String,
    val usageText: String,
    val usageAccent: MetricAccentType,
    val isBlocked: Boolean = false,
    val isCurrentUser: Boolean = false,
    val currentTrafficLimitGb: Double? = null,
    val currentMinutesLimit: Int? = null
)

@Immutable
data class AddMemberDialogState(
    val phoneQuery: String = "",
    val contacts: List<InvitableUser> = emptyList(),
    val searchResults: List<InvitableUser> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null
) {
    val displayedCandidates: List<InvitableUser>
        get() = if (phoneQuery.isBlank()) contacts else searchResults
    val canSubmitPhone: Boolean get() = invitationPhone(phoneQuery) != null
}

@Immutable
data class EditMemberDialogState(
    val member: FamilyMemberUiModel,
    val trafficInput: String,
    val minutesInput: String,
    val minTrafficGb: Double?,
    val maxTrafficGb: Double?,
    val minMinutes: Int?,
    val maxMinutes: Int?,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null
) {
    val trafficValue: Double? get() = trafficInput.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }
    val minutesValue: Int? get() = minutesInput.toIntOrNull()
    val hasChanges: Boolean get() = trafficValue != member.currentTrafficLimitGb || minutesValue != member.currentMinutesLimit
}

@Immutable
data class FamilyGroupUiState(
    val groupId: Int? = null,
    val groupName: String = "Семейная группа",
    val currentUserId: Int? = null,
    val userRole: UserRole = UserRole.CLIENT,
    val maxMembers: Int = GroupDetail.MAX_GROUP_MEMBERS,
    val totalTrafficGb: Double? = null,
    val totalMinutes: Int? = null,
    val limitExceededStubText: String = "Превышен лимит участников семейной группы",
    val sectionHeader: String = "СОСТАВ ГРУППЫ",
    val members: List<FamilyMemberUiModel> = emptyList(),
    val pendingTransfer: OwnershipTransfer? = null,
    val emptySlotText: String = "+ Свободное место для участника",
    val isLoading: Boolean = true,
    val statusMessage: String? = null,
    val addMemberDialog: AddMemberDialogState? = null,
    val editMemberDialog: EditMemberDialogState? = null,
    val showDangerConfirmDialog: Boolean = false
) {
    val topBarTitle: String
        get() = if (userRole.isOwner) "Управление группой" else "Семейная группа"

    val isGroupFull: Boolean
        get() = members.size >= maxMembers

    val canShowAddMemberControls: Boolean
        get() = userRole.isOwner && !isGroupFull && groupId != null

    val canShowMaxMembersStub: Boolean
        get() = userRole.isOwner && isGroupFull && groupId != null

    val statsRowTitle: String
        get() = if (userRole.isOwner) "Статистика группы" else "Моя статистика"

    val historyRowTitle: String
        get() = if (userRole.isOwner) "История изменений" else "История моих лимитов"

    val bottomDangerButtonText: String
        get() = if (userRole.isOwner) "Расформировать группу" else "Покинуть группу"

    val isIncomingTransferForCurrentUser: Boolean
        get() = pendingTransfer != null && pendingTransfer.toUserId == currentUserId

    val isOutgoingTransferFromCurrentUser: Boolean
        get() = pendingTransfer != null && pendingTransfer.fromUserId == currentUserId
}

sealed interface FamilyGroupUiEvent {
    data object OnBackClick : FamilyGroupUiEvent
    data object OnRefresh : FamilyGroupUiEvent
    data object OnEmptySlotClick : FamilyGroupUiEvent
    data class OnEditMemberClick(val userId: Int) : FamilyGroupUiEvent
    data object OnGroupStatsClick : FamilyGroupUiEvent
    data object OnHistoryClick : FamilyGroupUiEvent

    data object OnDismissAddMemberDialog : FamilyGroupUiEvent
    data object OnLoadContacts : FamilyGroupUiEvent
    data class OnAddMemberPhoneChanged(val value: String) : FamilyGroupUiEvent
    data class OnSelectUserToAdd(val user: InvitableUser) : FamilyGroupUiEvent
    data object OnSubmitAddMemberByPhone : FamilyGroupUiEvent

    data object OnDismissEditMemberDialog : FamilyGroupUiEvent
    data class OnTrafficLimitInputChanged(val value: String) : FamilyGroupUiEvent
    data class OnMinutesLimitInputChanged(val value: String) : FamilyGroupUiEvent
    data object OnSaveMemberLimits : FamilyGroupUiEvent
    data object OnExcludeMemberClick : FamilyGroupUiEvent
    data object OnTransferOwnershipClick : FamilyGroupUiEvent

    data object OnAcceptTransferClick : FamilyGroupUiEvent
    data object OnDeclineTransferClick : FamilyGroupUiEvent
    data object OnCancelTransferClick : FamilyGroupUiEvent

    data object OnBottomDangerActionClick : FamilyGroupUiEvent
    data object OnDismissDangerDialog : FamilyGroupUiEvent
    data object OnConfirmDangerAction : FamilyGroupUiEvent
}

sealed interface FamilyGroupUiEffect {
    data object NavigateBackAfterGroupExit : FamilyGroupUiEffect
}

class FamilyGroupViewModel(
    private val groupRepository: GroupRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(FamilyGroupUiState())
    val uiState: StateFlow<FamilyGroupUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<FamilyGroupUiEffect>(extraBufferCapacity = 2)
    val effects: SharedFlow<FamilyGroupUiEffect> = _effects.asSharedFlow()
    private var groupActionInProgress = false
    private var searchJob: Job? = null
    private var contactsJob: Job? = null

    init {
        viewModelScope.launch {
            groupRepository.state.collect { current ->
                _uiState.update { previous ->
                    val group = current.group
                    val local = if (previous.currentUserId == current.userId && previous.groupId == group?.groupId) {
                        previous
                    } else {
                        FamilyGroupUiState()
                    }
                    val state = local.copy(currentUserId = current.userId)
                    val withGroup = if (group == null) state else state.withGroup(group, current.role)
                    withGroup.copy(
                        isLoading = current.isLoading || groupActionInProgress,
                        statusMessage = current.error?.userMessage ?: when {
                            current.isLoading -> null
                            group == null && current.userId != null -> "Активная группа не найдена"
                            else -> withGroup.statusMessage
                        }
                    )
                }
            }
        }
    }

    fun refreshGroup() {
        viewModelScope.launch { groupRepository.refresh() }
    }

    fun onEvent(event: FamilyGroupUiEvent) {
        when (event) {
            FamilyGroupUiEvent.OnBackClick,
            FamilyGroupUiEvent.OnGroupStatsClick -> Unit
            FamilyGroupUiEvent.OnRefresh -> refreshGroup()
            FamilyGroupUiEvent.OnEmptySlotClick -> openAddMemberDialog()
            is FamilyGroupUiEvent.OnEditMemberClick -> openEditMemberDialog(event.userId)

            FamilyGroupUiEvent.OnDismissAddMemberDialog -> {
                contactsJob?.cancel()
                searchJob?.cancel()
                _uiState.update { it.copy(addMemberDialog = null) }
            }
            FamilyGroupUiEvent.OnLoadContacts -> loadContacts()
            is FamilyGroupUiEvent.OnAddMemberPhoneChanged -> handleSearchPhone(event.value)
            is FamilyGroupUiEvent.OnSelectUserToAdd -> addMemberByUserId(event.user.userId)
            FamilyGroupUiEvent.OnSubmitAddMemberByPhone -> addMemberByPhone()

            FamilyGroupUiEvent.OnDismissEditMemberDialog -> {
                if (_uiState.value.editMemberDialog?.isSubmitting == true) return
                _uiState.update { it.copy(editMemberDialog = null) }
            }
            is FamilyGroupUiEvent.OnTrafficLimitInputChanged -> {
                _uiState.update { s ->
                    s.copy(
                        editMemberDialog = s.editMemberDialog?.copy(
                            trafficInput = event.value,
                            errorMessage = null
                        )
                    )
                }
            }
            is FamilyGroupUiEvent.OnMinutesLimitInputChanged -> {
                _uiState.update { s ->
                    s.copy(
                        editMemberDialog = s.editMemberDialog?.copy(
                            minutesInput = event.value,
                            errorMessage = null
                        )
                    )
                }
            }
            FamilyGroupUiEvent.OnSaveMemberLimits -> saveMemberLimits()
            FamilyGroupUiEvent.OnExcludeMemberClick -> excludeEditedMember()
            FamilyGroupUiEvent.OnTransferOwnershipClick -> initiateTransferToEditedMember()

            FamilyGroupUiEvent.OnAcceptTransferClick -> acceptTransfer()
            FamilyGroupUiEvent.OnDeclineTransferClick -> declineTransfer()
            FamilyGroupUiEvent.OnCancelTransferClick -> cancelTransfer()

            FamilyGroupUiEvent.OnHistoryClick -> Unit
            FamilyGroupUiEvent.OnBottomDangerActionClick -> {
                _uiState.update { it.copy(showDangerConfirmDialog = true) }
            }
            FamilyGroupUiEvent.OnDismissDangerDialog -> {
                _uiState.update { it.copy(showDangerConfirmDialog = false) }
            }
            FamilyGroupUiEvent.OnConfirmDangerAction -> {
                _uiState.update { it.copy(showDangerConfirmDialog = false) }
                executeDangerAction()
            }
        }
    }

    private fun openAddMemberDialog() {
        val state = _uiState.value
        if (!state.canShowAddMemberControls) return
        _uiState.update { it.copy(addMemberDialog = AddMemberDialogState()) }
    }

    private fun loadContacts() {
        val dialog = _uiState.value.addMemberDialog ?: return
        if (dialog.isLoading || !_uiState.value.canShowAddMemberControls) return
        _uiState.update { it.copy(addMemberDialog = dialog.copy(isLoading = true, errorMessage = null)) }
        contactsJob = viewModelScope.launch {
            when (val result = groupRepository.getContacts()) {
                is NetworkResult.Success -> {
                    _uiState.update { s ->
                        s.copy(
                            addMemberDialog = s.addMemberDialog?.copy(
                                contacts = result.data,
                                isLoading = false
                            )
                        )
                    }
                }
                is NetworkResult.Error -> {
                    _uiState.update { s ->
                        s.copy(
                            addMemberDialog = s.addMemberDialog?.copy(
                                isLoading = false,
                                errorMessage = result.error.userMessage
                            )
                        )
                    }
                }
            }
        }
    }

    private fun handleSearchPhone(query: String) {
        searchJob?.cancel()
        _uiState.update { s ->
            s.copy(addMemberDialog = s.addMemberDialog?.copy(phoneQuery = query, searchResults = emptyList(), errorMessage = null))
        }
        if (invitationPhone(query, partial = true) == null) return
        searchJob = viewModelScope.launch {
            delay(300L)
            when (val result = groupRepository.searchUsersByPhone(query)) {
                is NetworkResult.Success -> {
                    _uiState.update { s ->
                        s.copy(addMemberDialog = s.addMemberDialog?.copy(searchResults = result.data))
                    }
                }
                is NetworkResult.Error -> {
                    _uiState.update { s ->
                        s.copy(addMemberDialog = s.addMemberDialog?.copy(errorMessage = result.error.userMessage))
                    }
                }
            }
        }
    }

    private fun addMemberByUserId(userId: Int) {
        val state = _uiState.value
        val groupId = state.groupId ?: return
        val dialog = state.addMemberDialog ?: return
        // Синхронный guard: повторный тап по тому же кандидату отбрасывается сразу,
        // до launch, иначе уйдёт второй POST /members.
        if (dialog.isLoading) return
        _uiState.update { s ->
            s.copy(addMemberDialog = s.addMemberDialog?.copy(isLoading = true, errorMessage = null))
        }
        viewModelScope.launch {
            when (val result = groupRepository.addMemberByUserId(groupId, userId)) {
                is NetworkResult.Success -> {
                    _uiState.update { it.copy(addMemberDialog = null, statusMessage = "Участник добавлен в группу") }
                }
                is NetworkResult.Error -> {
                    _uiState.update { s ->
                        s.copy(
                            addMemberDialog = s.addMemberDialog?.copy(
                                isLoading = false,
                                errorMessage = result.error.userMessage
                            )
                        )
                    }
                }
            }
        }
    }

    private fun addMemberByPhone() {
        val state = _uiState.value
        val groupId = state.groupId ?: return
        val dialog = state.addMemberDialog ?: return
        if (dialog.isLoading) return
        val phone = invitationPhone(dialog.phoneQuery) ?: return

        _uiState.update { s ->
            s.copy(addMemberDialog = s.addMemberDialog?.copy(isLoading = true, errorMessage = null))
        }
        viewModelScope.launch {
            when (val result = groupRepository.addMemberByPhone(groupId, phone)) {
                is NetworkResult.Success -> {
                    _uiState.update { it.copy(addMemberDialog = null, statusMessage = "Участник добавлен в группу") }
                }
                is NetworkResult.Error -> {
                    _uiState.update { s ->
                        s.copy(
                            addMemberDialog = s.addMemberDialog?.copy(
                                isLoading = false,
                                errorMessage = result.error.userMessage
                            )
                        )
                    }
                }
            }
        }
    }

    private fun openEditMemberDialog(userId: Int) {
        val state = _uiState.value
        if (!state.userRole.isOwner) return
        val member = state.members.find { it.userId == userId } ?: return
        if (member.role.isOwner) return

        val minGb = state.totalTrafficGb?.div(20.0)
        val minMin = state.totalMinutes?.let { ceil(it * 0.05).toInt().coerceAtLeast(1) }

        _uiState.update {
            it.copy(
                editMemberDialog = EditMemberDialogState(
                    member = member,
                    trafficInput = member.currentTrafficLimitGb?.toString().orEmpty(),
                    minutesInput = member.currentMinutesLimit?.toString().orEmpty(),
                    minTrafficGb = minGb,
                    maxTrafficGb = state.totalTrafficGb,
                    minMinutes = minMin,
                    maxMinutes = state.totalMinutes
                )
            )
        }
    }

    private fun saveMemberLimits() {
        val state = _uiState.value
        val groupId = state.groupId ?: return
        val dialog = state.editMemberDialog ?: return
        if (dialog.isSubmitting) return

        if (!state.userRole.isOwner || state.totalTrafficGb == null || state.totalMinutes == null || !dialog.hasChanges) return
        val gbValue = dialog.trafficValue
        val minutesValue = dialog.minutesValue
        if (gbValue == null || minutesValue == null) {
            _uiState.update {
                it.copy(editMemberDialog = dialog.copy(errorMessage = "Введите корректные числовые значения"))
            }
            return
        }

        _uiState.update { it.copy(editMemberDialog = dialog.copy(isSubmitting = true, errorMessage = null)) }
        viewModelScope.launch {
            when (
                val result = groupRepository.updateMemberLimits(
                    groupId = groupId,
                    userId = dialog.member.userId,
                    trafficLimitGb = gbValue.takeUnless { it == dialog.member.currentTrafficLimitGb },
                    minutesLimit = minutesValue.takeUnless { it == dialog.member.currentMinutesLimit }
                )
            ) {
                is NetworkResult.Success -> {
                    val summary = result.data.entries.joinToString("\n") { (resource, change) ->
                        val label = if (resource == ResourceType.TRAFFIC) "Трафик" else "Минуты"
                        when (change) {
                            LimitChange.Applied -> "$label — сохранено"
                            is LimitChange.Rejected -> "$label — отклонено. ${change.reason.orEmpty()}".trim()
                            LimitChange.Unconfirmed -> "$label — сервер не подтвердил изменение"
                        }
                    }
                    val reloadFailed = groupRepository.state.value.error != null
                    val message = if (reloadFailed) "$summary\nНе удалось обновить данные группы." else summary
                    _uiState.update { current ->
                        if (current.groupId != groupId || current.editMemberDialog == null) return@update current
                        if (result.data.values.all { it is LimitChange.Rejected }) {
                            current.copy(editMemberDialog = dialog.copy(isSubmitting = false, errorMessage = message))
                        } else {
                            current.copy(editMemberDialog = null, statusMessage = "${dialog.member.name}\n$message")
                        }
                    }
                }
                is NetworkResult.Error -> {
                    _uiState.update { s ->
                        s.copy(
                            editMemberDialog = s.editMemberDialog?.copy(
                                isSubmitting = false,
                                errorMessage = result.error.userMessage
                            )
                        )
                    }
                }
            }
        }
    }

    private fun excludeEditedMember() {
        val state = _uiState.value
        val groupId = state.groupId ?: return
        val dialog = state.editMemberDialog ?: return
        if (dialog.isSubmitting) return

        viewModelScope.launch {
            _uiState.update { it.copy(editMemberDialog = dialog.copy(isSubmitting = true, errorMessage = null)) }
            when (val result = groupRepository.excludeMember(groupId, dialog.member.userId)) {
                is NetworkResult.Success -> {
                    _uiState.update { it.copy(editMemberDialog = null, statusMessage = refreshStatus("Участник «${dialog.member.name}» исключён из группы")) }
                }
                is NetworkResult.Error -> {
                    _uiState.update { s ->
                        s.copy(
                            editMemberDialog = s.editMemberDialog?.copy(
                                isSubmitting = false,
                                errorMessage = result.error.userMessage
                            )
                        )
                    }
                }
            }
        }
    }

    private fun initiateTransferToEditedMember() {
        val state = _uiState.value
        val groupId = state.groupId ?: return
        val dialog = state.editMemberDialog ?: return
        if (dialog.isSubmitting) return

        viewModelScope.launch {
            _uiState.update { it.copy(editMemberDialog = dialog.copy(isSubmitting = true, errorMessage = null)) }
            when (val result = groupRepository.initiateOwnershipTransfer(groupId, dialog.member.userId)) {
                is NetworkResult.Success -> {
                    _uiState.update { it.copy(editMemberDialog = null, statusMessage = refreshStatus("Запрос на передачу прав отправлен участнику «${dialog.member.name}»")) }
                }
                is NetworkResult.Error -> {
                    _uiState.update { s ->
                        s.copy(
                            editMemberDialog = s.editMemberDialog?.copy(
                                isSubmitting = false,
                                errorMessage = result.error.userMessage
                            )
                        )
                    }
                }
            }
        }
    }

    private fun acceptTransfer() {
        val state = _uiState.value
        val groupId = state.groupId ?: return
        val transferId = state.pendingTransfer?.transferId ?: return
        runGroupAction("Вы стали владельцем семейной группы") {
            groupRepository.acceptOwnershipTransfer(groupId, transferId)
        }
    }

    private fun declineTransfer() {
        val state = _uiState.value
        val groupId = state.groupId ?: return
        val transferId = state.pendingTransfer?.transferId ?: return
        runGroupAction("Запрос на передачу прав отклонён") {
            groupRepository.declineOwnershipTransfer(groupId, transferId)
        }
    }

    private fun cancelTransfer() {
        val state = _uiState.value
        val groupId = state.groupId ?: return
        val transferId = state.pendingTransfer?.transferId ?: return
        runGroupAction("Передача прав отменена") {
            groupRepository.cancelOwnershipTransfer(groupId, transferId)
        }
    }

    private fun refreshStatus(message: String): String = groupRepository.state.value.error?.userMessage ?: message

    private fun executeDangerAction() {
        val state = _uiState.value
        val groupId = state.groupId ?: return
        runGroupAction {
            if (state.userRole.isOwner) groupRepository.disbandGroup(groupId) else groupRepository.leaveGroup(groupId)
        }
    }

    private fun runGroupAction(message: String? = null, action: suspend () -> NetworkResult<*>) {
        if (groupActionInProgress || groupRepository.state.value.isLoading || _uiState.value.isLoading) return
        // Флаг ставим до launch, чтобы синхронно отбрасывать повторные нажатия.
        groupActionInProgress = true
        _uiState.update { it.copy(isLoading = true, statusMessage = null) }
        viewModelScope.launch {
            try {
                val result = action()
                when (result) {
                    is NetworkResult.Success -> {
                        if (message == null) {
                            _effects.tryEmit(FamilyGroupUiEffect.NavigateBackAfterGroupExit)
                        } else {
                            _uiState.update { it.copy(statusMessage = refreshStatus(message)) }
                        }
                    }
                    is NetworkResult.Error -> _uiState.update { it.copy(statusMessage = result.error.userMessage) }
                }
            } finally {
                groupActionInProgress = false
                _uiState.update { it.copy(isLoading = groupRepository.state.value.isLoading) }
            }
        }
    }

    private fun FamilyGroupUiState.withGroup(group: GroupDetail, role: UserRole): FamilyGroupUiState {
        val currentUserId = this.currentUserId
        val totalGb = group.tariffPackage?.totalTrafficGb
        val totalMinutes = group.tariffPackage?.totalMinutes

        val mappedMembers = group.members.mapIndexed { index, member ->
            member.toUiModel(
                index = index,
                currentUserId = currentUserId,
                totalTrafficGb = totalGb,
                totalMinutes = totalMinutes
            )
        }

        return copy(
            groupId = group.groupId,
            groupName = group.name,
            userRole = role,
            maxMembers = group.maxMembers,
            totalTrafficGb = totalGb,
            totalMinutes = totalMinutes,
            members = mappedMembers,
            pendingTransfer = group.transferPending,
            addMemberDialog = addMemberDialog.takeIf { role.isOwner },
            editMemberDialog = editMemberDialog.takeIf { role.isOwner },
            showDangerConfirmDialog = showDangerConfirmDialog && role == userRole
        )
    }

    private fun GroupMember.toUiModel(
        index: Int,
        currentUserId: Int?,
        totalTrafficGb: Double?,
        totalMinutes: Int?
    ): FamilyMemberUiModel {
        val palette = listOf(
            MemberAvatarColor.RED,
            MemberAvatarColor.GREEN,
            MemberAvatarColor.YELLOW,
            MemberAvatarColor.ORANGE
        )
        val initials = name.trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank { "?" }

        val traffic = trafficLimit
        val minutes = minutesLimit

        fun ResourceLimit?.description(max: Double?, unit: String, formatAmount: (Double) -> String): String {
            if (this == null) return "нет данных"
            val text = if (!isPersonalLimitSet || limitValue == max) "общий пакет"
                else "${formatAmount(limitValue)} $unit"
            return if (isBlocked) "$text (доступ заблокирован)" else text
        }
        val limitText = "Трафик: ${traffic.description(totalTrafficGb, "ГБ", ::formatTrafficAmount)}\n" +
            "Минуты: ${minutes.description(totalMinutes?.toDouble(), "мин") { it.toString().removeSuffix(".0") }}"
        val usageText = listOfNotNull(
            traffic?.let { "${formatTrafficAmount(it.usedValue)} ГБ" },
            minutes?.let { "${it.usedValue.toString().removeSuffix(".0")} мин" }
        ).joinToString(" · ", prefix = "Использовано: ")

        val isBlocked = (traffic?.isBlocked == true) || (minutes?.isBlocked == true)
        val accent = when {
            isBlocked -> MetricAccentType.TERTIARY_CORAL
            traffic != null && traffic.isPersonalLimitSet && traffic.usageProgress >= 0.8f ->
                MetricAccentType.PRIMARY_YELLOW
            else -> MetricAccentType.SECONDARY_MINT
        }

        return FamilyMemberUiModel(
            userId = userId,
            initials = initials,
            avatarColor = palette[index % palette.size],
            name = name,
            phoneNumber = phoneNumber,
            role = if (role.isOwner) FamilyMemberRole.OWNER else FamilyMemberRole.MEMBER,
            limitText = limitText,
            usageText = usageText,
            usageAccent = accent,
            isBlocked = isBlocked,
            isCurrentUser = currentUserId != null && userId == currentUserId,
            currentTrafficLimitGb = traffic?.limitValue ?: totalTrafficGb,
            currentMinutesLimit = minutes?.limitValue?.toInt() ?: totalMinutes
        )
    }
}