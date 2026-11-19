package com.example.ishitr_t_mobile_android.ui.stats

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.ishitr_t_mobile_android.ui.main.toComposeColor
import com.example.ishitr_t_mobile_android.ui.theme.AppTheme
import com.example.ishitr_t_mobile_android.ui.theme.IshitrtmobileandroidTheme
import com.example.ishitr_t_mobile_android.ui.theme.TMobileAlertBanner
import com.example.ishitr_t_mobile_android.ui.theme.TMobileBackTopBar
import com.example.ishitr_t_mobile_android.ui.theme.TMobileDropdownPill
import com.example.ishitr_t_mobile_android.ui.theme.TMobileMenuRowCard
import com.example.ishitr_t_mobile_android.ui.theme.TMobileRoleSwitcherBar
import com.example.ishitr_t_mobile_android.ui.theme.TMobileSegmentedPillToggle
import com.example.ishitr_t_mobile_android.ui.theme.UserRole
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun StatisticsScreen(
    userRole: UserRole = UserRole.OWNER,
    onRoleChange: (UserRole) -> Unit = {},
    viewModel: StatisticsViewModel = remember { StatisticsViewModel(initialRole = userRole) },
    onBackClick: () -> Unit = {}
) {
    LaunchedEffect(userRole) {
        viewModel.setRole(userRole)
    }

    val uiState by viewModel.uiState.collectAsState()

    StatisticsScreenContent(
        state = uiState,
        onEvent = { event ->
            when (event) {
                is StatisticsUiEvent.OnRoleChanged -> {
                    viewModel.onEvent(event)
                    onRoleChange(event.role)
                }
                StatisticsUiEvent.OnBackClick -> onBackClick()
                else -> viewModel.onEvent(event)
            }
        }
    )
}

/**
 * Stateless-верстка экрана статистики с поддержкой ролей OWNER / CLIENT.
 */
@Composable
fun StatisticsScreenContent(
    state: StatisticsUiState,
    onEvent: (StatisticsUiEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val metricOptions = StatsMetricType.entries
    val periodOptions = StatsPeriod.entries
    val dataset = state.currentDataset

    Scaffold(
        modifier = modifier,
        containerColor = AppTheme.colorScheme.background,
        topBar = {
            Column {
                TMobileBackTopBar(
                    title = state.topBarTitle,
                    onBackClick = { onEvent(StatisticsUiEvent.OnBackClick) }
                )
                TMobileRoleSwitcherBar(
                    currentRole = state.userRole,
                    onRoleSelected = { onEvent(StatisticsUiEvent.OnRoleChanged(it)) }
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
            // 2. Top Controls Row: слева «Сентябрь ▼», справа [ ГБ | Минуты ]
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AppTheme.dimensions.cardSpacing),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TMobileDropdownPill(
                    text = state.selectedMonth,
                    modifier = Modifier.weight(0.44f),
                    onClick = { onEvent(StatisticsUiEvent.OnMonthFilterClick) }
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

            Spacer(modifier = Modifier.height(AppTheme.dimensions.cardSpacing))

            // 3. Chart Area (Donut Chart / Bar Chart с плавным переключением)
            Crossfade(
                targetState = Pair(state.selectedChartMode, dataset.shares),
                label = "ChartAreaCrossfade"
            ) { (chartMode, activeShares) ->
                when (chartMode) {
                    StatsChartMode.DONUT -> FamilyDonutChart(shares = activeShares)
                    StatsChartMode.BAR -> FamilyBarChart(shares = activeShares)
                }
            }

            Spacer(modifier = Modifier.height(AppTheme.dimensions.cardSpacing))

            // 4. Chart Control Bar: слева широкая капсула [ Нед | Мес | Год ], справа [ ⭕ | 📊 ]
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

            // 5. Legend List (для OWNER — все участники + среднее каждого; для CLIENT — только своё потребление и остаток)
            StatsLegendList(shares = dataset.shares)

            Spacer(modifier = Modifier.height(AppTheme.dimensions.spacingLarge))

            // 6. Forecast Card (Групповой прогноз для OWNER / Личный прогноз для CLIENT)
            TMobileAlertBanner(
                title = dataset.forecastTitle,
                subtitle = dataset.forecastSubtitle,
                leadingEmoji = "⚡",
                onClick = { onEvent(StatisticsUiEvent.OnForecastClick) }
            )

            Spacer(modifier = Modifier.height(AppTheme.dimensions.spacingExtraLarge))

            // 7. Recent Days Section (История по дням)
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

/**
 * Вариант А — Donut Chart (Кольцевая диаграмма со скругленными концами сегментов внахлест)
 */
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

/**
 * Вариант Б — Bar Chart (Столбчатая гистограмма с полукруглым куполом сверху и плоским основанием)
 */
@Composable
private fun FamilyBarChart(
    shares: List<MemberConsumptionShareUiModel>,
    modifier: Modifier = Modifier
) {
    val sortedShares = remember(shares) { shares.sortedBy { it.percentage } }
    val maxFraction = remember(sortedShares) {
        (sortedShares.maxOfOrNull { it.fraction } ?: 1f).coerceAtLeast(0.01f)
    }
    val maxBarHeight = 140.dp
    val barShape = remember {
        RoundedCornerShape(
            topStartPercent = 50,
            topEndPercent = 50,
            bottomStartPercent = 0,
            bottomEndPercent = 0
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(AppTheme.dimensions.chartAreaHeight),
        contentAlignment = Alignment.BottomCenter
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.padding(bottom = 6.dp)
        ) {
            sortedShares.forEach { share ->
                val targetRatio = (share.fraction / maxFraction).coerceIn(0.2f, 1f)
                val animatedRatio by animateFloatAsState(
                    targetValue = targetRatio,
                    animationSpec = tween(durationMillis = 350),
                    label = "BarHeightAnimation"
                )
                val barHeight = maxBarHeight * animatedRatio

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Box(
                        modifier = Modifier
                            .width(34.dp)
                            .height(barHeight)
                            .clip(barShape)
                            .background(share.memberColor.toComposeColor())
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "${share.percentage}%",
                        style = AppTheme.typography.chartPercentLabel,
                        color = AppTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * Переключатель вида диаграммы [ ⭕ | 📊 ]
 */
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

/**
 * 5. Legend List (Легенда участников + среднее потребление)
 */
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
                            append("(${share.formattedValue} · ${share.averageDailyText})")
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