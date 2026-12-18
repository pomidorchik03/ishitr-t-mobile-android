package com.example.ishitr_t_mobile_android.ui.stats

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ishitr_t_mobile_android.ui.main.toComposeColor
import com.example.ishitr_t_mobile_android.ui.theme.AppTheme
import com.example.ishitr_t_mobile_android.ui.theme.IshitrtmobileandroidTheme
import com.example.ishitr_t_mobile_android.ui.theme.PeriodStackedBarItem
import com.example.ishitr_t_mobile_android.ui.theme.StackedBarSegment
import com.example.ishitr_t_mobile_android.ui.theme.TMobileAlertBanner
import com.example.ishitr_t_mobile_android.ui.theme.TMobileBackTopBar
import com.example.ishitr_t_mobile_android.ui.theme.TMobileChartLegend
import com.example.ishitr_t_mobile_android.ui.theme.TMobileChartModeToggle
import com.example.ishitr_t_mobile_android.ui.theme.TMobileDaySummaryCard
import com.example.ishitr_t_mobile_android.ui.theme.TMobileDonutChart
import com.example.ishitr_t_mobile_android.ui.theme.TMobileDonutSegment
import com.example.ishitr_t_mobile_android.ui.theme.TMobileDropdownPill
import com.example.ishitr_t_mobile_android.ui.theme.TMobileLegendEntry
import com.example.ishitr_t_mobile_android.ui.theme.TMobileMenuRowCard
import com.example.ishitr_t_mobile_android.ui.theme.TMobilePeriodStackedBarChart
import com.example.ishitr_t_mobile_android.ui.theme.TMobileSegmentedPillToggle
import com.example.ishitr_t_mobile_android.ui.theme.UserRole
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun StatisticsScreen(
    initialMetric: StatsMetricType = StatsMetricType.GIGABYTES,
    onBackClick: () -> Unit = {},
    onNavigateToHistory: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: StatisticsViewModel = koinViewModel { parametersOf(initialMetric) }
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    StatisticsScreenContent(
        state = uiState,
        onEvent = { event ->
            when (event) {
                StatisticsUiEvent.OnBackClick -> onBackClick()
                StatisticsUiEvent.OnHistoryClick -> onNavigateToHistory()
                else -> viewModel.onEvent(event)
            }
        },
        modifier = modifier
    )
}

@Composable
fun StatisticsScreenContent(
    state: StatisticsUiState,
    onEvent: (StatisticsUiEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val metricOptions = StatsMetricType.entries
    val periodOptions = StatsPeriod.entries
    val dataset = state.dataset

    Scaffold(
        modifier = modifier,
        containerColor = AppTheme.colorScheme.background,
        topBar = {
            TMobileBackTopBar(
                title = state.topBarTitle,
                onBackClick = { onEvent(StatisticsUiEvent.OnBackClick) }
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AppTheme.dimensions.cardSpacing),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatisticsPeriodDropdown(
                    state = state,
                    modifier = Modifier.weight(0.44f),
                    onSelect = { onEvent(StatisticsUiEvent.OnBillingPeriodSelected(it)) }
                )

                TMobileSegmentedPillToggle(
                    options = metricOptions.map { it.label },
                    selectedIndex = metricOptions.indexOf(state.selectedMetric),
                    onOptionSelected = { index ->
                        onEvent(StatisticsUiEvent.OnMetricSelected(metricOptions[index]))
                    },
                    modifier = Modifier.weight(0.56f)
                )
            }

            state.errorMessage?.let { errorText ->
                Spacer(modifier = Modifier.height(AppTheme.dimensions.spacingSmall))
                Text(
                    text = errorText,
                    style = AppTheme.typography.warningSubtitle,
                    color = AppTheme.colorScheme.error
                )
                if (state.groupId != null) {
                    TextButton(onClick = { onEvent(StatisticsUiEvent.OnRefresh) }) {
                        Text("Повторить")
                    }
                }
            }

            Spacer(modifier = Modifier.height(AppTheme.dimensions.cardSpacing))

            if (state.isLoading && state.groupId != null) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(AppTheme.dimensions.chartAreaHeight),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = AppTheme.colorScheme.primary)
                }
            } else if (!state.isLoading && state.errorMessage == null && !state.hasChartData) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(AppTheme.dimensions.chartAreaHeight),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Нет данных за выбранный период",
                        style = AppTheme.typography.memberSubtitle,
                        color = AppTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else if (!state.isLoading && state.errorMessage == null) {
                Crossfade(targetState = state.selectedChartMode, label = "ChartAreaCrossfade") { chartMode ->
                    when (chartMode) {
                        StatsChartMode.DONUT -> {
                            val orderedShares = remember(dataset.shares) { dataset.shares.inDonutOrder() }
                            TMobileDonutChart(segments = orderedShares.map { share ->
                                TMobileDonutSegment(share.memberColor.toComposeColor(), share.fraction, "${share.percentage}%")
                            })
                        }
                        StatsChartMode.BAR -> {
                            val barItems = state.activePeriodBars.map { bar ->
                                PeriodStackedBarItem(
                                    id = bar.id,
                                    label = bar.label,
                                    totalRatio = bar.totalRatio,
                                    segments = bar.shares.map { share ->
                                        StackedBarSegment(
                                            color = share.memberColor.toComposeColor(),
                                            fraction = share.fraction
                                        )
                                    }
                                )
                            }
                            TMobilePeriodStackedBarChart(
                                bars = barItems,
                                selectedBarId = state.selectedBarId,
                                onBarClick = { barId ->
                                    onEvent(StatisticsUiEvent.OnBarSelected(barId))
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(AppTheme.dimensions.cardSpacing))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AppTheme.dimensions.cardSpacing),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TMobileSegmentedPillToggle(
                    options = periodOptions.map { it.label },
                    selectedIndex = periodOptions.indexOf(state.selectedPeriod),
                    onOptionSelected = { index ->
                        onEvent(StatisticsUiEvent.OnPeriodSelected(periodOptions[index]))
                    },
                    height = 44.dp,
                    modifier = Modifier.weight(1f)
                )

                TMobileChartModeToggle(
                    isDonutSelected = state.selectedChartMode == StatsChartMode.DONUT,
                    onDonutClick = { onEvent(StatisticsUiEvent.OnChartModeSelected(StatsChartMode.DONUT)) },
                    onBarClick = { onEvent(StatisticsUiEvent.OnChartModeSelected(StatsChartMode.BAR)) }
                )
            }

            if (state.hasChartData) {
                Spacer(modifier = Modifier.height(AppTheme.dimensions.spacingLarge))

                TMobileChartLegend(entries = state.activeShares.map { share ->
                    TMobileLegendEntry(
                        color = share.memberColor.toComposeColor(),
                        title = "${share.name} — ${share.percentage}% ",
                        detail = "(${share.formattedValue})"
                    )
                })
            }

            Spacer(modifier = Modifier.height(AppTheme.dimensions.spacingLarge))

            if (!dataset.forecastTitle.isNullOrBlank() && !dataset.forecastSubtitle.isNullOrBlank()) {
                TMobileAlertBanner(
                    title = dataset.forecastTitle,
                    subtitle = dataset.forecastSubtitle,
                    leadingEmoji = "⚡",
                    onClick = { onEvent(StatisticsUiEvent.OnForecastClick) }
                )
            }

            Spacer(modifier = Modifier.height(AppTheme.dimensions.spacingExtraLarge))

            Text(
                text = state.recentDaysHeader.uppercase(),
                style = AppTheme.typography.cardOverline,
                color = AppTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(AppTheme.dimensions.spacingSmall))

            dataset.recentDays.forEachIndexed { index, dayItem ->
                TMobileDaySummaryCard(dayItem.dateText, dayItem.totalText, dayItem.breakdownText)
                if (index < dataset.recentDays.lastIndex) {
                    Spacer(modifier = Modifier.height(AppTheme.dimensions.cardSpacing))
                }
            }

            Spacer(modifier = Modifier.height(AppTheme.dimensions.cardSpacing))

            TMobileMenuRowCard(
                title = state.historyButtonText,
                height = AppTheme.dimensions.historyButtonHeight,
                onClick = { onEvent(StatisticsUiEvent.OnHistoryClick) }
            )
        }
    }
}

@Composable
private fun StatisticsPeriodDropdown(
    state: StatisticsUiState,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember(state.groupId, state.selectedPeriod) { mutableStateOf(false) }
    val selected = state.periodOptions.find { it.id == state.selectedPeriodId }
    val grouped = remember(state.periodOptions) { state.periodOptions.groupBy { it.year } }

    Box(modifier = modifier) {
        TMobileDropdownPill(
            text = selected?.selectedLabel ?: "Текущий период",
            modifier = Modifier.fillMaxWidth(),
            enabled = grouped.isNotEmpty(),
            onClick = { expanded = true }
        )
        DropdownMenu(
            expanded = expanded && grouped.isNotEmpty(),
            onDismissRequest = { expanded = false },
            modifier = Modifier.heightIn(max = 360.dp),
            containerColor = AppTheme.colorScheme.surface
        ) {
            grouped.entries.forEachIndexed { index, (year, options) ->
                if (state.selectedPeriod != StatsPeriod.YEAR) {
                    Text(
                        text = year.toString(),
                        style = AppTheme.typography.cardOverline,
                        color = AppTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .semantics { heading() }
                            .padding(start = 16.dp, end = 16.dp, top = if (index == 0) 4.dp else 16.dp, bottom = 4.dp)
                    )
                }
                options.forEach { option ->
                    val isSelected = option.id == selected?.id
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = option.label,
                                style = AppTheme.typography.memberSubtitle,
                                color = if (isSelected) AppTheme.colorScheme.primary else AppTheme.colorScheme.onSurface
                            )
                        },
                        modifier = Modifier.semantics { this.selected = isSelected },
                        onClick = {
                            expanded = false
                            onSelect(option.id)
                        }
                    )
                }
            }
        }
    }
}

private fun List<MemberConsumptionShareUiModel>.inDonutOrder(): List<MemberConsumptionShareUiModel> {
    val customOrder = listOf("child_2", "child_1", "mom", "dad").mapNotNull { id -> find { it.id == id } }
    return if (customOrder.size == size) customOrder else this
}

@Preview(showBackground = true, backgroundColor = 0xFF1A1A1A, widthDp = 390, heightDp = 844)
@Composable
private fun StatisticsScreenOwnerPreview() {
    IshitrtmobileandroidTheme(darkTheme = true, dynamicColor = false) {
        StatisticsScreenContent(
            state = StatisticsUiState(
                userRole = UserRole.OWNER,
                selectedMetric = StatsMetricType.GIGABYTES,
                selectedChartMode = StatsChartMode.DONUT
            ),
            onEvent = {}
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF1A1A1A, widthDp = 390, heightDp = 844)
@Composable
private fun StatisticsScreenClientPreview() {
    IshitrtmobileandroidTheme(darkTheme = true, dynamicColor = false) {
        StatisticsScreenContent(
            state = StatisticsUiState(
                userRole = UserRole.CLIENT,
                selectedMetric = StatsMetricType.GIGABYTES,
                selectedChartMode = StatsChartMode.BAR
            ),
            onEvent = {}
        )
    }
}
