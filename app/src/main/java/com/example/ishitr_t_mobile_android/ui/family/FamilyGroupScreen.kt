package com.example.ishitr_t_mobile_android.ui.family

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ishitr_t_mobile_android.data.model.InvitableUser
import com.example.ishitr_t_mobile_android.ui.common.InvitationContactsButton
import com.example.ishitr_t_mobile_android.ui.common.formatTrafficAmount
import com.example.ishitr_t_mobile_android.ui.main.MemberAvatarColor
import com.example.ishitr_t_mobile_android.ui.main.MetricAccentType
import com.example.ishitr_t_mobile_android.ui.main.toComposeColor
import com.example.ishitr_t_mobile_android.ui.theme.AppTheme
import com.example.ishitr_t_mobile_android.ui.theme.TMobileAlertBanner
import com.example.ishitr_t_mobile_android.ui.theme.TMobileBackTopBar
import com.example.ishitr_t_mobile_android.ui.theme.TMobileCenteredLoadingIndicator
import com.example.ishitr_t_mobile_android.ui.theme.TMobileConfirmDialog
import com.example.ishitr_t_mobile_android.ui.theme.TMobileDangerButton
import com.example.ishitr_t_mobile_android.ui.theme.TMobileDashedEmptySlotCard
import com.example.ishitr_t_mobile_android.ui.theme.TMobileFamilyMemberCard
import com.example.ishitr_t_mobile_android.ui.theme.TMobileFormDialog
import com.example.ishitr_t_mobile_android.ui.theme.TMobileMemberCardAvatar
import com.example.ishitr_t_mobile_android.ui.theme.TMobileMemberUsage
import com.example.ishitr_t_mobile_android.ui.theme.TMobileMenuRowCard
import com.example.ishitr_t_mobile_android.ui.theme.TMobilePrimaryButton
import com.example.ishitr_t_mobile_android.ui.theme.TMobileSecondaryButton
import com.example.ishitr_t_mobile_android.ui.theme.TMobileSectionTitle
import com.example.ishitr_t_mobile_android.ui.theme.TMobileSurfaceCard
import com.example.ishitr_t_mobile_android.ui.theme.UserRole
import org.koin.androidx.compose.koinViewModel

@Composable
fun FamilyGroupScreen(
    onAddMember: (Int) -> Unit = {},
    onEditMember: (Int, Int) -> Unit = { _, _ -> },
    onBackClick: () -> Unit = {},
    onNavigateToStats: () -> Unit = {},
    onNavigateToHistory: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: FamilyGroupViewModel = koinViewModel()
) {
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                FamilyGroupUiEffect.NavigateBackAfterGroupExit -> onBackClick()
            }
        }
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    FamilyGroupScreenContent(
        state = uiState,
        onEvent = { event ->
            when (event) {
                FamilyGroupUiEvent.OnBackClick -> onBackClick()
                FamilyGroupUiEvent.OnGroupStatsClick -> onNavigateToStats()
                FamilyGroupUiEvent.OnHistoryClick -> onNavigateToHistory()
                FamilyGroupUiEvent.OnEmptySlotClick -> if (uiState.canShowAddMemberControls) uiState.groupId?.let(onAddMember)
                is FamilyGroupUiEvent.OnEditMemberClick -> if (uiState.userRole.isOwner) uiState.groupId?.let { onEditMember(it, event.userId) }
                else -> viewModel.onEvent(event)
            }
        },
        modifier = modifier
    )
}

@Composable
fun FamilyGroupScreenContent(
    state: FamilyGroupUiState,
    onEvent: (FamilyGroupUiEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    if (state.showDangerConfirmDialog) {
        TMobileConfirmDialog(
            title = if (state.userRole.isOwner) "Расформировать группу?" else "Покинуть группу?",
            message = if (state.userRole.isOwner) {
                "Все участники будут исключены, а группа прекратит существование."
            } else {
                "Неиспользованный остаток вашего лимита вернётся в общий пакет."
            },
            confirmText = state.bottomDangerButtonText,
            dismissText = "Отмена",
            isDestructive = true,
            onConfirm = { onEvent(FamilyGroupUiEvent.OnConfirmDangerAction) },
            onDismiss = { onEvent(FamilyGroupUiEvent.OnDismissDangerDialog) }
        )
    }

    state.addMemberDialog?.let { dialog ->
        AddMemberDialog(
            state = dialog,
            onPhoneChange = { onEvent(FamilyGroupUiEvent.OnAddMemberPhoneChanged(it)) },
            onLoadContacts = { onEvent(FamilyGroupUiEvent.OnLoadContacts) },
            onSelectUser = { onEvent(FamilyGroupUiEvent.OnSelectUserToAdd(it)) },
            onSubmitPhone = { onEvent(FamilyGroupUiEvent.OnSubmitAddMemberByPhone) },
            onDismiss = { onEvent(FamilyGroupUiEvent.OnDismissAddMemberDialog) }
        )
    }

    state.editMemberDialog?.let { dialog ->
        EditMemberDialog(
            state = dialog,
            onTrafficChange = { onEvent(FamilyGroupUiEvent.OnTrafficLimitInputChanged(it)) },
            onMinutesChange = { onEvent(FamilyGroupUiEvent.OnMinutesLimitInputChanged(it)) },
            onSave = { onEvent(FamilyGroupUiEvent.OnSaveMemberLimits) },
            onExclude = { onEvent(FamilyGroupUiEvent.OnExcludeMemberClick) },
            onTransferOwnership = { onEvent(FamilyGroupUiEvent.OnTransferOwnershipClick) },
            onDismiss = { onEvent(FamilyGroupUiEvent.OnDismissEditMemberDialog) }
        )
    }

    Scaffold(
        modifier = modifier,
        containerColor = AppTheme.colorScheme.background,
        topBar = {
            TMobileBackTopBar(
                title = state.topBarTitle,
                onBackClick = { onEvent(FamilyGroupUiEvent.OnBackClick) }
            )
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
            if (state.isLoading && state.members.isEmpty()) {
                TMobileCenteredLoadingIndicator()
            } else {
                TMobileSectionTitle("${state.sectionHeader} · ${state.groupName}".uppercase())

                Spacer(modifier = Modifier.height(AppTheme.dimensions.spacingMedium))

                if (state.isIncomingTransferForCurrentUser) {
                    TMobileSurfaceCard {
                        Text(
                            text = "Вам передают права владельца",
                            style = AppTheme.typography.cardTitle,
                            color = AppTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(AppTheme.dimensions.spacingSmall))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TMobilePrimaryButton(
                                text = "Принять",
                                isCompact = true,
                                modifier = Modifier.weight(1f),
                                onClick = { onEvent(FamilyGroupUiEvent.OnAcceptTransferClick) }
                            )
                            TMobileSecondaryButton(
                                text = "Отклонить",
                                modifier = Modifier.weight(1f),
                                onClick = { onEvent(FamilyGroupUiEvent.OnDeclineTransferClick) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(AppTheme.dimensions.cardSpacing))
                } else if (state.isOutgoingTransferFromCurrentUser) {
                    TMobileSurfaceCard {
                        Text(
                            text = "Ожидается подтверждение передачи прав",
                            style = AppTheme.typography.memberName,
                            color = AppTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(AppTheme.dimensions.spacingSmall))
                        TMobileSecondaryButton(
                            text = "Отменить передачу",
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onEvent(FamilyGroupUiEvent.OnCancelTransferClick) }
                        )
                    }
                    Spacer(modifier = Modifier.height(AppTheme.dimensions.cardSpacing))
                }

                state.members.forEachIndexed { index, member ->
                    FamilyMemberCard(
                        member = member,
                        viewerRole = state.userRole,
                        onEditClick = { onEvent(FamilyGroupUiEvent.OnEditMemberClick(member.userId)) }
                    )
                    if (index < state.members.lastIndex) {
                        Spacer(modifier = Modifier.height(AppTheme.dimensions.cardSpacing))
                    }
                }

                if (state.canShowAddMemberControls) {
                    Spacer(modifier = Modifier.height(AppTheme.dimensions.cardSpacing))
                    TMobileDashedEmptySlotCard(
                        text = state.emptySlotText,
                        onClick = { onEvent(FamilyGroupUiEvent.OnEmptySlotClick) }
                    )
                }

                if (state.canShowMaxMembersStub) {
                    Spacer(modifier = Modifier.height(AppTheme.dimensions.cardSpacing))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AppTheme.shapes.alertCardShape)
                            .background(AppTheme.colorScheme.surface)
                            .padding(vertical = 12.dp, horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = state.limitExceededStubText,
                            style = AppTheme.typography.memberSubtitle,
                            color = AppTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                state.statusMessage?.let { message ->
                    Spacer(modifier = Modifier.height(AppTheme.dimensions.cardSpacing))
                    TMobileAlertBanner(
                        title = "Статус операции",
                        subtitle = message,
                        leadingEmoji = "ℹ️"
                    )
                }

                Spacer(modifier = Modifier.height(AppTheme.dimensions.spacingLarge))

                HorizontalDivider(
                    thickness = 1.dp,
                    color = AppTheme.colorScheme.outline.copy(alpha = 0.6f)
                )

                Spacer(modifier = Modifier.height(AppTheme.dimensions.spacingLarge))

                TMobileMenuRowCard(
                    title = state.statsRowTitle,
                    leadingEmoji = null,
                    onClick = { onEvent(FamilyGroupUiEvent.OnGroupStatsClick) }
                )

                Spacer(modifier = Modifier.height(AppTheme.dimensions.spacingSmall))

                TMobileMenuRowCard(
                    title = state.historyRowTitle,
                    leadingEmoji = null,
                    onClick = { onEvent(FamilyGroupUiEvent.OnHistoryClick) }
                )

                if (state.groupId != null) {
                    Spacer(modifier = Modifier.height(AppTheme.dimensions.cardSpacing))

                    TMobileDangerButton(
                        text = state.bottomDangerButtonText,
                        onClick = { onEvent(FamilyGroupUiEvent.OnBottomDangerActionClick) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AddMemberDialog(
    state: AddMemberDialogState,
    onPhoneChange: (String) -> Unit,
    onLoadContacts: () -> Unit,
    onSelectUser: (InvitableUser) -> Unit,
    onSubmitPhone: () -> Unit,
    onDismiss: () -> Unit
) {
    TMobileFormDialog(
        title = "Добавить участника",
        confirmText = "По номеру",
        confirmEnabled = !state.isLoading && state.canSubmitPhone,
        onConfirm = onSubmitPhone,
        onDismiss = onDismiss
    ) {
        OutlinedTextField(
            value = state.phoneQuery,
            onValueChange = onPhoneChange,
            label = { Text("Телефон (+7900...)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.fillMaxWidth()
        )

        if (state.isLoading) {
            CircularProgressIndicator(color = AppTheme.colorScheme.primary)
        } else {
            if (state.phoneQuery.isBlank()) InvitationContactsButton(onGranted = onLoadContacts)
            state.displayedCandidates.forEach { user ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectUser(user) }
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = user.name,
                            style = AppTheme.typography.memberName,
                            color = AppTheme.colorScheme.onSurface
                        )
                        Text(
                            text = user.phoneNumber,
                            style = AppTheme.typography.memberSubtitle,
                            color = AppTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "Добавить",
                        style = AppTheme.typography.buttonSmall,
                        color = AppTheme.colorScheme.primary
                    )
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
private fun EditMemberDialog(
    state: EditMemberDialogState,
    onTrafficChange: (String) -> Unit,
    onMinutesChange: (String) -> Unit,
    onSave: () -> Unit,
    onExclude: () -> Unit,
    onTransferOwnership: () -> Unit,
    onDismiss: () -> Unit
) {
    val canSetLimits = state.maxTrafficGb != null && state.maxMinutes != null
    TMobileFormDialog(
        title = state.member.name,
        confirmText = if (state.isSubmitting) "Сохранение..." else "Сохранить",
        confirmEnabled = canSetLimits && !state.isSubmitting && state.hasChanges,
        onConfirm = onSave,
        onDismiss = onDismiss
    ) {
        if (canSetLimits) {
            OutlinedTextField(
                value = state.trafficInput,
                enabled = !state.isSubmitting,
                onValueChange = onTrafficChange,
                label = {
                    val min = state.minTrafficGb?.let(::formatTrafficAmount)
                    val max = state.maxTrafficGb?.let(::formatTrafficAmount)
                    Text("Интернет, ГБ ($min–$max)")
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = state.minutesInput,
                enabled = !state.isSubmitting,
                onValueChange = onMinutesChange,
                label = { Text("Минуты (${state.minMinutes}–${state.maxMinutes})") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            Text("Чтобы изменить лимиты, нужны данные тарифа.", style = AppTheme.typography.memberSubtitle)
        }

        state.errorMessage?.let { error ->
            Text(
                text = error,
                style = AppTheme.typography.warningSubtitle,
                color = AppTheme.colorScheme.error
            )
        }

        HorizontalDivider(color = AppTheme.colorScheme.outline)

        TextButton(
            onClick = onTransferOwnership,
            enabled = !state.isSubmitting,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Передать права владельца", color = AppTheme.colorScheme.primary)
        }

        TextButton(
            onClick = onExclude,
            enabled = !state.isSubmitting,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Исключить из группы", color = AppTheme.colorScheme.tertiary)
        }
    }
}

@Composable
private fun FamilyMemberCard(
    member: FamilyMemberUiModel,
    viewerRole: UserRole,
    onEditClick: () -> Unit
) {
    val canSeeLimitsAndUsage = viewerRole.isOwner || member.isCurrentUser
    val canEditMember = viewerRole.isOwner && !member.role.isOwner
    val subtitleColor = AppTheme.colorScheme.onSurfaceVariant

    TMobileFamilyMemberCard(
        name = if (member.isCurrentUser) "${member.name} (Вы)" else member.name,
        avatar = TMobileMemberCardAvatar(
            initials = member.initials,
            background = member.avatarColor.toComposeColor(),
            foreground = member.avatarColor.toOnMemberComposeColor()
        ),
        ownerBadge = member.role.label.takeIf { member.role.isOwner },
        subtitle = when {
            !canSeeLimitsAndUsage -> "Лимиты и потребление других участников скрыты"
            viewerRole.isOwner -> member.limitText
            else -> "${member.limitText} · только чтение"
        },
        subtitleColor = if (canSeeLimitsAndUsage) subtitleColor else subtitleColor.copy(alpha = 0.7f),
        usage = if (canSeeLimitsAndUsage) TMobileMemberUsage(member.usageText, member.usageAccent.toAccentComposeColor()) else null,
        onEditClick = onEditClick.takeIf { canEditMember }
    )
}

@Composable
@ReadOnlyComposable
private fun MemberAvatarColor.toOnMemberComposeColor(): Color = when (this) {
    MemberAvatarColor.YELLOW -> AppTheme.colorScheme.onPrimary
    MemberAvatarColor.RED -> AppTheme.extendedColors.onMemberRed
    MemberAvatarColor.GREEN -> AppTheme.extendedColors.onMemberGreen
    MemberAvatarColor.BLUE -> AppTheme.extendedColors.onMemberBlue
    MemberAvatarColor.PURPLE -> AppTheme.extendedColors.onMemberPurple
    MemberAvatarColor.PINK -> AppTheme.extendedColors.onMemberPink
    MemberAvatarColor.ORANGE -> AppTheme.extendedColors.onMemberOrange
    MemberAvatarColor.BROWN -> AppTheme.extendedColors.onMemberBrown
    MemberAvatarColor.GREY -> AppTheme.extendedColors.onMemberGrey
    MemberAvatarColor.BLACK -> AppTheme.extendedColors.onMemberBlack
    MemberAvatarColor.WHITE -> AppTheme.extendedColors.onMemberWhite
}

@Composable
@ReadOnlyComposable
private fun MetricAccentType.toAccentComposeColor(): Color = when (this) {
    MetricAccentType.PRIMARY_YELLOW -> AppTheme.colorScheme.primary
    MetricAccentType.SECONDARY_MINT -> AppTheme.colorScheme.secondary
    MetricAccentType.TERTIARY_CORAL -> AppTheme.colorScheme.tertiary
}