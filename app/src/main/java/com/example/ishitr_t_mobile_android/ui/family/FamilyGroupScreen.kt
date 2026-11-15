package com.example.ishitr_t_mobile_android.ui.family

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ishitr_t_mobile_android.ui.auth.MemberAvatarColor
import com.example.ishitr_t_mobile_android.ui.auth.MetricAccentType
import com.example.ishitr_t_mobile_android.ui.auth.toComposeColor
import com.example.ishitr_t_mobile_android.ui.theme.AppTheme
import com.example.ishitr_t_mobile_android.ui.theme.IshitrtmobileandroidTheme
import com.example.ishitr_t_mobile_android.ui.theme.TMobileActionIconButton
import com.example.ishitr_t_mobile_android.ui.theme.TMobileAlertBanner
import com.example.ishitr_t_mobile_android.ui.theme.TMobileBackTopBar
import com.example.ishitr_t_mobile_android.ui.theme.TMobileDangerButton
import com.example.ishitr_t_mobile_android.ui.theme.TMobileDashedEmptySlotCard
import com.example.ishitr_t_mobile_android.ui.theme.TMobileMenuRowCard
import com.example.ishitr_t_mobile_android.ui.theme.TMobilePrimaryButton
import com.example.ishitr_t_mobile_android.ui.theme.TMobileRoleBadge
import com.example.ishitr_t_mobile_android.ui.theme.TMobileRoleSwitcherBar
import com.example.ishitr_t_mobile_android.ui.theme.TMobileSurfaceCard
import com.example.ishitr_t_mobile_android.ui.theme.UserRole

/**
 * Точка входа экрана «Управление группой» (FamilyGroupScreen).
 * Принимает моковую роль `userRole: UserRole` (по умолчанию `UserRole.OWNER`) и скрывает/показывает
 * элементы управления согласно матрице видимости:
 * - Кнопка «+ Добавить участника» и свободный слот — только для `UserRole.OWNER` (при < 4 участниках);
 * - Заглушка «Превышен лимит участников семейной группы» — для `UserRole.OWNER` при 4 участниках;
 * - Кнопки «✏️ Изменить лимит» и «✕ Исключить» — только для `UserRole.OWNER` (у всех участников кроме самого Владельца);
 * - Чужие лимиты и чужое потребление — скрыты для `UserRole.CLIENT` (рядовой участник видит только свои лимиты в режиме чтения);
 * - Пункт «Настройки группы» — только для `UserRole.OWNER`;
 * - Нижняя кнопка — «Расформировать группу» для `UserRole.OWNER` и «Покинуть группу» для `UserRole.CLIENT`.
 */
@Composable
fun FamilyGroupScreen(
    userRole: UserRole = UserRole.OWNER,
    onRoleChange: (UserRole) -> Unit = {},
    viewModel: FamilyGroupViewModel = remember { FamilyGroupViewModel(initialRole = userRole) },
    onBackClick: () -> Unit = {}
) {
    LaunchedEffect(userRole) {
        viewModel.setRole(userRole)
    }

    val uiState by viewModel.uiState.collectAsState()

    FamilyGroupScreenContent(
        state = uiState,
        onEvent = { event ->
            when (event) {
                is FamilyGroupUiEvent.OnRoleChanged -> {
                    viewModel.onEvent(event)
                    onRoleChange(event.role)
                }
                FamilyGroupUiEvent.OnBackClick -> onBackClick()
                else -> viewModel.onEvent(event)
            }
        }
    )
}

/**
 * Stateless-верстка экрана «Управление группой» с полным разделением прав Владелец / Участник.
 */
@Composable
fun FamilyGroupScreenContent(
    state: FamilyGroupUiState,
    onEvent: (FamilyGroupUiEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier,
        containerColor = AppTheme.colorScheme.background,
        topBar = {
            Column {
                TMobileBackTopBar(
                    title = state.topBarTitle,
                    onBackClick = { onEvent(FamilyGroupUiEvent.OnBackClick) }
                )
                TMobileRoleSwitcherBar(
                    currentRole = state.userRole,
                    onRoleSelected = { onEvent(FamilyGroupUiEvent.OnRoleChanged(it)) }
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
            // 1. Плашка «Участники: 3 из 4»
            MembersCountStatusBanner(
                label = state.membersCounterLabel,
                value = state.membersCounterValue
            )

            // 2. Кнопка «+ Добавить участника» (ТОЛЬКО для Владельца при < 4 участниках)
            if (state.canShowAddMemberControls) {
                Spacer(modifier = Modifier.height(AppTheme.dimensions.cardSpacing))
                TMobilePrimaryButton(
                    text = state.addMemberButtonText,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onEvent(FamilyGroupUiEvent.OnAddMemberClick) }
                )
            }

            // 2b. Заглушка «Превышен лимит участников семейной группы» (для Владельца при 4 из 4)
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

            Spacer(modifier = Modifier.height(AppTheme.dimensions.spacingExtraLarge))

            // 3. Заголовок секции «СОСТАВ ГРУППЫ»
            Text(
                text = state.sectionHeader.uppercase(),
                style = AppTheme.typography.cardOverline,
                color = AppTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(AppTheme.dimensions.spacingMedium))

            // 4. Список карточек участников с фильтрацией видимости по роли (state.userRole)
            state.members.forEachIndexed { index, member ->
                FamilyMemberCard(
                    member = member,
                    viewerRole = state.userRole,
                    onEditClick = { onEvent(FamilyGroupUiEvent.OnEditMemberClick(member.id)) },
                    onRemoveClick = { onEvent(FamilyGroupUiEvent.OnRemoveMemberClick(member.id)) }
                )
                if (index < state.members.lastIndex) {
                    Spacer(modifier = Modifier.height(AppTheme.dimensions.cardSpacing))
                }
            }

            // 5. Пунктирный слот «+ Свободное место для участника» (ТОЛЬКО для Владельца при < 4 участниках)
            if (state.canShowAddMemberControls) {
                Spacer(modifier = Modifier.height(AppTheme.dimensions.cardSpacing))
                TMobileDashedEmptySlotCard(
                    text = state.emptySlotText,
                    onClick = { onEvent(FamilyGroupUiEvent.OnEmptySlotClick) }
                )
            }

            state.statusMessage?.let { message ->
                Spacer(modifier = Modifier.height(AppTheme.dimensions.cardSpacing))
                TMobileAlertBanner(
                    title = "Действие выполнено",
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

            // 6. Пункт «📋 История изменений» (для Владельца) / «📋 История моих лимитов» (для Участника)
            TMobileMenuRowCard(
                title = state.historyRowTitle,
                leadingEmoji = "📋",
                onClick = { onEvent(FamilyGroupUiEvent.OnHistoryClick) }
            )

            // 7. Пункт «Настройки группы» (ТОЛЬКО для Владельца — скрыт для Рядового участника)
            if (state.canShowGroupSettings) {
                Spacer(modifier = Modifier.height(AppTheme.dimensions.spacingSmall))
                TMobileMenuRowCard(
                    title = state.settingsRowTitle,
                    leadingEmoji = null,
                    onClick = { onEvent(FamilyGroupUiEvent.OnGroupSettingsClick) }
                )
            }

            Spacer(modifier = Modifier.height(AppTheme.dimensions.cardSpacing))

            // 8. Деструктивная кнопка: «Расформировать группу» (Владелец) / «Покинуть группу» (Участник)
            TMobileDangerButton(
                text = state.bottomDangerButtonText,
                onClick = { onEvent(FamilyGroupUiEvent.OnBottomDangerActionClick) }
            )
        }
    }
}

@Composable
private fun MembersCountStatusBanner(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(AppTheme.dimensions.statusPillHeight)
            .clip(AppTheme.shapes.alertCardShape)
            .background(AppTheme.colorScheme.surface),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = buildAnnotatedString {
                withStyle(
                    SpanStyle(
                        color = AppTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Normal
                    )
                ) {
                    append(label)
                }
                withStyle(
                    SpanStyle(
                        color = AppTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold
                    )
                ) {
                    append(value)
                }
            },
            fontSize = 14.sp
        )
    }
}

/**
 * Карточка участника семейной группы с учетом матрицы видимости:
 * - Если `viewerRole == UserRole.OWNER`:
 *   - Видит лимиты и потребление каждого участника;
 *   - Видит кнопки ✏️ (Изменить лимит) и ✕ (Исключить) у всех участников кроме самого Владельца (`!member.role.isOwner`).
 * - Если `viewerRole == UserRole.CLIENT`:
 *   - Кнопки ✏️ и ✕ полностью скрыты;
 *   - Лимит и потребление видны ТОЛЬКО у своей собственной карточки (`member.isCurrentUserForClientRole`) в режиме чтения,
 *     а у остальных участников отображаются только имя и роль («Лимит и статистика скрыты»).
 */
@Composable
private fun FamilyMemberCard(
    member: FamilyMemberUiModel,
    viewerRole: UserRole,
    onEditClick: () -> Unit,
    onRemoveClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val canSeeLimitsAndUsage = viewerRole.isOwner || member.isCurrentUserForClientRole
    val canEditOrRemoveMember = viewerRole.isOwner && !member.role.isOwner

    TMobileSurfaceCard(
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(AppTheme.dimensions.memberAvatarSize)
                    .clip(AppTheme.shapes.pillShape)
                    .background(member.avatarColor.toComposeColor()),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = member.initials,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = member.avatarColor.toOnMemberComposeColor()
                )
            }

            Spacer(modifier = Modifier.width(AppTheme.dimensions.cardSpacing))

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (!viewerRole.isOwner && member.isCurrentUserForClientRole) {
                            "${member.name} (Вы)"
                        } else {
                            member.name
                        },
                        style = AppTheme.typography.memberName,
                        color = AppTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.width(AppTheme.dimensions.spacingSmall))
                    TMobileRoleBadge(
                        text = member.role.label,
                        isOwner = member.role.isOwner
                    )
                }

                Spacer(modifier = Modifier.height(AppTheme.dimensions.spacingTiny))

                if (canSeeLimitsAndUsage) {
                    Text(
                        text = if (viewerRole.isOwner) {
                            member.limitText
                        } else {
                            "${member.limitText} · только чтение"
                        },
                        style = AppTheme.typography.memberSubtitle,
                        color = AppTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = member.usageText,
                        style = AppTheme.typography.memberUsage,
                        color = member.usageAccent.toAccentComposeColor()
                    )
                } else {
                    Text(
                        text = "Лимиты и потребление других участников скрыты",
                        style = AppTheme.typography.memberSubtitle,
                        color = AppTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
            }

            if (canEditOrRemoveMember) {
                Spacer(modifier = Modifier.width(AppTheme.dimensions.spacingSmall))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(AppTheme.dimensions.spacingSmall),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TMobileActionIconButton(
                        icon = Icons.Default.Edit,
                        containerColor = AppTheme.colorScheme.outline,
                        iconColor = AppTheme.colorScheme.onSurfaceVariant,
                        contentDescription = "Изменить лимит",
                        onClick = onEditClick
                    )
                    TMobileActionIconButton(
                        icon = Icons.Default.Close,
                        containerColor = AppTheme.colorScheme.errorContainer,
                        iconColor = AppTheme.colorScheme.tertiary,
                        contentDescription = "Удалить участника",
                        onClick = onRemoveClick
                    )
                }
            }
        }
    }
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

@Preview(showBackground = true, backgroundColor = 0xFF1A1A1A, widthDp = 390, heightDp = 844)
@Composable
private fun FamilyGroupScreenOwnerPreview() {
    IshitrtmobileandroidTheme(darkTheme = true, dynamicColor = false) {
        FamilyGroupScreenContent(
            state = FamilyGroupUiState(userRole = UserRole.OWNER),
            onEvent = {}
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF1A1A1A, widthDp = 390, heightDp = 844)
@Composable
private fun FamilyGroupScreenClientPreview() {
    IshitrtmobileandroidTheme(darkTheme = true, dynamicColor = false) {
        FamilyGroupScreenContent(
            state = FamilyGroupUiState(userRole = UserRole.CLIENT),
            onEvent = {}
        )
    }
}