package com.example.ishitr_t_mobile_android.ui.family

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ishitr_t_mobile_android.data.network.NetworkResult
import com.example.ishitr_t_mobile_android.data.repository.GroupRepository
import com.example.ishitr_t_mobile_android.ui.main.MemberAvatarColor
import com.example.ishitr_t_mobile_android.ui.main.MetricAccentType
import com.example.ishitr_t_mobile_android.ui.theme.UserRole
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class FamilyMemberRole(val label: String, val isOwner: Boolean) {
    OWNER(label = "Владелец", isOwner = true),
    MEMBER(label = "Участник", isOwner = false)
}

@Immutable
data class FamilyMemberUiModel(
    val id: String,
    val initials: String,
    val avatarColor: MemberAvatarColor,
    val name: String,
    val role: FamilyMemberRole,
    val limitText: String,
    val usageText: String,
    val usageAccent: MetricAccentType,
    val isBlocked: Boolean = false,
    val isCurrentUserForClientRole: Boolean = false
)

@Immutable
data class FamilyGroupUiState(
    val groupId: String = "group_1",
    val userRole: UserRole = UserRole.OWNER,
    val maxMembers: Int = 4,
    val addMemberButtonText: String = "+ Добавить участника",
    val limitExceededStubText: String = "Превышен лимит участников семейной группы",
    val sectionHeader: String = "СОСТАВ ГРУППЫ",
    val members: List<FamilyMemberUiModel> = listOf(
        FamilyMemberUiModel(
            id = "mom",
            initials = "М",
            avatarColor = MemberAvatarColor.RED,
            name = "Мама",
            role = FamilyMemberRole.OWNER,
            limitText = "Лимит: без ограничений",
            usageText = "Использовано: 11.2 ГБ · 198 мин",
            usageAccent = MetricAccentType.SECONDARY_MINT,
            isCurrentUserForClientRole = false
        ),
        FamilyMemberUiModel(
            id = "dad",
            initials = "П",
            avatarColor = MemberAvatarColor.GREEN,
            name = "Папа",
            role = FamilyMemberRole.MEMBER,
            limitText = "Лимит: 10 ГБ (33%) · 200 мин",
            usageText = "Использовано 8.2 ГБ (82%) · 74 мин",
            usageAccent = MetricAccentType.PRIMARY_YELLOW,
            isCurrentUserForClientRole = true
        ),
        FamilyMemberUiModel(
            id = "child_1",
            initials = "Р1",
            avatarColor = MemberAvatarColor.YELLOW,
            name = "Ребёнок 1",
            role = FamilyMemberRole.MEMBER,
            limitText = "Лимит: 5 ГБ (17%) · 100 мин",
            usageText = "Использовано: 2.1 ГБ · 44 мин",
            usageAccent = MetricAccentType.SECONDARY_MINT,
            isCurrentUserForClientRole = false
        )
    ),
    val emptySlotText: String = "+ Свободное место для участника",
    val isLoading: Boolean = false,
    val statusMessage: String? = null
) {
    val topBarTitle: String
        get() = if (userRole.isOwner) "Управление группой" else "Семейная группа"

    val membersCounterLabel: String
        get() = "Участники: "

    val membersCounterValue: String
        get() = "${members.size} из $maxMembers"

    val isGroupFull: Boolean
        get() = members.size >= maxMembers

    val canShowAddMemberControls: Boolean
        get() = userRole.isOwner && !isGroupFull

    val canShowMaxMembersStub: Boolean
        get() = userRole.isOwner && isGroupFull

    val historyRowTitle: String
        get() = if (userRole.isOwner) "История изменений" else "История моих лимитов"

    val settingsRowTitle: String
        get() = "Настройки группы (пороги, права, тариф)"

    val canShowGroupSettings: Boolean
        get() = userRole.isOwner

    val bottomDangerButtonText: String
        get() = if (userRole.isOwner) "Расформировать группу" else "Покинуть группу"
}

sealed interface FamilyGroupUiEvent {
    data class OnRoleChanged(val role: UserRole) : FamilyGroupUiEvent
    data object OnBackClick : FamilyGroupUiEvent
    data object OnAddMemberClick : FamilyGroupUiEvent
    data class OnEditMemberClick(val memberId: String) : FamilyGroupUiEvent
    data class OnRemoveMemberClick(val memberId: String) : FamilyGroupUiEvent
    data object OnEmptySlotClick : FamilyGroupUiEvent
    data object OnHistoryClick : FamilyGroupUiEvent
    data object OnGroupSettingsClick : FamilyGroupUiEvent
    data object OnBottomDangerActionClick : FamilyGroupUiEvent
}

class FamilyGroupViewModel(
    initialRole: UserRole = UserRole.OWNER,
    private val groupRepository: GroupRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(FamilyGroupUiState(userRole = initialRole))
    val uiState: StateFlow<FamilyGroupUiState> = _uiState.asStateFlow()

    init {
        refreshGroup()
    }

    fun setRole(role: UserRole) {
        val roleChanged = _uiState.value.userRole != role
        _uiState.update { it.copy(userRole = role, statusMessage = null) }
        if (roleChanged) {
            refreshGroup()
        }
    }

    fun refreshGroup() {
        val role = _uiState.value.userRole
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            when (val result = groupRepository.getCurrentGroup(viewerRole = role)) {
                is NetworkResult.Success -> {
                    _uiState.update { current ->
                        result.data.copy(
                            userRole = current.userRole,
                            isLoading = false,
                            statusMessage = current.statusMessage
                        )
                    }
                }
                is NetworkResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            statusMessage = result.error.userMessage
                        )
                    }
                }
            }
        }
    }

    fun onEvent(event: FamilyGroupUiEvent) {
        when (event) {
            is FamilyGroupUiEvent.OnRoleChanged -> {
                _uiState.update { it.copy(userRole = event.role, statusMessage = null) }
                refreshGroup()
            }
            FamilyGroupUiEvent.OnBackClick -> Unit
            FamilyGroupUiEvent.OnAddMemberClick,
            FamilyGroupUiEvent.OnEmptySlotClick -> handleAddMember()
            is FamilyGroupUiEvent.OnEditMemberClick -> handleEditMember(event.memberId)
            is FamilyGroupUiEvent.OnRemoveMemberClick -> handleRemoveMember(event.memberId)
            FamilyGroupUiEvent.OnHistoryClick -> {
                _uiState.update { current ->
                    val msg = if (current.userRole.isOwner) {
                        "Полный лог группы: изменения состава, ролей и лимитов всех участников"
                    } else {
                        "Лог участника: история изменений только ваших личных лимитов"
                    }
                    current.copy(statusMessage = msg)
                }
            }
            FamilyGroupUiEvent.OnGroupSettingsClick -> {
                _uiState.update { current ->
                    if (!current.userRole.isOwner) return@update current
                    current.copy(
                        statusMessage = "Настройки Владельца: общий порог, передача прав владения, смена тарифа (BR-23)"
                    )
                }
            }
            FamilyGroupUiEvent.OnBottomDangerActionClick -> handleBottomDangerAction()
        }
    }

    private fun handleAddMember() {
        val current = _uiState.value
        if (!current.userRole.isOwner || current.isGroupFull || current.isLoading) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, statusMessage = null) }
            when (
                val result = groupRepository.addMember(
                    groupId = current.groupId,
                    phone = "+79997778899",
                    name = "Ребёнок 2",
                    viewerRole = current.userRole
                )
            ) {
                is NetworkResult.Success -> {
                    _uiState.update {
                        result.data.copy(
                            userRole = current.userRole,
                            isLoading = false,
                            statusMessage = "Участник добавлен в группу"
                        )
                    }
                }
                is NetworkResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            statusMessage = result.error.userMessage
                        )
                    }
                }
            }
        }
    }

    private fun handleEditMember(memberId: String) {
        val current = _uiState.value
        if (!current.userRole.isOwner || current.isLoading) return
        val target = current.members.find { it.id == memberId }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, statusMessage = null) }
            when (
                val result = groupRepository.setLimit(
                    groupId = current.groupId,
                    memberId = memberId,
                    gbLimit = 12.0,
                    minutesLimit = 250,
                    viewerRole = current.userRole
                )
            ) {
                is NetworkResult.Success -> {
                    _uiState.update {
                        result.data.copy(
                            userRole = current.userRole,
                            isLoading = false,
                            statusMessage = "Лимит для «${target?.name.orEmpty()}» обновлён"
                        )
                    }
                }
                is NetworkResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            statusMessage = result.error.userMessage
                        )
                    }
                }
            }
        }
    }

    private fun handleRemoveMember(memberId: String) {
        val current = _uiState.value
        if (!current.userRole.isOwner || current.isLoading) return
        if (current.members.any { it.id == memberId && it.role.isOwner }) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, statusMessage = null) }
            when (
                val result = groupRepository.removeMember(
                    groupId = current.groupId,
                    memberId = memberId,
                    viewerRole = current.userRole
                )
            ) {
                is NetworkResult.Success -> {
                    _uiState.update {
                        result.data.copy(
                            userRole = current.userRole,
                            isLoading = false,
                            statusMessage = "Участник исключён, его остаток возвращён в общий пакет группы"
                        )
                    }
                }
                is NetworkResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            statusMessage = result.error.userMessage
                        )
                    }
                }
            }
        }
    }

    private fun handleBottomDangerAction() {
        val current = _uiState.value
        if (!current.userRole.isOwner) {
            _uiState.update {
                it.copy(statusMessage = "Выход из семейной группы (Покинуть группу)")
            }
            return
        }
        if (current.isLoading) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, statusMessage = null) }
            when (val result = groupRepository.deleteGroup(groupId = current.groupId)) {
                is NetworkResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            statusMessage = "Группа расформирована"
                        )
                    }
                }
                is NetworkResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            statusMessage = result.error.userMessage
                        )
                    }
                }
            }
        }
    }
}