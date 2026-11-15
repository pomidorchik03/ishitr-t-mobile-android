package com.example.ishitr_t_mobile_android.ui.auth

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import com.example.ishitr_t_mobile_android.ui.theme.UserRole
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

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
data class AuthUiState(
    val userRole: UserRole = UserRole.OWNER,
    val topBarTitle: String = "Т-Мобайл",
    val avatarLetter: String = "И",
    val greetingOverline: String = "Добрый день,",
    val greetingTitle: String = "Илья 👋",
    val familyGroup: FamilyGroupUiModel = FamilyGroupUiModel(),

    val ownerTrafficMetric: MetricUiModel = MetricUiModel(
        label = "Интернет (общий пакет группы)",
        mainValue = "12.4",
        suffix = "из 30 ГБ",
        progress = 0.41f,
        accentType = MetricAccentType.PRIMARY_YELLOW,
        statusText = "Хватит до 25 октября",
        statusEmoji = "⚡"
    ),
    val ownerMinutesMetric: MetricUiModel = MetricUiModel(
        label = "Минуты (общий пакет группы)",
        mainValue = "245",
        suffix = "из 600 мин",
        progress = 0.40f,
        accentType = MetricAccentType.SECONDARY_MINT,
        statusText = "Осталось на 18 дней",
        statusEmoji = null
    ),
    val ownerAlertBanner: AlertBannerUiModel? = AlertBannerUiModel(
        title = "Папа использовал 80% лимита",
        subtitle = "Нажмите, чтобы настроить личный и общий пороги"
    ),

    val clientTrafficMetric: MetricUiModel = MetricUiModel(
        label = "Мой интернет (личный лимит)",
        mainValue = "1.8",
        suffix = "осталось из 10 ГБ",
        progress = 0.82f,
        accentType = MetricAccentType.PRIMARY_YELLOW,
        statusText = "Статус: Активен · Хватит до 22 октября",
        statusEmoji = "⚡"
    ),
    val clientMinutesMetric: MetricUiModel = MetricUiModel(
        label = "Мои минуты (личный лимит)",
        mainValue = "126",
        suffix = "осталось из 200 мин",
        progress = 0.37f,
        accentType = MetricAccentType.SECONDARY_MINT,
        statusText = "Свой прогноз: хватит на 19 дней",
        statusEmoji = null
    ),
    val clientAlertBanner: AlertBannerUiModel? = AlertBannerUiModel(
        title = "Вы использовали 82% своего лимита ГБ",
        subtitle = "Нажмите, чтобы настроить свой личный порог уведомлений"
    )
) {
    val activeTrafficMetric: MetricUiModel
        get() = if (userRole.isOwner) ownerTrafficMetric else clientTrafficMetric

    val activeMinutesMetric: MetricUiModel
        get() = if (userRole.isOwner) ownerMinutesMetric else clientMinutesMetric

    val activeAlertBanner: AlertBannerUiModel?
        get() = if (userRole.isOwner) ownerAlertBanner else clientAlertBanner

    val primaryActionButtonText: String
        get() = if (userRole.isOwner) "Управление" else "Моя группа"

    val secondaryActionButtonText: String
        get() = if (userRole.isOwner) "Статистика" else "Моя статистика"
}

@Immutable
data class FamilyGroupUiModel(
    val overline: String = "СЕМЕЙНАЯ ГРУППА",
    val title: String = "Семья Ивановых",
    val membersCount: Int = 3,
    val maxMembers: Int = 4,
    val membersCountText: String = "3 участника",
    val memberColors: List<MemberAvatarColor> = listOf(
        MemberAvatarColor.RED,
        MemberAvatarColor.GREEN,
        MemberAvatarColor.YELLOW
    )
) {
    fun canShowAddButton(role: UserRole): Boolean = role.isOwner && membersCount < maxMembers
}

@Immutable
data class MetricUiModel(
    val label: String,
    val mainValue: String,
    val suffix: String,
    val progress: Float,
    val accentType: MetricAccentType,
    val statusText: String,
    val statusEmoji: String? = null
)

@Immutable
data class AlertBannerUiModel(
    val title: String,
    val subtitle: String
)

sealed interface AuthUiEvent {
    data class OnRoleChanged(val role: UserRole) : AuthUiEvent
    data object OnProfileClick : AuthUiEvent
    data object OnNotificationsClick : AuthUiEvent
    data object OnOpenFamilyGroupClick : AuthUiEvent
    data object OnAddFamilyMemberClick : AuthUiEvent
    data object OnManageClick : AuthUiEvent
    data object OnStatsClick : AuthUiEvent
    data object OnAlertBannerClick : AuthUiEvent
}

class AuthViewModel(
    initialRole: UserRole = UserRole.OWNER
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState(userRole = initialRole))
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun setRole(role: UserRole) {
        _uiState.update { it.copy(userRole = role) }
    }

    fun onEvent(event: AuthUiEvent) {
        when (event) {
            is AuthUiEvent.OnRoleChanged -> {
                _uiState.update { it.copy(userRole = event.role) }
            }
            AuthUiEvent.OnProfileClick -> { }
            AuthUiEvent.OnNotificationsClick -> { }
            AuthUiEvent.OnOpenFamilyGroupClick -> { }
            AuthUiEvent.OnAddFamilyMemberClick -> { }
            AuthUiEvent.OnManageClick -> { }
            AuthUiEvent.OnStatsClick -> { }
            AuthUiEvent.OnAlertBannerClick -> { }
        }
    }
}