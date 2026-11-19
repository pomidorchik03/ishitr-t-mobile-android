package com.example.ishitr_t_mobile_android.ui.family

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import com.example.ishitr_t_mobile_android.ui.main.MemberAvatarColor
import com.example.ishitr_t_mobile_android.ui.main.MetricAccentType
import com.example.ishitr_t_mobile_android.ui.theme.UserRole
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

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

    /**
     * Кнопка добавления участника и свободный слот видны ТОЛЬКО Владельцу, когда в группе < 4 человек.
     */
    val canShowAddMemberControls: Boolean
        get() = userRole.isOwner && !isGroupFull

    /**
     * Заглушка «Превышен лимит участников семейной группы» видна Владельцу при 4 участниках.
     */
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

/**
 * События экрана «Управление группой» (UDF: State Down, Events Up).
 */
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

/**
 * ViewModel экрана «Управление группой» в пакете com.example.ishitr_t_mobile_android.ui.family.
 */
class FamilyGroupViewModel(
    initialRole: UserRole = UserRole.OWNER
) : ViewModel() {

    private val _uiState = MutableStateFlow(FamilyGroupUiState(userRole = initialRole))
    val uiState: StateFlow<FamilyGroupUiState> = _uiState.asStateFlow()

    fun setRole(role: UserRole) {
        _uiState.update { it.copy(userRole = role, statusMessage = null) }
    }

    fun onEvent(event: FamilyGroupUiEvent) {
        when (event) {
            is FamilyGroupUiEvent.OnRoleChanged -> {
                _uiState.update { it.copy(userRole = event.role, statusMessage = null) }
            }
            FamilyGroupUiEvent.OnBackClick -> { }
            FamilyGroupUiEvent.OnAddMemberClick,
            FamilyGroupUiEvent.OnEmptySlotClick -> {
                _uiState.update { current ->
                    if (!current.userRole.isOwner || current.isGroupFull) {
                        current
                    } else {
                        val newMember = FamilyMemberUiModel(
                            id = "child_2",
                            initials = "Р2",
                            avatarColor = MemberAvatarColor.ORANGE,
                            name = "Ребёнок 2",
                            role = FamilyMemberRole.MEMBER,
                            limitText = "Лимит: 5 ГБ (17%) · 100 мин",
                            usageText = "Использовано: 0.9 ГБ · 29 мин",
                            usageAccent = MetricAccentType.SECONDARY_MINT
                        )
                        current.copy(
                            members = current.members + newMember,
                            statusMessage = "Участник «Ребёнок 2» добавлен в группу"
                        )
                    }
                }
            }
            is FamilyGroupUiEvent.OnEditMemberClick -> {
                _uiState.update { current ->
                    if (!current.userRole.isOwner) return@update current
                    val target = current.members.find { it.id == event.memberId }
                    current.copy(
                        statusMessage = "Изменение лимита для «${target?.name.orEmpty()}» (5%–100% или «Не задан»)"
                    )
                }
            }
            is FamilyGroupUiEvent.OnRemoveMemberClick -> {
                _uiState.update { current ->
                    if (!current.userRole.isOwner) return@update current
                    val updated = current.members.filterNot { it.id == event.memberId && !it.role.isOwner }
                    current.copy(
                        members = updated,
                        statusMessage = "Участник исключен, его остаток возвращен в общий пакет группы"
                    )
                }
            }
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
            FamilyGroupUiEvent.OnBottomDangerActionClick -> {
                _uiState.update { current ->
                    val msg = if (current.userRole.isOwner) {
                        "Подтверждение расформирования группы (владелец не может выйти без передачи прав: OWNER_CANNOT_LEAVE)"
                    } else {
                        "Выход из семейной группы (Покинуть группу)"
                    }
                    current.copy(statusMessage = msg)
                }
            }
        }
    }
}