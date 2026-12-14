package com.example.ishitr_t_mobile_android.ui.main

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.ishitr_t_mobile_android.data.model.InvitableUser
import com.example.ishitr_t_mobile_android.data.model.UserSession
import com.example.ishitr_t_mobile_android.ui.common.InvitationContactsButton
import com.example.ishitr_t_mobile_android.ui.stats.StatsMetricType
import com.example.ishitr_t_mobile_android.ui.theme.AppTheme
import com.example.ishitr_t_mobile_android.ui.theme.IshitrtmobileandroidTheme
import com.example.ishitr_t_mobile_android.ui.theme.TMobileAlertBanner
import com.example.ishitr_t_mobile_android.ui.theme.TMobileCenteredLoadingIndicator
import com.example.ishitr_t_mobile_android.ui.theme.TMobileConfirmDialog
import com.example.ishitr_t_mobile_android.ui.theme.TMobileEmptyStateCard
import com.example.ishitr_t_mobile_android.ui.theme.TMobileFormDialog
import com.example.ishitr_t_mobile_android.ui.theme.TMobileGroupOverviewCard
import com.example.ishitr_t_mobile_android.ui.theme.TMobileMetricCard
import com.example.ishitr_t_mobile_android.ui.theme.TMobilePrimaryButton
import com.example.ishitr_t_mobile_android.ui.theme.TMobileSurfaceCard
import com.example.ishitr_t_mobile_android.ui.theme.TMobileTopBar
import org.koin.androidx.compose.koinViewModel

@Composable
fun MainScreen(
    userSession: UserSession?,
    onAddMember: (Int) -> Unit = {},
    onNavigateToFamily: () -> Unit = {},
    onNavigateToStats: (StatsMetricType) -> Unit = {},
    onLogoutClick: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: MainViewModel = koinViewModel()
) {
    LaunchedEffect(userSession) {
        viewModel.bindSession(userSession)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onResume() }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    MainScreenContent(
        state = uiState,
        onEvent = { event ->
            when (event) {
                MainUiEvent.OnConfirmLogoutClick -> {
                    viewModel.onEvent(event)
                    onLogoutClick()
                }
                MainUiEvent.OnAddFamilyMemberClick -> uiState.familyGroup?.takeIf { it.canShowAddButton(uiState.userRole) }?.let { onAddMember(it.groupId) } ?: Unit
                MainUiEvent.OnOpenFamilyGroupClick,
                MainUiEvent.OnAlertBannerClick -> {
                    if (uiState.hasActiveGroup) onNavigateToFamily()
                }
                is MainUiEvent.OnMetricClick -> {
                    if (uiState.hasActiveGroup) onNavigateToStats(event.metric)
                }
                else -> viewModel.onEvent(event)
            }
        },
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreenContent(
    state: MainUiState,
    onEvent: (MainUiEvent) -> Unit,
    modifier: Modifier = Modifier
) {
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

    state.createGroupDialog?.let { dialogState ->
        CreateGroupDialog(
            state = dialogState,
            onNameChange = { onEvent(MainUiEvent.OnCreateGroupNameChanged(it)) },
            onPhoneQueryChange = { onEvent(MainUiEvent.OnCreateGroupPhoneQueryChanged(it)) },
            onLoadContacts = { onEvent(MainUiEvent.OnLoadContacts) },
            onToggleMember = { onEvent(MainUiEvent.OnToggleCreateGroupMember(it)) },
            onSubmit = { onEvent(MainUiEvent.OnSubmitCreateGroup) },
            onDismiss = { onEvent(MainUiEvent.OnDismissCreateGroupDialog) }
        )
    }

    Scaffold(
        modifier = modifier,
        containerColor = AppTheme.colorScheme.background,
        topBar = {
            TMobileTopBar(
                title = state.topBarTitle,
                avatarLetter = state.avatarLetter,
                actionIcon = Icons.Default.Refresh,
                onProfileClick = { onEvent(MainUiEvent.OnProfileClick) },
                onNotificationsClick = { onEvent(MainUiEvent.OnRefresh) }
            )
        }
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = state.hasActiveGroup && state.isLoading,
            onRefresh = { onEvent(MainUiEvent.OnRefresh) },
            modifier = Modifier.fillMaxSize().padding(innerPadding)
        ) {
            MainScrollContent(state, onEvent)
        }
    }
}

@Composable
private fun MainScrollContent(state: MainUiState, onEvent: (MainUiEvent) -> Unit) {
        Column(
            modifier = Modifier
                .fillMaxSize()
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

            when {
                state.isLoading && !state.hasActiveGroup -> {
                    TMobileCenteredLoadingIndicator()
                }

                state.errorMessage != null && !state.hasActiveGroup -> {
                    TMobileSurfaceCard {
                        Text(
                            text = "Не удалось загрузить данные",
                            style = AppTheme.typography.cardTitle,
                            color = AppTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(AppTheme.dimensions.spacingSmall))
                        Text(
                            text = state.errorMessage,
                            style = AppTheme.typography.authSubtitle,
                            color = AppTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(AppTheme.dimensions.spacingLarge))
                        TMobilePrimaryButton(
                            text = "Повторить",
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onEvent(MainUiEvent.OnRefresh) }
                        )
                    }
                }

                !state.hasActiveGroup -> {
                    TMobileEmptyStateCard(
                        overline = "СЕМЕЙНАЯ ГРУППА",
                        title = "Вы пока не состоите в группе",
                        description = "Создайте семейную группу (от 2 до 4 человек), чтобы делить общий пакет ГБ и минут.",
                        actionLabel = "Создать группу",
                        onAction = { onEvent(MainUiEvent.OnOpenCreateGroupDialog) }
                    )
                }

                else -> {
                    state.familyGroup?.let { group ->
                        TMobileGroupOverviewCard(
                            overline = group.overline.uppercase(),
                            title = group.title,
                            avatarColors = group.memberColors.map { it.toComposeColor() },
                            membersCountText = group.membersCountText,
                            onOpenClick = { onEvent(MainUiEvent.OnOpenFamilyGroupClick) },
                            onAddMemberClick = if (group.canShowAddButton(state.userRole)) {
                                { onEvent(MainUiEvent.OnAddFamilyMemberClick) }
                            } else null
                        )
                        Spacer(modifier = Modifier.height(AppTheme.dimensions.cardSpacing))
                    }

                    state.errorMessage?.let { message ->
                        Text(
                            text = message,
                            style = AppTheme.typography.memberSubtitle,
                            color = AppTheme.colorScheme.error
                        )
                        TextButton(onClick = { onEvent(MainUiEvent.OnRefresh) }, enabled = !state.isLoading) {
                            Text("Повторить", color = AppTheme.colorScheme.primary)
                        }
                    }
                    state.trafficMetric?.let { trafficMetric ->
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
                    }

                    state.minutesMetric?.let { minutesMetric ->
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
                    }

                    state.alertBanner?.let { banner ->
                        TMobileAlertBanner(
                            title = banner.title,
                            subtitle = banner.subtitle,
                            onClick = { onEvent(MainUiEvent.OnAlertBannerClick) }
                        )
                    }
                }
            }
        }
}

@Composable
private fun CreateGroupDialog(
    state: CreateGroupDialogState,
    onNameChange: (String) -> Unit,
    onPhoneQueryChange: (String) -> Unit,
    onLoadContacts: () -> Unit,
    onToggleMember: (InvitableUser) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit
) {
    TMobileFormDialog(
        title = "Новая семейная группа",
        confirmText = if (state.isSubmitting) "Создание..." else "Создать",
        confirmEnabled = state.canSubmit,
        onConfirm = onSubmit,
        onDismiss = onDismiss
    ) {
        OutlinedTextField(
            value = state.groupName,
            onValueChange = onNameChange,
            label = { Text("Название (необязательно)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = state.phoneQuery,
            onValueChange = onPhoneQueryChange,
            label = { Text("Поиск по телефону (+7...)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = "Выберите от 1 до 3 участников (выбрано: ${state.selectedMembers.size})",
            style = AppTheme.typography.memberSubtitle,
            color = AppTheme.colorScheme.onSurfaceVariant
        )

        if (state.phoneQuery.isBlank() && !state.isLoadingContacts && !state.isSubmitting) {
            InvitationContactsButton(onGranted = onLoadContacts)
        }
        if (state.isLoadingContacts && state.phoneQuery.isBlank()) {
            CircularProgressIndicator(color = AppTheme.colorScheme.primary)
        } else if (state.displayedCandidates.isEmpty()) {
            Text(
                text = if (state.phoneQuery.isBlank()) "Можно ввести номер вручную" else "Совпадений пока нет. Введите от 4 цифр после +7",
                style = AppTheme.typography.memberSubtitle,
                color = AppTheme.colorScheme.onSurfaceVariant
            )
        } else {
            state.displayedCandidates.forEach { candidate ->
                val isSelected = state.selectedMembers.any { it.userId == candidate.userId }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleMember(candidate) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = { onToggleMember(candidate) }
                    )
                    Column(modifier = Modifier.padding(start = 8.dp)) {
                        Text(
                            text = candidate.name,
                            style = AppTheme.typography.memberName,
                            color = AppTheme.colorScheme.onSurface
                        )
                        Text(
                            text = candidate.phoneNumber,
                            style = AppTheme.typography.memberSubtitle,
                            color = AppTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        state.errorMessage?.let { error ->
            Text(
                text = error,
                style = AppTheme.typography.warningSubtitle,
                color = AppTheme.colorScheme.error
            )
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
private fun MainScreenGroupPreview() {
    IshitrtmobileandroidTheme(darkTheme = true, dynamicColor = false) {
        MainScreenContent(
            state = MainUiState(isLoading = true, hasActiveGroup = true),
            onEvent = {}
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF1A1A1A, widthDp = 390, heightDp = 844)
@Composable
private fun MainScreenNoGroupPreview() {
    IshitrtmobileandroidTheme(darkTheme = true, dynamicColor = false) {
        MainScreenContent(
            state = MainUiState(isLoading = false, hasActiveGroup = false),
            onEvent = {}
        )
    }
}