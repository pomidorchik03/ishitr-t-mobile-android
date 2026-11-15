package com.example.ishitr_t_mobile_android.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import com.example.ishitr_t_mobile_android.ui.theme.AppTheme
import com.example.ishitr_t_mobile_android.ui.theme.IshitrtmobileandroidTheme
import com.example.ishitr_t_mobile_android.ui.theme.TMobileAlertBanner
import com.example.ishitr_t_mobile_android.ui.theme.TMobileMetricCard
import com.example.ishitr_t_mobile_android.ui.theme.TMobileOverlappingAvatars
import com.example.ishitr_t_mobile_android.ui.theme.TMobilePrimaryButton
import com.example.ishitr_t_mobile_android.ui.theme.TMobileRoleSwitcherBar
import com.example.ishitr_t_mobile_android.ui.theme.TMobileSecondaryButton
import com.example.ishitr_t_mobile_android.ui.theme.TMobileSurfaceCard
import com.example.ishitr_t_mobile_android.ui.theme.TMobileTopBar
import com.example.ishitr_t_mobile_android.ui.theme.UserRole

@Composable
fun AuthScreen(
    userRole: UserRole = UserRole.OWNER,
    onRoleChange: (UserRole) -> Unit = {},
    viewModel: AuthViewModel = remember { AuthViewModel(initialRole = userRole) },
    onNavigateToFamily: () -> Unit = {},
    onNavigateToStats: () -> Unit = {}
) {
    LaunchedEffect(userRole) {
        viewModel.setRole(userRole)
    }

    val uiState by viewModel.uiState.collectAsState()

    AuthScreenContent(
        state = uiState,
        onEvent = { event ->
            when (event) {
                is AuthUiEvent.OnRoleChanged -> {
                    viewModel.onEvent(event)
                    onRoleChange(event.role)
                }
                AuthUiEvent.OnOpenFamilyGroupClick,
                AuthUiEvent.OnManageClick -> onNavigateToFamily()
                AuthUiEvent.OnStatsClick -> onNavigateToStats()
                else -> viewModel.onEvent(event)
            }
        }
    )
}

@Composable
fun AuthScreenContent(
    state: AuthUiState,
    onEvent: (AuthUiEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val trafficMetric = state.activeTrafficMetric
    val minutesMetric = state.activeMinutesMetric
    val alertBanner = state.activeAlertBanner

    Scaffold(
        modifier = modifier,
        containerColor = AppTheme.colorScheme.background,
        topBar = {
            Column {
                TMobileTopBar(
                    title = state.topBarTitle,
                    avatarLetter = state.avatarLetter,
                    onProfileClick = { onEvent(AuthUiEvent.OnProfileClick) },
                    onNotificationsClick = { onEvent(AuthUiEvent.OnNotificationsClick) }
                )
                TMobileRoleSwitcherBar(
                    currentRole = state.userRole,
                    onRoleSelected = { onEvent(AuthUiEvent.OnRoleChanged(it)) }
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
            AuthGreetingSection(
                overline = state.greetingOverline,
                title = state.greetingTitle
            )

            AuthFamilyGroupCard(
                familyGroup = state.familyGroup,
                userRole = state.userRole,
                onOpenClick = { onEvent(AuthUiEvent.OnOpenFamilyGroupClick) },
                onAddMemberClick = { onEvent(AuthUiEvent.OnAddFamilyMemberClick) }
            )

            Spacer(modifier = Modifier.height(AppTheme.dimensions.cardSpacing))

            TMobileMetricCard(
                label = trafficMetric.label,
                mainValue = trafficMetric.mainValue,
                suffix = trafficMetric.suffix,
                progress = trafficMetric.progress,
                accentColor = trafficMetric.accentType.toComposeColor(),
                statusText = trafficMetric.statusText,
                statusPrefixEmoji = trafficMetric.statusEmoji
            )

            Spacer(modifier = Modifier.height(AppTheme.dimensions.cardSpacing))

            TMobileMetricCard(
                label = minutesMetric.label,
                mainValue = minutesMetric.mainValue,
                suffix = minutesMetric.suffix,
                progress = minutesMetric.progress,
                accentColor = minutesMetric.accentType.toComposeColor(),
                statusText = minutesMetric.statusText,
                statusPrefixEmoji = minutesMetric.statusEmoji
            )

            Spacer(modifier = Modifier.height(AppTheme.dimensions.cardSpacing))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AppTheme.dimensions.cardSpacing)
            ) {
                TMobilePrimaryButton(
                    text = state.primaryActionButtonText,
                    modifier = Modifier.weight(1f),
                    onClick = { onEvent(AuthUiEvent.OnManageClick) }
                )
                TMobileSecondaryButton(
                    text = state.secondaryActionButtonText,
                    modifier = Modifier.weight(1f),
                    onClick = { onEvent(AuthUiEvent.OnStatsClick) }
                )
            }

            alertBanner?.let { banner ->
                Spacer(modifier = Modifier.height(AppTheme.dimensions.cardSpacing))
                TMobileAlertBanner(
                    title = banner.title,
                    subtitle = banner.subtitle,
                    onClick = { onEvent(AuthUiEvent.OnAlertBannerClick) }
                )
            }
        }
    }
}

@Composable
private fun AuthGreetingSection(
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
private fun AuthFamilyGroupCard(
    familyGroup: FamilyGroupUiModel,
    userRole: UserRole,
    onOpenClick: () -> Unit,
    onAddMemberClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    TMobileSurfaceCard(
        modifier = modifier,
        innerPadding = AppTheme.dimensions.familyCardInnerPadding
    ) {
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
        Spacer(modifier = Modifier.height(AppTheme.dimensions.spacingLarge))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TMobileOverlappingAvatars(
                avatarColors = familyGroup.memberColors.map { it.toComposeColor() },
                showAddButton = familyGroup.canShowAddButton(userRole),
                onAddClick = if (userRole.isOwner) onAddMemberClick else null
            )

            Spacer(modifier = Modifier.width(AppTheme.dimensions.spacingSmall))

            Text(
                text = familyGroup.membersCountText,
                style = AppTheme.typography.greetingOverline.copy(fontWeight = FontWeight.Medium),
                color = AppTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.weight(1f))

            TMobilePrimaryButton(
                text = "Открыть",
                isCompact = true,
                onClick = onOpenClick
            )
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
private fun AuthScreenOwnerPreview() {
    IshitrtmobileandroidTheme(darkTheme = true, dynamicColor = false) {
        AuthScreenContent(
            state = AuthUiState(userRole = UserRole.OWNER),
            onEvent = {}
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF1A1A1A, widthDp = 390, heightDp = 844)
@Composable
private fun AuthScreenClientPreview() {
    IshitrtmobileandroidTheme(darkTheme = true, dynamicColor = false) {
        AuthScreenContent(
            state = AuthUiState(userRole = UserRole.CLIENT),
            onEvent = {}
        )
    }
}