package com.example.ishitr_t_mobile_android.ui.history

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ishitr_t_mobile_android.ui.theme.AppTheme
import com.example.ishitr_t_mobile_android.ui.theme.IshitrtmobileandroidTheme
import com.example.ishitr_t_mobile_android.ui.theme.TMobileAlertBanner
import com.example.ishitr_t_mobile_android.ui.theme.TMobileBackTopBar
import com.example.ishitr_t_mobile_android.ui.theme.TMobileEventBadgeStyle
import com.example.ishitr_t_mobile_android.ui.theme.TMobileHistoryEventCard
import com.example.ishitr_t_mobile_android.ui.theme.TMobileLimitSummaryCard
import com.example.ishitr_t_mobile_android.ui.theme.TMobileMonthPicker
import com.example.ishitr_t_mobile_android.ui.theme.TMobilePrimaryButton
import com.example.ishitr_t_mobile_android.ui.theme.TMobileSummaryMetric
import com.example.ishitr_t_mobile_android.ui.theme.UserRole
import org.koin.androidx.compose.koinViewModel

@Composable
fun HistoryScreen(
    onBackClick: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: HistoryViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    HistoryScreenContent(
        state = uiState,
        onEvent = { event ->
            when (event) {
                HistoryUiEvent.OnBackClick -> onBackClick()
                else -> viewModel.onEvent(event)
            }
        },
        modifier = modifier
    )
}

@Composable
fun HistoryScreenContent(
    state: HistoryUiState,
    onEvent: (HistoryUiEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val title = if (state.userRole.isOwner) state.topBarTitle else state.topBarTitle.uppercase()

    Scaffold(
        modifier = modifier,
        containerColor = AppTheme.colorScheme.background,
        topBar = {
            TMobileBackTopBar(
                title = title,
                onBackClick = { onEvent(HistoryUiEvent.OnBackClick) }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                horizontal = AppTheme.dimensions.screenPaddingHorizontal,
                vertical = AppTheme.dimensions.screenPaddingVertical
            )
        ) {
            item(key = "header") {
                Column {
                    if (state.userRole.isOwner) {
                        Text(
                            text = state.ownerGroupSubtitle,
                            style = AppTheme.typography.memberSubtitle,
                            color = AppTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(AppTheme.dimensions.spacingMedium))
                    } else {
                        HistoryLimitSummaryCard(summary = state.limitSummary)
                        Spacer(modifier = Modifier.height(AppTheme.dimensions.cardSpacing))
                    }

                    TMobileMonthPicker(
                        selectedLabel = state.selectedMonthLabel,
                        options = listOf<Pair<String?, String>>(null to "Все месяцы") +
                            state.monthOptions.map { it.key to it.label },
                        onMonthSelected = { monthKey ->
                            onEvent(HistoryUiEvent.OnMonthSelected(monthKey))
                        }
                    )

                    Spacer(modifier = Modifier.height(AppTheme.dimensions.spacingExtraLarge))
                }
            }

            if (state.isLoading && state.items.isEmpty()) {
                item(key = "loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = AppTheme.colorScheme.primary)
                    }
                }
            }

            state.errorMessage?.let { message ->
                item(key = "error") {
                    Column {
                        TMobileAlertBanner(
                            title = "Не удалось загрузить историю",
                            subtitle = message,
                            leadingEmoji = "⚠️"
                        )
                        Spacer(modifier = Modifier.height(AppTheme.dimensions.spacingSmall))
                        TMobilePrimaryButton(
                            text = "Повторить",
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onEvent(HistoryUiEvent.OnRefresh) }
                        )
                    }
                }
            }

            if (state.showEmptyState) {
                item(key = "empty") {
                    Text(
                        text = state.emptyText,
                        style = AppTheme.typography.memberSubtitle,
                        color = AppTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (state.showMonthEmptyState) {
                item(key = "month_empty") {
                    Text(
                        text = "За выбранный месяц событий нет",
                        style = AppTheme.typography.memberSubtitle,
                        color = AppTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            state.dayGroups.forEachIndexed { groupIndex, group ->
                item(key = "day_${group.dateKey}_$groupIndex") {
                    Column {
                        if (groupIndex > 0) {
                            Spacer(modifier = Modifier.height(AppTheme.dimensions.spacingExtraLarge))
                        }
                        Text(
                            text = group.header,
                            style = AppTheme.typography.cardOverline,
                            color = AppTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(AppTheme.dimensions.spacingMedium))
                    }
                }

                items(items = group.items, key = { it.id }) { item ->
                    HistoryEventCard(item = item)
                    Spacer(modifier = Modifier.height(AppTheme.dimensions.spacingSmall))
                }
            }

            if (state.isLoadingMore) {
                item(key = "loading_more") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = AppTheme.dimensions.spacingLarge),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            color = AppTheme.colorScheme.primary,
                            strokeWidth = 2.dp
                        )
                    }
                }
            }

            if (state.canLoadMore && state.items.isNotEmpty()) {
                item(key = "load_more_trigger") {
                    // Сентинел в конце списка: страница грузится только при прокрутке до него.
                    LaunchedEffect(state.items.size) {
                        onEvent(HistoryUiEvent.OnLoadMore)
                    }
                }
            }

            if (!state.hasMore && state.items.isNotEmpty()) {
                item(key = "end") {
                    Text(
                        text = "Это все события",
                        style = AppTheme.typography.warningSubtitle,
                        color = AppTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryLimitSummaryCard(summary: HistoryLimitSummaryUiModel?) {
    TMobileLimitSummaryCard(
        metrics = listOf(
            TMobileSummaryMetric("ИНТЕРНЕТ · ЛИМИТ", summary?.trafficText ?: "—", AppTheme.colorScheme.primary),
            TMobileSummaryMetric("МИНУТЫ · ЛИМИТ", summary?.minutesText ?: "—", AppTheme.colorScheme.secondary)
        )
    )
}

@Composable
private fun HistoryEventCard(item: HistoryItemUiModel) {
    TMobileHistoryEventCard(
        badge = TMobileEventBadgeStyle(item.kind.glyph(), item.kind.badgeColor(), item.kind.badgeContentColor()),
        title = item.title,
        subtitle = item.subtitle,
        timeText = item.timeText,
        deltaText = item.deltaText,
        deltaColor = item.deltaTone.toColor()
    )
}

@Composable
private fun HistoryEventKind.badgeColor(): Color = when (this) {
    HistoryEventKind.LIMIT_INCREASE,
    HistoryEventKind.LIMIT_DECREASE,
    HistoryEventKind.OWNERSHIP_TRANSFERRED,
    HistoryEventKind.GROUP_CREATED -> AppTheme.colorScheme.primary

    HistoryEventKind.MEMBER_ADDED -> AppTheme.colorScheme.secondary

    HistoryEventKind.MEMBER_EXCLUDED,
    HistoryEventKind.GROUP_DISBANDED -> AppTheme.colorScheme.tertiary

    HistoryEventKind.MEMBER_LEFT -> AppTheme.extendedColors.memberOrange

    HistoryEventKind.NEUTRAL -> AppTheme.colorScheme.onSurfaceVariant
}

@Composable
private fun HistoryEventKind.badgeContentColor(): Color = when (this) {
    HistoryEventKind.LIMIT_INCREASE,
    HistoryEventKind.LIMIT_DECREASE,
    HistoryEventKind.OWNERSHIP_TRANSFERRED,
    HistoryEventKind.GROUP_CREATED -> AppTheme.colorScheme.onPrimary

    HistoryEventKind.MEMBER_ADDED -> AppTheme.extendedColors.onMemberGreen

    HistoryEventKind.MEMBER_EXCLUDED,
    HistoryEventKind.GROUP_DISBANDED -> AppTheme.extendedColors.onMemberRed

    HistoryEventKind.MEMBER_LEFT -> AppTheme.extendedColors.onMemberOrange

    HistoryEventKind.NEUTRAL -> AppTheme.colorScheme.background
}

private fun HistoryEventKind.glyph(): String = when (this) {
    HistoryEventKind.LIMIT_INCREASE,
    HistoryEventKind.MEMBER_ADDED -> "+"

    HistoryEventKind.LIMIT_DECREASE -> "−"
    HistoryEventKind.MEMBER_EXCLUDED,
    HistoryEventKind.GROUP_DISBANDED -> "×"
    HistoryEventKind.MEMBER_LEFT -> "→"
    HistoryEventKind.OWNERSHIP_TRANSFERRED -> "♛"
    HistoryEventKind.GROUP_CREATED -> "★"
    HistoryEventKind.NEUTRAL -> "•"
}

@Composable
private fun HistoryDeltaTone.toColor(): Color = when (this) {
    HistoryDeltaTone.POSITIVE -> AppTheme.colorScheme.secondary
    HistoryDeltaTone.NEGATIVE -> AppTheme.colorScheme.primary
    HistoryDeltaTone.DANGER -> AppTheme.colorScheme.tertiary
    HistoryDeltaTone.NONE -> AppTheme.colorScheme.onSurfaceVariant
}

@Preview(showBackground = true, backgroundColor = 0xFF1A1A1A, widthDp = 390, heightDp = 844)
@Composable
private fun HistoryScreenOwnerPreview() {
    IshitrtmobileandroidTheme(darkTheme = true, dynamicColor = false) {
        HistoryScreenContent(
            state = HistoryUiState(
                userRole = UserRole.OWNER,
                groupName = "Семья",
                total = 4,
                isLoading = false,
                selectedMonthKey = "2026-11",
                items = ownerPreviewItems()
            ),
            onEvent = {}
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF1A1A1A, widthDp = 390, heightDp = 844)
@Composable
private fun HistoryScreenClientPreview() {
    IshitrtmobileandroidTheme(darkTheme = true, dynamicColor = false) {
        HistoryScreenContent(
            state = HistoryUiState(
                userRole = UserRole.CLIENT,
                total = 3,
                isLoading = false,
                selectedMonthKey = "2026-09",
                limitSummary = HistoryLimitSummaryUiModel(
                    trafficText = "8 ГБ",
                    minutesText = "250"
                ),
                items = clientPreviewItems()
            ),
            onEvent = {}
        )
    }
}

private fun ownerPreviewItems(): List<HistoryItemUiModel> = listOf(
    HistoryItemUiModel(
        id = 1,
        title = "Изменение лимита интернета",
        subtitle = "Мария Соколова: 10 ГБ → 8 ГБ",
        dateText = "17 ноября",
        timeText = "14:32",
        dateKey = "2026-11-17",
        dateHeader = "СЕГОДНЯ · 17 НОЯБРЯ",
        monthKey = "2026-11",
        deltaText = "−2 ГБ",
        deltaTone = HistoryDeltaTone.NEGATIVE,
        kind = HistoryEventKind.LIMIT_DECREASE
    ),
    HistoryItemUiModel(
        id = 2,
        title = "Добавлен участник",
        subtitle = "Елена Павлова",
        dateText = "15 ноября",
        timeText = "18:40",
        dateKey = "2026-11-15",
        dateHeader = "15 НОЯБРЯ 2026",
        monthKey = "2026-11",
        deltaText = "+1",
        deltaTone = HistoryDeltaTone.POSITIVE,
        kind = HistoryEventKind.MEMBER_ADDED
    ),
    HistoryItemUiModel(
        id = 3,
        title = "Исключён участник",
        subtitle = "Игорь Смирнов",
        dateText = "15 ноября",
        timeText = "12:05",
        dateKey = "2026-11-15",
        dateHeader = "15 НОЯБРЯ 2026",
        monthKey = "2026-11",
        deltaText = "−1",
        deltaTone = HistoryDeltaTone.DANGER,
        kind = HistoryEventKind.MEMBER_EXCLUDED
    ),
    HistoryItemUiModel(
        id = 4,
        title = "Передача прав владельца",
        subtitle = "Алексей Козлов → Вы",
        dateText = "12 ноября",
        timeText = "20:03",
        dateKey = "2026-11-12",
        dateHeader = "12 НОЯБРЯ 2026",
        monthKey = "2026-11",
        kind = HistoryEventKind.OWNERSHIP_TRANSFERRED
    )
)

private fun clientPreviewItems(): List<HistoryItemUiModel> = listOf(
    HistoryItemUiModel(
        id = 10,
        title = "Изменение лимита интернета",
        subtitle = "Владелец: 10 ГБ → 8 ГБ",
        dateText = "17 сентября",
        timeText = "14:32",
        dateKey = "2026-09-17",
        dateHeader = "Сегодня 17 Сентября",
        monthKey = "2026-09",
        deltaText = "−2 ГБ",
        deltaTone = HistoryDeltaTone.NEGATIVE,
        kind = HistoryEventKind.LIMIT_DECREASE
    ),
    HistoryItemUiModel(
        id = 11,
        title = "Изменение лимита минут",
        subtitle = "Владелец: 300 → 250 мин",
        dateText = "15 сентября",
        timeText = "10:12",
        dateKey = "2026-09-15",
        dateHeader = "15 Сентября",
        monthKey = "2026-09",
        deltaText = "−50",
        deltaTone = HistoryDeltaTone.NEGATIVE,
        kind = HistoryEventKind.LIMIT_DECREASE
    )
)
