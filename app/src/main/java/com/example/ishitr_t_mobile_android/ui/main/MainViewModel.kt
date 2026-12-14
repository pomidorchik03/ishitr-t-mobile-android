package com.example.ishitr_t_mobile_android.ui.main

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ishitr_t_mobile_android.data.model.GroupDetail
import com.example.ishitr_t_mobile_android.data.model.InvitableUser
import com.example.ishitr_t_mobile_android.data.model.ResourceType
import com.example.ishitr_t_mobile_android.data.model.UserSession
import com.example.ishitr_t_mobile_android.data.network.NetworkResult
import com.example.ishitr_t_mobile_android.data.repository.GroupRepository
import com.example.ishitr_t_mobile_android.data.repository.invitationPhone
import com.example.ishitr_t_mobile_android.ui.stats.StatsMetricType
import com.example.ishitr_t_mobile_android.ui.theme.UserRole
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.concurrent.TimeUnit

private const val AUTO_REFRESH_INTERVAL_MS = 60_000L

enum class MetricAccentType {
    PRIMARY_YELLOW,
    SECONDARY_MINT,
    TERTIARY_CORAL
}

enum class MemberAvatarColor {
    RED,
    GREEN,
    BLUE,
    YELLOW,
    PURPLE,
    PINK,
    ORANGE,
    BROWN,
    GREY,
    BLACK,
    WHITE
}

@Immutable
data class CreateGroupDialogState(
    val groupName: String = "",
    val phoneQuery: String = "",
    val availableContacts: List<InvitableUser> = emptyList(),
    val searchResults: List<InvitableUser> = emptyList(),
    val selectedMembers: List<InvitableUser> = emptyList(),
    val isLoadingContacts: Boolean = false,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null
) {
    val displayedCandidates: List<InvitableUser>
        get() = if (phoneQuery.isBlank()) availableContacts else searchResults

    val canSubmit: Boolean
        get() = !isSubmitting && selectedMembers.size in 1..3
}

@Immutable
data class MainUiState(
    val userRole: UserRole = UserRole.CLIENT,
    val currentUserId: Int? = null,
    val topBarTitle: String = "Т-Мобайл",
    val avatarLetter: String = "Т",
    val greetingOverline: String = "Добрый день,",
    val greetingTitle: String = "Привет 👋",
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val hasActiveGroup: Boolean = false,
    val familyGroup: FamilyGroupUiModel? = null,
    val trafficMetric: MetricUiModel? = null,
    val minutesMetric: MetricUiModel? = null,
    val alertBanner: AlertBannerUiModel? = null,
    val showLogoutDialog: Boolean = false,
    val createGroupDialog: CreateGroupDialogState? = null
)

@Immutable
data class FamilyGroupUiModel(
    val groupId: Int,
    val overline: String = "СЕМЕЙНАЯ ГРУППА",
    val title: String,
    val membersCount: Int,
    val maxMembers: Int = GroupDetail.MAX_GROUP_MEMBERS,
    val membersCountText: String,
    val memberColors: List<MemberAvatarColor>
) {
    fun canShowAddButton(role: UserRole): Boolean = role.isOwner && membersCount < maxMembers
}

@Immutable
data class MetricUiModel(
    val label: String,
    val mainValue: String,
    val suffix: String,
    val progress: Float?,
    val accentType: MetricAccentType,
    val statusText: String,
    val statusEmoji: String? = null
)

@Immutable
data class AlertBannerUiModel(
    val title: String,
    val subtitle: String
)

sealed interface MainUiEvent {
    data object OnRefresh : MainUiEvent
    data object OnProfileClick : MainUiEvent
    data object OnDismissLogoutDialog : MainUiEvent
    data object OnConfirmLogoutClick : MainUiEvent
    data object OnNotificationsClick : MainUiEvent
    data object OnOpenFamilyGroupClick : MainUiEvent
    data object OnAddFamilyMemberClick : MainUiEvent
    data class OnMetricClick(val metric: StatsMetricType) : MainUiEvent
    data object OnAlertBannerClick : MainUiEvent

    data object OnOpenCreateGroupDialog : MainUiEvent
    data object OnLoadContacts : MainUiEvent
    data object OnDismissCreateGroupDialog : MainUiEvent
    data class OnCreateGroupNameChanged(val value: String) : MainUiEvent
    data class OnCreateGroupPhoneQueryChanged(val value: String) : MainUiEvent
    data class OnToggleCreateGroupMember(val user: InvitableUser) : MainUiEvent
    data object OnSubmitCreateGroup : MainUiEvent
}

class MainViewModel(
    private val groupRepository: GroupRepository,
    private val nowMillis: () -> Long = { TimeUnit.NANOSECONDS.toMillis(System.nanoTime()) }
) : ViewModel() {

    private val _uiState = MutableStateFlow(MainUiState())
    private var lastRefresh = nowMillis()
    private var refreshJob: Job? = null
    val uiState: StateFlow<MainUiState> = combine(_uiState, groupRepository.state) { local, current ->
        // При смене аккаунта профиль и снимок группы могут прийти в разном порядке.
        if (local.currentUserId == null || current.userId != local.currentUserId) {
            MainUiState()
        } else {
            val group = current.group ?: return@combine local.copy(
                isLoading = current.isLoading, errorMessage = current.error?.userMessage
            )
            local.withGroup(group, current.role).copy(
                isLoading = current.isLoading,
                errorMessage = current.error?.let { "Не удалось обновить группу. Показаны последние данные." }
            )
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, MainUiState())

    init {
        viewModelScope.launch {
            val userIds = _uiState.map { it.currentUserId }.distinctUntilChanged()
            combine(groupRepository.state, userIds) { current, userId ->
                current.snapshotId.takeIf {
                    userId != null && current.userId == userId && current.group != null &&
                        !current.isLoading && current.error == null
                }
            }.distinctUntilChanged().collect { snapshotId ->
                if (snapshotId != null) lastRefresh = nowMillis()
            }
        }
    }

    fun onResume() {
        if (nowMillis() - lastRefresh >= AUTO_REFRESH_INTERVAL_MS) refresh()
    }

    private fun refresh() {
        val userId = _uiState.value.currentUserId ?: return
        val current = groupRepository.state.value
        if (current.userId != userId || current.isLoading || refreshJob?.isActive == true || uiState.value.isLoading) return
        lastRefresh = nowMillis()
        refreshJob = viewModelScope.launch { groupRepository.refresh() }
    }

    fun bindSession(session: UserSession?) {
        val displayName = session?.user?.name?.trim().orEmpty()
        val avatarLetter = displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "Т"
        val greeting = if (displayName.isNotEmpty()) "$displayName 👋" else "Привет 👋"

        _uiState.update {
            val local = if (it.currentUserId == session?.user?.userId) it else MainUiState()
            local.copy(
                currentUserId = session?.user?.userId,
                avatarLetter = avatarLetter,
                greetingTitle = greeting
            )
        }
    }

    fun onEvent(event: MainUiEvent) {
        when (event) {
            MainUiEvent.OnRefresh -> refresh()
            MainUiEvent.OnProfileClick -> {
                _uiState.update { it.copy(showLogoutDialog = true) }
            }
            MainUiEvent.OnDismissLogoutDialog,
            MainUiEvent.OnConfirmLogoutClick -> {
                _uiState.update { it.copy(showLogoutDialog = false) }
            }
            MainUiEvent.OnOpenCreateGroupDialog -> _uiState.update { it.copy(createGroupDialog = CreateGroupDialogState()) }
            MainUiEvent.OnLoadContacts -> loadContacts()
            MainUiEvent.OnDismissCreateGroupDialog -> {
                contactsJob?.cancel()
                searchJob?.cancel()
                _uiState.update { it.copy(createGroupDialog = null) }
            }
            is MainUiEvent.OnCreateGroupNameChanged -> {
                _uiState.update { state ->
                    state.copy(
                        createGroupDialog = state.createGroupDialog?.copy(
                            groupName = event.value.take(100),
                            errorMessage = null
                        )
                    )
                }
            }
            is MainUiEvent.OnCreateGroupPhoneQueryChanged -> handleCreateGroupPhoneSearch(event.value)
            is MainUiEvent.OnToggleCreateGroupMember -> toggleSelectedMember(event.user)
            MainUiEvent.OnSubmitCreateGroup -> submitCreateGroup()
            else -> Unit
        }
    }

    private var contactsJob: Job? = null

    private fun loadContacts() {
        val dialog = _uiState.value.createGroupDialog ?: return
        if (dialog.isLoadingContacts || dialog.isSubmitting) return
        _uiState.update { it.copy(createGroupDialog = dialog.copy(isLoadingContacts = true, errorMessage = null)) }
        contactsJob = viewModelScope.launch {
            when (val result = groupRepository.getContacts()) {
                is NetworkResult.Success -> {
                    _uiState.update { state ->
                        state.copy(
                            createGroupDialog = state.createGroupDialog?.copy(
                                availableContacts = result.data,
                                isLoadingContacts = false
                            )
                        )
                    }
                }
                is NetworkResult.Error -> {
                    _uiState.update { state ->
                        state.copy(
                            createGroupDialog = state.createGroupDialog?.copy(
                                isLoadingContacts = false,
                                errorMessage = result.error.userMessage
                            )
                        )
                    }
                }
            }
        }
    }

    private var searchJob: Job? = null

    private fun handleCreateGroupPhoneSearch(query: String) {
        searchJob?.cancel()
        _uiState.update { state ->
            state.copy(
                createGroupDialog = state.createGroupDialog?.copy(
                    phoneQuery = query,
                    searchResults = emptyList(),
                    errorMessage = null
                )
            )
        }
        if (invitationPhone(query, partial = true) == null) return
        searchJob = viewModelScope.launch {
            delay(300L)
            when (val result = groupRepository.searchUsersByPhone(query)) {
                is NetworkResult.Success -> {
                    _uiState.update { state ->
                        state.copy(
                            createGroupDialog = state.createGroupDialog?.copy(
                                searchResults = result.data
                            )
                        )
                    }
                }
                is NetworkResult.Error -> {
                    _uiState.update { state ->
                        state.copy(
                            createGroupDialog = state.createGroupDialog?.copy(
                                errorMessage = result.error.userMessage
                            )
                        )
                    }
                }
            }
        }
    }

    private fun toggleSelectedMember(user: InvitableUser) {
        _uiState.update { state ->
            val dialog = state.createGroupDialog ?: return@update state
            val exists = dialog.selectedMembers.any { it.userId == user.userId }
            val updated = if (exists) {
                dialog.selectedMembers.filterNot { it.userId == user.userId }
            } else if (dialog.selectedMembers.size < 3) {
                dialog.selectedMembers + user
            } else {
                dialog.selectedMembers
            }
            state.copy(
                createGroupDialog = dialog.copy(selectedMembers = updated, errorMessage = null)
            )
        }
    }

    private fun submitCreateGroup() {
        val dialog = _uiState.value.createGroupDialog ?: return
        if (!dialog.canSubmit) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(createGroupDialog = dialog.copy(isSubmitting = true, errorMessage = null))
            }
            when (
                val result = groupRepository.createGroup(
                    name = dialog.groupName,
                    memberIds = dialog.selectedMembers.map { it.userId }
                )
            ) {
                is NetworkResult.Success -> {
                    _uiState.update { it.copy(createGroupDialog = null) }
                }
                is NetworkResult.Error -> {
                    _uiState.update { state ->
                        state.copy(
                            createGroupDialog = state.createGroupDialog?.copy(
                                isSubmitting = false,
                                errorMessage = result.error.userMessage
                            )
                        )
                    }
                }
            }
        }
    }

    private fun MainUiState.withGroup(group: GroupDetail, role: UserRole): MainUiState {
        val currentUserId = this.currentUserId
        val palette = listOf(
            MemberAvatarColor.RED,
            MemberAvatarColor.GREEN,
            MemberAvatarColor.YELLOW,
            MemberAvatarColor.ORANGE
        )

        val familyCard = FamilyGroupUiModel(
            groupId = group.groupId,
            title = group.name,
            membersCount = group.memberCount,
            maxMembers = group.maxMembers,
            membersCountText = formatMembersCount(group.memberCount),
            memberColors = group.members.indices.map { palette[it % palette.size] }
        )

        val trafficMetric = group.sharedBalanceMetric(ResourceType.TRAFFIC, role)
        val minutesMetric = group.sharedBalanceMetric(ResourceType.MINUTES, role)

        val alertBanner = buildAlertBanner(group, role, currentUserId)

        return copy(
            userRole = role,
            hasActiveGroup = true,
            familyGroup = familyCard,
            trafficMetric = trafficMetric,
            minutesMetric = minutesMetric,
            alertBanner = alertBanner
        )
    }

    private fun buildAlertBanner(
        group: GroupDetail,
        role: UserRole,
        currentUserId: Int?
    ): AlertBannerUiModel? {
        val transfer = group.transferPending
        if (transfer != null && transfer.toUserId == currentUserId) {
            return AlertBannerUiModel(
                title = "Вам передают права владельца",
                subtitle = "Откройте раздел «Семья», чтобы принять или отклонить запрос"
            )
        }

        if (role.isOwner) {
            val highUsageMember = group.members.firstOrNull { member ->
                val traffic = member.trafficLimit
                traffic != null && (traffic.isBlocked || (traffic.isPersonalLimitSet && traffic.usageProgress >= 0.8f))
            }
            if (highUsageMember != null) {
                val pct = ((highUsageMember.trafficLimit?.usageProgress ?: 0f) * 100).toInt()
                return AlertBannerUiModel(
                    title = "${highUsageMember.name} использовал(а) $pct% лимита",
                    subtitle = "Нажмите, чтобы скорректировать лимиты в управлении группой"
                )
            }
        } else {
            val selfTraffic = group.members.find { it.userId == currentUserId }?.trafficLimit
            if (selfTraffic != null && (selfTraffic.isBlocked || (selfTraffic.isPersonalLimitSet && selfTraffic.usageProgress >= 0.8f))) {
                val pct = (selfTraffic.usageProgress * 100).toInt()
                return AlertBannerUiModel(
                    title = "Вы использовали $pct% своего лимита ГБ",
                    subtitle = if (selfTraffic.isBlocked) {
                        "Доступ ограничен до обновления лимита владельцем"
                    } else {
                        "Обратите внимание на остаток до конца периода"
                    }
                )
            }
        }
        return null
    }
}

private fun formatMembersCount(count: Int): String = when {
    count % 10 == 1 && count % 100 != 11 -> "$count участник"
    count % 10 in 2..4 && count % 100 !in 12..14 -> "$count участника"
    else -> "$count участников"
}

internal fun formatRussianDate(isoDateTime: String): String {
    val datePart = isoDateTime.substringBefore("T")
    return runCatching {
        val date = LocalDate.parse(datePart)
        val months = listOf(
            "января", "февраля", "марта", "апреля", "мая", "июня",
            "июля", "августа", "сентября", "октября", "ноября", "декабря"
        )
        "${date.dayOfMonth} ${months[date.monthValue - 1]}"
    }.getOrDefault(datePart)
}