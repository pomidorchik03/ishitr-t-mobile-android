package com.example.ishitr_t_mobile_android.ui.main

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import com.example.ishitr_t_mobile_android.ui.stats.StatsMetricType
import com.example.ishitr_t_mobile_android.ui.theme.AppTheme
import com.example.ishitr_t_mobile_android.ui.theme.IshitrtmobileandroidTheme
import com.example.ishitr_t_mobile_android.ui.theme.TMobileAddAvatarButton
import com.example.ishitr_t_mobile_android.ui.theme.TMobileAlertBanner
import com.example.ishitr_t_mobile_android.ui.theme.TMobileConfirmDialog
import com.example.ishitr_t_mobile_android.ui.theme.TMobileMetricCard
import com.example.ishitr_t_mobile_android.ui.theme.TMobileOverlappingAvatars
import com.example.ishitr_t_mobile_android.ui.theme.TMobilePrimaryButton
import com.example.ishitr_t_mobile_android.ui.theme.TMobileRoleSwitcherBar
import com.example.ishitr_t_mobile_android.ui.theme.TMobileSecondaryButton
import com.example.ishitr_t_mobile_android.ui.theme.TMobileSurfaceCard
import com.example.ishitr_t_mobile_android.ui.theme.TMobileTopBar
import com.example.ishitr_t_mobile_android.ui.theme.UserRole
import org.koin.androidx.compose.koinViewModel

@Composable
fun MainScreen(
    userRole: UserRole = UserRole.OWNER,
    onRoleChange: (UserRole) -> Unit = {},
    viewModel: MainViewModel = koinViewModel(),
    onNavigateToFamily: () -> Unit = {},
    onNavigateToStats: (StatsMetricType) -> Unit = {},
    onLogoutClick: () -> Unit = {}
) {
    LaunchedEffect(userRole) {
        viewModel.setRole(userRole)
    }

    val uiState by viewModel.uiState.collectAsState()

    MainScreenContent(
        state = uiState,
        onEvent = { event ->
            when (event) {
                is MainUiEvent.OnRoleChanged -> {
                    viewModel.onEvent(event)
                    onRoleChange(event.role)
                }
                MainUiEvent.OnConfirmLogoutClick -> {
                    viewModel.onEvent(event)
                    onLogoutClick()
                }
                MainUiEvent.OnOpenFamilyGroupClick,
                MainUiEvent.OnManageClick -> onNavigateToFamily()
                is MainUiEvent.OnMetricClick -> onNavigateToStats(event.metric)
                MainUiEvent.OnStatsClick -> onNavigateToStats(StatsMetricType.GIGABYTES)
                else -> viewModel.onEvent(event)
            }
        }
    )
}

@Composable
fun MainScreenContent(
    state: MainUiState,
    onEvent: (MainUiEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val trafficMetric = state.activeTrafficMetric
    val minutesMetric = state.activeMinutesMetric
    val alertBanner = state.activeAlertBanner

    if (state.showLogoutDialog) {
        TMobileConfirmDialog(
            title = "Выйти из аккаунта?",
            message = "Данные локального хранилища будут очищены.",
            confirmText = "Выйти",
            dismissText = "Отмена",
            isDestructive = true,
            onConfirm = { onEvent(MainUiEvent.OnConfirmLogoutClick) },
            onDismiss = { onEvent(MainUiEvent.OnDismissLogoutDialog) }
        )
    }

    Scaffold(
        modifier = modifier,
        containerColor = AppTheme.colorScheme.background,
        topBar = {
            Column {
                TMobileTopBar(
                    title = state.topBarTitle,
                    avatarLetter = state.avatarLetter,
                    onProfileClick = { onEvent(MainUiEvent.OnProfileClick) },
                    onNotificationsClick = { onEvent(MainUiEvent.OnNotificationsClick) }
                )
                TMobileRoleSwitcherBar(
                    currentRole = state.userRole,
                    onRoleSelected = { onEvent(MainUiEvent.OnRoleChanged(it)) }
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(
                    horizontal = AppTheme.dimensions.screenPaddingHorizontal,
                    vertical = AppTheme.dimensions.screenPaddingVertical
                )
        ) {
            MainGreetingSection(
                overline = state.greetingOverline,
                title = state.greetingTitle
            )

            MainFamilyGroupCard(
                familyGroup = state.familyGroup,
                userRole = state.userRole,
                onOpenClick = { onEvent(MainUiEvent.OnOpenFamilyGroupClick) },
                onAddMemberClick = { onEvent(MainUiEvent.OnAddFamilyMemberClick) }
            )

            Spacer(modifier = Modifier.height(AppTheme.dimensions.cardSpacing))

            TMobileMetricCard(
                label = trafficMetric.label,
                mainValue = trafficMetric.mainValue,
                suffix = trafficMetric.suffix,
                progress = trafficMetric.progress,
                accentColor = trafficMetric.accentType.toComposeColor(),
                statusText = trafficMetric.statusText,
                statusPrefixEmoji = trafficMetric.statusEmoji,
                onClick = { onEvent(MainUiEvent.OnMetricClick(StatsMetricType.GIGABYTES)) }
            )

            Spacer(modifier = Modifier.height(AppTheme.dimensions.cardSpacing))

            TMobileMetricCard(
                label = minutesMetric.label,
                mainValue = minutesMetric.mainValue,
                suffix = minutesMetric.suffix,
                progress = minutesMetric.progress,
                accentColor = minutesMetric.accentType.toComposeColor(),
                statusText = minutesMetric.statusText,
                statusPrefixEmoji = minutesMetric.statusEmoji,
                onClick = { onEvent(MainUiEvent.OnMetricClick(StatsMetricType.MINUTES)) }
            )

            Spacer(modifier = Modifier.height(AppTheme.dimensions.cardSpacing))

            alertBanner?.let { banner ->
                TMobileAlertBanner(
                    title = banner.title,
                    subtitle = banner.subtitle,
                    onClick = { onEvent(MainUiEvent.OnAlertBannerClick) }
                )
            }
        }
    }
}

@Composable
private fun MainGreetingSection(
    overline: String,
    title: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                top = AppTheme.dimensions.spacingLarge,
                bottom = AppTheme.dimensions.spacingExtraLarge
            )
    ) {
        Text(
            text = overline,
            style = AppTheme.typography.greetingOverline,
            color = AppTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(AppTheme.dimensions.spacingTiny))
        Text(
            text = title,
            style = AppTheme.typography.greetingTitle,
            color = AppTheme.colorScheme.onBackground
        )
    }
}

@Composable
private fun MainFamilyGroupCard(
    familyGroup: FamilyGroupUiModel,
    userRole: UserRole,
    onOpenClick: () -> Unit,
    onAddMemberClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    TMobileSurfaceCard(
        modifier = modifier.heightIn(min = AppTheme.dimensions.familyCardMinHeight),
        innerPadding = AppTheme.dimensions.familyCardInnerPadding,
        onClick = onOpenClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = AppTheme.dimensions.familyCardMinHeight - AppTheme.dimensions.familyCardInnerPadding * 2),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = familyGroup.overline.uppercase(),
                    style = AppTheme.typography.cardOverline,
                    color = AppTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(AppTheme.dimensions.spacingExtraSmall))
                Text(
                    text = familyGroup.title,
                    style = AppTheme.typography.cardTitle,
                    color = AppTheme.colorScheme.onSurface
                )
            }

            Spacer(modifier = Modifier.height(AppTheme.dimensions.spacingLarge))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TMobileOverlappingAvatars(
                    avatarColors = familyGroup.memberColors.map { it.toComposeColor() },
                    showAddButton = familyGroup.canShowAddButton(userRole)
                )

                Spacer(modifier = Modifier.width(AppTheme.dimensions.spacingMedium))

                Text(
                    text = familyGroup.membersCountText,
                    style = AppTheme.typography.greetingOverline.copy(fontWeight = FontWeight.Medium),
                    color = AppTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
@ReadOnlyComposable
private fun MetricAccentType.toComposeColor(): Color = when (this) {
    MetricAccentType.PRIMARY_YELLOW -> AppTheme.colorScheme.primary
    MetricAccentType.SECONDARY_MINT -> AppTheme.colorScheme.secondary
    MetricAccentType.TERTIARY_CORAL -> AppTheme.colorScheme.tertiary
}

@Composable
@ReadOnlyComposable
fun MemberAvatarColor.toComposeColor(): Color = when (this) {
    MemberAvatarColor.RED -> AppTheme.extendedColors.memberRed
    MemberAvatarColor.GREEN -> AppTheme.extendedColors.memberGreen
    MemberAvatarColor.BLUE -> AppTheme.extendedColors.memberBlue
    MemberAvatarColor.YELLOW -> AppTheme.extendedColors.memberYellow
    MemberAvatarColor.PURPLE -> AppTheme.extendedColors.memberPurple
    MemberAvatarColor.PINK -> AppTheme.extendedColors.memberPink
    MemberAvatarColor.ORANGE -> AppTheme.extendedColors.memberOrange
    MemberAvatarColor.BROWN -> AppTheme.extendedColors.memberBrown
    MemberAvatarColor.GREY -> AppTheme.extendedColors.memberGrey
    MemberAvatarColor.BLACK -> AppTheme.extendedColors.memberBlack
    MemberAvatarColor.WHITE -> AppTheme.extendedColors.memberWhite
}

@Preview(showBackground = true, backgroundColor = 0xFF1A1A1A, widthDp = 390, heightDp = 844)
@Composable
private fun MainScreenOwnerPreview() {
    IshitrtmobileandroidTheme(darkTheme = true, dynamicColor = false) {
        MainScreenContent(
            state = MainUiState(userRole = UserRole.OWNER),
            onEvent = {}
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF1A1A1A, widthDp = 390, heightDp = 844)
@Composable
private fun MainScreenClientPreview() {
    IshitrtmobileandroidTheme(darkTheme = true, dynamicColor = false) {
        MainScreenContent(
            state = MainUiState(userRole = UserRole.CLIENT),
            onEvent = {}
        )
    }
}