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
import com.example.ishitr_t_mobile_android.ui.theme.TMobileDropdownPill
import com.example.ishitr_t_mobile_android.ui.theme.TMobileMenuRowCard
import com.example.ishitr_t_mobile_android.ui.theme.TMobilePeriodStackedBarChart
import com.example.ishitr_t_mobile_android.ui.theme.TMobileSegmentedPillToggle
import com.example.ishitr_t_mobile_android.ui.theme.UserRole
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import kotlin.math.cos
import kotlin.math.sin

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

            Crossfade(
                targetState = Triple(
                    state.selectedChartMode,
                    state.activeShares,
                    state.selectedBarId
                ),
                label = "ChartAreaCrossfade"
            ) { (chartMode, activeShares, selectedBarId) ->
                when (chartMode) {
                    StatsChartMode.DONUT -> FamilyDonutChart(shares = activeShares)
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
                            selectedBarId = selectedBarId,
                            onBarClick = { barId ->
                                onEvent(StatisticsUiEvent.OnBarSelected(barId))
                            }
                        )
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

                ChartModeToggle(
                    selectedMode = state.selectedChartMode,
                    onModeSelected = { mode ->
                        onEvent(StatisticsUiEvent.OnChartModeSelected(mode))
                    }
                )
            }

            Spacer(modifier = Modifier.height(AppTheme.dimensions.spacingLarge))

            StatsLegendList(shares = state.activeShares)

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
                RecentDayCard(day = dayItem)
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

@Composable
private fun FamilyDonutChart(
    shares: List<MemberConsumptionShareUiModel>,
    modifier: Modifier = Modifier
) {
    val orderedShares = remember(shares) {
        val orange = shares.find { it.id == "child_2" }
        val blue = shares.find { it.id == "child_1" }
        val red = shares.find { it.id == "mom" }
        val green = shares.find { it.id == "dad" }
        val customOrder = listOfNotNull(orange, blue, red, green)
        if (customOrder.size == shares.size) customOrder else shares
    }

    val segmentColors = orderedShares.map { it.memberColor.toComposeColor() }
    val strokeWidth = AppTheme.dimensions.donutStrokeWidth
    val donutDiameter = AppTheme.dimensions.donutSize
    val labelRadiusDp = 96.dp
    val initialStartAngle = 200f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(AppTheme.dimensions.chartAreaHeight),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier.size(donutDiameter)
        ) {
            val strokePx = strokeWidth.toPx()
            val arcDiameter = size.minDimension - strokePx
            val topLeftOffset = Offset(strokePx / 2f, strokePx / 2f)

            val startAngles = FloatArray(orderedShares.size)
            val sweepAngles = FloatArray(orderedShares.size)
            var angleCursor = initialStartAngle
            orderedShares.forEachIndexed { index, share ->
                startAngles[index] = angleCursor
                val sweep = share.fraction * 360f
                sweepAngles[index] = sweep
                angleCursor += sweep
            }

            orderedShares.indices.forEach { index ->
                drawArc(
                    color = segmentColors[index],
                    startAngle = startAngles[index],
                    sweepAngle = sweepAngles[index],
                    useCenter = false,
                    topLeft = topLeftOffset,
                    size = Size(arcDiameter, arcDiameter),
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }

            if (orderedShares.isNotEmpty() && sweepAngles[0] > 12f) {
                drawArc(
                    color = segmentColors[0],
                    startAngle = startAngles[0] + 8f,
                    sweepAngle = sweepAngles[0] - 8f,
                    useCenter = false,
                    topLeft = topLeftOffset,
                    size = Size(arcDiameter, arcDiameter),
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }

        var currentAngle = initialStartAngle
        orderedShares.forEach { share ->
            val fullSweep = share.fraction * 360f
            val midAngleDeg = currentAngle + fullSweep / 2f
            val midAngleRad = Math.toRadians(midAngleDeg.toDouble())

            val offsetX = (cos(midAngleRad) * labelRadiusDp.value).dp
            val offsetY = (sin(midAngleRad) * labelRadiusDp.value).dp

            Text(
                text = "${share.percentage}%",
                style = AppTheme.typography.chartPercentLabel,
                color = AppTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.offset {
                    IntOffset(
                        x = offsetX.roundToPx(),
                        y = offsetY.roundToPx()
                    )
                }
            )

            currentAngle += fullSweep
        }
    }
}

@Composable
private fun ChartModeToggle(
    selectedMode: StatsChartMode,
    onModeSelected: (StatsChartMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(44.dp)
            .clip(AppTheme.shapes.pillShape)
            .background(AppTheme.colorScheme.surface)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val isDonut = selectedMode == StatsChartMode.DONUT
        val donutIconColor = if (isDonut) {
            AppTheme.colorScheme.onPrimary
        } else {
            AppTheme.colorScheme.onSurface.copy(alpha = 0.8f)
        }

        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(AppTheme.shapes.pillShape)
                .background(if (isDonut) AppTheme.colorScheme.primary else Color.Transparent)
                .clickable { onModeSelected(StatsChartMode.DONUT) },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(18.dp)) {
                val strokePx = 2.2.dp.toPx()
                val arcSize = size.minDimension - strokePx
                val topLeft = Offset(strokePx / 2f, strokePx / 2f)
                val segSweep = 64f
                val gap = 26f

                for (i in 0 until 4) {
                    drawArc(
                        color = donutIconColor,
                        startAngle = -77f + i * (segSweep + gap),
                        sweepAngle = segSweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = Size(arcSize, arcSize),
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                }
            }
        }

        val isBar = selectedMode == StatsChartMode.BAR
        val barIconColor = if (isBar) {
            AppTheme.colorScheme.onPrimary
        } else {
            AppTheme.colorScheme.onSurface.copy(alpha = 0.8f)
        }

        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(AppTheme.shapes.pillShape)
                .background(if (isBar) AppTheme.colorScheme.primary else Color.Transparent)
                .clickable { onModeSelected(StatsChartMode.BAR) },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(18.dp)) {
                val barW = 2.2.dp.toPx()
                val gap = 2.2.dp.toPx()
                val totalW = barW * 4 + gap * 3
                val startX = (size.width - totalW) / 2f
                val corner = CornerRadius(1.dp.toPx(), 1.dp.toPx())
                val ratios = floatArrayOf(0.35f, 0.56f, 0.76f, 0.96f)

                ratios.forEachIndexed { idx, ratio ->
                    val h = size.height * ratio
                    val x = startX + idx * (barW + gap)
                    drawRoundRect(
                        color = barIconColor,
                        topLeft = Offset(x, size.height - h),
                        size = Size(barW, h),
                        cornerRadius = corner
                    )
                }
            }
        }
    }
}

@Composable
private fun StatsLegendList(
    shares: List<MemberConsumptionShareUiModel>,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(AppTheme.dimensions.spacingSmall)
    ) {
        shares.forEach { share ->
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(AppTheme.dimensions.legendDotSize)
                        .clip(AppTheme.shapes.pillShape)
                        .background(share.memberColor.toComposeColor())
                )
                Spacer(modifier = Modifier.width(AppTheme.dimensions.spacingMedium))
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = AppTheme.colorScheme.onSurface)) {
                            append("${share.name} — ${share.percentage}% ")
                        }
                        withStyle(SpanStyle(color = AppTheme.colorScheme.onSurfaceVariant)) {
                            append("(${share.formattedValue})")
                        }
                    },
                    style = AppTheme.typography.legendItemText
                )
            }
        }
    }
}

@Composable
private fun RecentDayCard(
    day: DayHistoryUiModel,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(AppTheme.shapes.alertCardShape)
            .background(AppTheme.colorScheme.surface)
            .padding(AppTheme.dimensions.dayCardInnerPadding)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = day.dateText,
                style = AppTheme.typography.dayRowDate,
                color = AppTheme.colorScheme.onSurface
            )
            Text(
                text = day.totalText,
                style = AppTheme.typography.dayRowTotal,
                color = AppTheme.colorScheme.onSurface
            )
        }

        Spacer(modifier = Modifier.height(AppTheme.dimensions.spacingTiny))

        Text(
            text = day.breakdownText,
            style = AppTheme.typography.dayRowBreakdown,
            color = AppTheme.colorScheme.onSurfaceVariant
        )
    }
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
