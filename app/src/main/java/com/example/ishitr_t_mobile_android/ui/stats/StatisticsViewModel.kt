package com.example.ishitr_t_mobile_android.ui.stats

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ishitr_t_mobile_android.data.model.BillingPeriod
import com.example.ishitr_t_mobile_android.data.model.GroupForecast
import com.example.ishitr_t_mobile_android.data.model.GroupStatistics
import com.example.ishitr_t_mobile_android.data.model.ResourceType
import com.example.ishitr_t_mobile_android.data.network.NetworkResult
import com.example.ishitr_t_mobile_android.data.repository.GroupRepository
import com.example.ishitr_t_mobile_android.data.repository.StatsRepository
import com.example.ishitr_t_mobile_android.ui.common.formatTrafficAmount
import com.example.ishitr_t_mobile_android.ui.main.MemberAvatarColor
import com.example.ishitr_t_mobile_android.ui.main.formatRussianDate
import com.example.ishitr_t_mobile_android.ui.theme.UserRole
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt

enum class StatsMetricType(val label: String, val unitSuffix: String) {
    GIGABYTES(label = "ГБ", unitSuffix = "ГБ"),
    MINUTES(label = "Минуты", unitSuffix = "МИН");

    fun toResourceType(): ResourceType = when (this) {
        GIGABYTES -> ResourceType.TRAFFIC
        MINUTES -> ResourceType.MINUTES
    }
}

enum class StatsPeriod(val label: String) {
    WEEK(label = "Нед"),
    MONTH(label = "Мес"),
    YEAR(label = "Год")
}

enum class StatsChartMode {
    DONUT,
    BAR
}

@Immutable
data class MemberConsumptionShareUiModel(
    val id: String,
    val name: String,
    val percentage: Int,
    val fraction: Float,
    val formattedValue: String,
    val averageDailyText: String,
    val memberColor: MemberAvatarColor
)

@Immutable
data class DayHistoryUiModel(
    val dateText: String,
    val totalText: String,
    val breakdownText: String
)

@Immutable
data class PeriodBarUiModel(
    val id: String,
    val label: String,
    val totalRatio: Float,
    val shares: List<MemberConsumptionShareUiModel>
)

@Immutable
data class MetricStatsDataset(
    val shares: List<MemberConsumptionShareUiModel> = emptyList(),
    val periodBars: List<PeriodBarUiModel> = emptyList(),
    val forecastTitle: String? = null,
    val forecastSubtitle: String? = null,
    val recentDays: List<DayHistoryUiModel> = emptyList(),
    val isArchived: Boolean = false
)

@Immutable
data class StatisticsUiState(
    val groupId: Int? = null,
    val currentUserId: Int? = null,
    val userRole: UserRole = UserRole.CLIENT,
    val availablePeriods: List<BillingPeriod> = emptyList(),
    val selectedPeriodId: Int? = null,
    val periodOptions: List<StatisticsPeriodOption> = emptyList(),
    val selectedMetric: StatsMetricType = StatsMetricType.GIGABYTES,
    val selectedPeriod: StatsPeriod = StatsPeriod.MONTH,
    val selectedChartMode: StatsChartMode = StatsChartMode.DONUT,
    val recentDaysHeader: String = "ПОСЛЕДНИЕ ДНИ",
    val dataset: MetricStatsDataset = MetricStatsDataset(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val selectedBarId: String = ""
) {
    val topBarTitle: String
        get() = if (userRole.isOwner) "Статистика семьи" else "Моя статистика"

    val historyButtonText: String
        get() = if (userRole.isOwner) "История потреблений" else "История моих лимитов"

    val activePeriodBars: List<PeriodBarUiModel>
        get() = dataset.periodBars

    val hasChartData: Boolean
        get() = when (selectedChartMode) {
            StatsChartMode.DONUT -> dataset.shares.any { it.fraction > 0f }
            StatsChartMode.BAR -> activePeriodBars.any { it.totalRatio > 0f }
        }

    val activeShares: List<MemberConsumptionShareUiModel>
        get() = if (selectedChartMode == StatsChartMode.BAR && activePeriodBars.isNotEmpty()) {
            activePeriodBars.find { it.id == selectedBarId }?.shares
                ?: activePeriodBars.last().shares
        } else {
            dataset.shares
        }
}

sealed interface StatisticsUiEvent {
    data object OnBackClick : StatisticsUiEvent
    data object OnRefresh : StatisticsUiEvent
    data class OnBillingPeriodSelected(val periodId: Int) : StatisticsUiEvent
    data class OnMetricSelected(val metric: StatsMetricType) : StatisticsUiEvent
    data class OnPeriodSelected(val period: StatsPeriod) : StatisticsUiEvent
    data class OnChartModeSelected(val mode: StatsChartMode) : StatisticsUiEvent
    data class OnBarSelected(val barId: String) : StatisticsUiEvent
    data object OnForecastClick : StatisticsUiEvent
    data object OnHistoryClick : StatisticsUiEvent
}

class StatisticsViewModel(
    private val statsRepository: StatsRepository,
    private val groupRepository: GroupRepository,
    initialMetric: StatsMetricType = StatsMetricType.GIGABYTES,
    private val today: () -> LocalDate = { LocalDate.now() }
) : ViewModel() {

    private val _uiState = MutableStateFlow(StatisticsUiState(selectedMetric = initialMetric))
    val uiState: StateFlow<StatisticsUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var periodsLoaded = false

    init {
        viewModelScope.launch {
            groupRepository.state.collect { current ->
                val previous = _uiState.value
                val groupId = current.group?.groupId
                val accessChanged = previous.groupId != groupId || previous.currentUserId != current.userId ||
                    previous.userRole != current.role
                if (accessChanged) {
                    loadJob?.cancel()
                    periodsLoaded = false
                }
                val local = if (accessChanged) StatisticsUiState(
                    selectedMetric = previous.selectedMetric,
                    selectedPeriod = previous.selectedPeriod,
                    selectedChartMode = previous.selectedChartMode
                ) else previous
                _uiState.value = local.copy(
                    groupId = groupId,
                    currentUserId = current.userId,
                    userRole = current.role,
                    isLoading = if (groupId == null) current.isLoading else local.isLoading,
                    errorMessage = if (groupId != null) local.errorMessage else current.error?.userMessage
                        ?: "Активная семейная группа не найдена".takeUnless { current.isLoading }
                )
                if (groupId != null && accessChanged) loadStats()
            }
        }
    }

    fun onEvent(event: StatisticsUiEvent) {
        when (event) {
            StatisticsUiEvent.OnBackClick,
            StatisticsUiEvent.OnForecastClick,
            StatisticsUiEvent.OnHistoryClick -> Unit

            StatisticsUiEvent.OnRefresh -> loadStats(refreshPeriods = true)

            is StatisticsUiEvent.OnBillingPeriodSelected -> {
                val state = _uiState.value
                if (state.selectedPeriodId == event.periodId ||
                    state.periodOptions.none { it.id == event.periodId }
                ) return
                loadStats { it.copy(selectedPeriodId = event.periodId) }
            }

            is StatisticsUiEvent.OnMetricSelected -> {
                if (_uiState.value.selectedMetric == event.metric) return
                loadStats { it.copy(selectedMetric = event.metric) }
            }

            is StatisticsUiEvent.OnPeriodSelected -> {
                if (_uiState.value.selectedPeriod == event.period) return
                loadStats { it.copy(selectedPeriod = event.period) }
            }

            is StatisticsUiEvent.OnChartModeSelected -> {
                _uiState.update { it.copy(selectedChartMode = event.mode) }
            }

            is StatisticsUiEvent.OnBarSelected -> {
                _uiState.update { state ->
                    if (state.activePeriodBars.any { it.id == event.barId }) state.copy(selectedBarId = event.barId) else state
                }
            }
        }
    }

    fun loadStats() = loadStats(refreshPeriods = false)

    private fun loadStats(
        refreshPeriods: Boolean = false,
        selection: (StatisticsUiState) -> StatisticsUiState = { it }
    ) {
        val groupId = _uiState.value.groupId
        loadJob?.cancel()
        _uiState.update {
            val updated = selection(it)
            val currentDate = today()
            val options = buildPeriodOptions(updated.availablePeriods, updated.selectedPeriod, currentDate)
            updated.copy(
                selectedPeriodId = resolvePeriodId(updated, options, currentDate),
                periodOptions = options,
                dataset = MetricStatsDataset(),
                selectedBarId = "",
                isLoading = groupId != null || it.isLoading,
                errorMessage = it.errorMessage.takeIf { groupId == null }
            )
        }
        if (groupId == null) return
        if (refreshPeriods) periodsLoaded = false
        loadJob = viewModelScope.launch { fetchStats(groupId) }
    }

    private suspend fun fetchStats(groupId: Int) {
        var archiveError: String? = null
        if (!periodsLoaded) {
            val result = statsRepository.getPeriods(groupId)
            currentCoroutineContext().ensureActive()
            when (result) {
                is NetworkResult.Success -> {
                    periodsLoaded = true
                    val periods = result.data.distinctBy { it.periodId }
                    _uiState.update { state ->
                        val selected = periods.find { it.periodId == state.selectedPeriodId }
                            ?: periods.firstOrNull { it.isCurrent } ?: periods.firstOrNull()
                        val updated = state.copy(availablePeriods = periods, selectedPeriodId = selected?.periodId)
                        val currentDate = today()
                        val options = buildPeriodOptions(periods, state.selectedPeriod, currentDate)
                        updated.copy(
                            selectedPeriodId = resolvePeriodId(updated, options, currentDate),
                            periodOptions = options
                        )
                    }
                }
                is NetworkResult.Error -> archiveError = "Не удалось загрузить архив периодов: ${result.error.userMessage}"
            }
        }

        val state = _uiState.value
        if (state.selectedPeriod == StatsPeriod.YEAR && archiveError != null) {
            showError(archiveError)
            return
        }
        val selectedPeriod = state.availablePeriods.find { it.periodId == state.selectedPeriodId }
        val resourceType = state.selectedMetric.toResourceType()
        // The forecast describes the selected billing period, not the rolling window.
        val result = statsRepository.loadStatisticsBundle(
            groupId = groupId,
            periodId = state.selectedPeriodId,
            resourceType = resourceType,
            includeForecast = selectedPeriod?.isCurrent ?: true
        )
        currentCoroutineContext().ensureActive()
        val bundle = when (result) {
            is NetworkResult.Success -> result.data
            is NetworkResult.Error -> {
                showError(result.error.userMessage)
                return
            }
        }
        val selected = bundle.statistics
        val periodRange = billingDates(selectedPeriod?.periodStart ?: selected.periodStart, selectedPeriod?.periodEnd ?: selected.periodEnd)
        if (periodRange == null) {
            showError("Не удалось определить даты расчётного периода")
            return
        }
        val isArchived = selected.isArchived || selectedPeriod?.isActive == false
        val anchor = periodAnchor(periodRange.endInclusive, isArchived, today())
        val window = when (state.selectedPeriod) {
            StatsPeriod.WEEK -> anchor.minusDays(6)..anchor
            StatsPeriod.MONTH -> periodRange
            StatsPeriod.YEAR -> anchor.minusYears(1).plusDays(1)..anchor
        }

        val sources = mutableListOf(selected to periodRange)
        val needsArchive = state.selectedPeriod == StatsPeriod.YEAR ||
            (state.selectedPeriod == StatsPeriod.WEEK && window.start < periodRange.start)
        if (needsArchive) {
            if (archiveError != null) {
                showError(archiveError)
                return
            }
            for (period in state.availablePeriods) {
                if (period.periodId == selected.periodId || period.periodId == state.selectedPeriodId) continue
                val dates = billingDates(period.periodStart, period.periodEnd)
                if (dates == null) {
                    showError("Не удалось определить даты архивного периода")
                    return
                }
                if (dates.start > window.endInclusive || dates.endInclusive < window.start) continue
                val archived = statsRepository.getStatistics(groupId, period.periodId, resourceType)
                currentCoroutineContext().ensureActive()
                when (archived) {
                    is NetworkResult.Success -> sources += archived.data to dates
                    is NetworkResult.Error -> {
                        showError("Не удалось загрузить статистику архивного периода: ${archived.error.userMessage}")
                        return
                    }
                }
            }
        }

        val dataset = buildDataset(state, sources, window, isArchived, bundle.forecast)
        currentCoroutineContext().ensureActive()
        _uiState.update {
            it.copy(
                dataset = dataset,
                selectedBarId = dataset.periodBars.lastOrNull { bar -> bar.totalRatio > 0f }?.id
                    ?: dataset.periodBars.lastOrNull()?.id.orEmpty(),
                isLoading = false,
                errorMessage = null
            )
        }
    }

    private fun showError(message: String) {
        _uiState.update { it.copy(isLoading = false, errorMessage = message) }
    }

    private fun buildDataset(
        state: StatisticsUiState,
        sources: List<Pair<GroupStatistics, ClosedRange<LocalDate>>>,
        window: ClosedRange<LocalDate>,
        isArchived: Boolean,
        forecast: GroupForecast?
    ): MetricStatsDataset {
        val metric = state.selectedMetric
        val palette = listOf(MemberAvatarColor.RED, MemberAvatarColor.GREEN, MemberAvatarColor.BLUE, MemberAvatarColor.ORANGE)
        val names = linkedMapOf<Int, String>()
        val totals = mutableMapOf<Int, Double>()
        val days = sortedMapOf<LocalDate, MutableMap<Int, Double>>()
        for ((stats, dates) in sources) {
            for (member in stats.members) {
                if (!state.userRole.isOwner && member.userId != state.currentUserId) continue
                names.putIfAbsent(member.userId, member.name)
                var windowTotal = 0.0
                for (entry in member.daily) {
                    val date = parseDate(entry.date) ?: continue
                    if (date !in window || date !in dates) continue
                    val value = if (metric == StatsMetricType.GIGABYTES) entry.trafficGb else entry.minutes.toDouble()
                    val day = days.getOrPut(date) { mutableMapOf() }
                    day[member.userId] = (day[member.userId] ?: 0.0) + value
                    windowTotal += value
                }
                // Only a full billing period can use the server's totals without including out-of-window usage.
                val value = if (state.selectedPeriod == StatsPeriod.MONTH ||
                    (state.selectedPeriod == StatsPeriod.YEAR && dates.start in window && dates.endInclusive in window)
                ) {
                    if (metric == StatsMetricType.GIGABYTES) member.totalTrafficGb else member.totalMinutes.toDouble()
                } else windowTotal
                totals[member.userId] = (totals[member.userId] ?: 0.0) + value
            }
        }

        fun shares(values: Map<Int, Double>, includeForecast: Boolean = false): List<MemberConsumptionShareUiModel> {
            val total = values.values.sum()
            return names.entries.mapIndexed { index, (id, name) ->
                val used = values[id] ?: 0.0
                val fraction = if (total > 0.0) (used / total).toFloat().coerceIn(0f, 1f) else 0f
                val avg = if (includeForecast) forecast?.members?.find { it.userId == id }?.avgDailyConsumption else null
                MemberConsumptionShareUiModel(
                    id = id.toString(),
                    name = name,
                    percentage = (fraction * 100f).roundToInt(),
                    fraction = fraction,
                    formattedValue = formatMetricValue(used, metric),
                    averageDailyText = avg?.let { "ср. ${formatDailyAvg(it, metric)}" }.orEmpty(),
                    memberColor = palette[index % palette.size]
                )
            }
        }

        val monthlyBucketDays = if (ChronoUnit.DAYS.between(window.start, window.endInclusive) < 7) 1L else 7L
        fun bucketStart(date: LocalDate): LocalDate = when (state.selectedPeriod) {
            StatsPeriod.WEEK -> date
            StatsPeriod.MONTH -> window.start.plusDays(
                ChronoUnit.DAYS.between(window.start, date) / monthlyBucketDays * monthlyBucketDays
            )
            StatsPeriod.YEAR -> date.withDayOfMonth(1)
        }

        val buckets = sortedMapOf<LocalDate, MutableMap<Int, Double>>()
        when (state.selectedPeriod) {
            StatsPeriod.WEEK, StatsPeriod.MONTH -> {
                val step = if (state.selectedPeriod == StatsPeriod.WEEK) 1L else monthlyBucketDays
                var date = window.start
                while (date <= window.endInclusive) {
                    buckets[date] = mutableMapOf()
                    date = date.plusDays(step)
                }
            }
            StatsPeriod.YEAR -> {
                var month = YearMonth.from(window.start)
                val lastMonth = YearMonth.from(window.endInclusive)
                while (month <= lastMonth) {
                    buckets[month.atDay(1)] = mutableMapOf()
                    month = month.plusMonths(1)
                }
            }
        }
        days.forEach { (date, values) ->
            val bucket = buckets.getOrPut(bucketStart(date)) { mutableMapOf() }
            for ((id, value) in values) bucket[id] = (bucket[id] ?: 0.0) + value
        }
        val maxTotal = buckets.values.maxOfOrNull { it.values.sum() } ?: 0.0
        val periodBars = buckets.map { (date, values) ->
            PeriodBarUiModel(
                id = date.toString(),
                label = if (state.selectedPeriod == StatsPeriod.YEAR) "%02d".format(Locale.ROOT, date.monthValue)
                    else "%02d.%02d".format(Locale.ROOT, date.dayOfMonth, date.monthValue),
                totalRatio = if (maxTotal > 0.0) (values.values.sum() / maxTotal).toFloat() else 0f,
                shares = shares(values).filter { it.fraction > 0f }
            )
        }

        val recentDays = days.entries.reversed().asSequence().mapNotNull { (date, values) ->
            val total = values.values.sum()
            if (total <= 0.0) return@mapNotNull null
            val breakdown = if (state.userRole.isOwner) {
                names.entries.mapNotNull { (id, name) ->
                    values[id]?.takeIf { it > 0.0 }?.let { "$name ${formatMetricValue(it, metric)}" }
                }.joinToString(" · ")
            } else "Только моё потребление за день"
            DayHistoryUiModel(formatRussianDate(date.toString()), formatMetricValue(total, metric), breakdown)
        }.take(10).toList()

        val (forecastTitle, forecastSubtitle) = if (!isArchived || state.selectedPeriod == StatsPeriod.MONTH) {
            buildForecastTexts(forecast, state.userRole, state.currentUserId, metric, isArchived)
        } else null to null
        return MetricStatsDataset(shares(totals, includeForecast = true), periodBars, forecastTitle, forecastSubtitle, recentDays, isArchived)
    }

    private fun buildForecastTexts(
        forecast: GroupForecast?,
        userRole: UserRole,
        currentUserId: Int?,
        metric: StatsMetricType,
        isArchived: Boolean
    ): Pair<String?, String?> {
        if (isArchived) {
            return "Архивный период" to "Период завершён, прогноз доступен только для активного периода"
        }
        if (forecast == null) return null to null

        val title = if (userRole.isOwner) "Прогноз исчерпания" else "Мой прогноз исчерпания"
        if (!userRole.isOwner) {
            val selfForecast = forecast.members.find { it.userId == currentUserId }
                ?: forecast.members.firstOrNull()
            if (selfForecast != null) {
                val dateText = selfForecast.predictedExhaustionDate.takeIf { it.isNotBlank() }?.let(::formatRussianDate)
                val subtitle = when {
                    dateText == null -> "Пока недостаточно данных для даты прогноза"
                    selfForecast.isReliable -> "При расходе ${formatDailyAvg(selfForecast.avgDailyConsumption, metric)} лимит закончится $dateText"
                    else -> "Пока недостаточно данных (< 3 дней). Расчётный период до $dateText"
                }
                return title to subtitle
            }
        }

        val dateText = forecast.predictedExhaustionDate.takeIf { it.isNotBlank() }?.let(::formatRussianDate)
        val subtitle = when {
            dateText == null -> "Пока недостаточно данных для даты прогноза"
            forecast.isReliable -> "При текущем темпе (${formatDailyAvg(forecast.avgDailyConsumption, metric)}) пакет закончится $dateText"
            else -> "Пока недостаточно данных (< 3 дней). Пакет действует до $dateText"
        }
        return title to subtitle
    }
}

private fun parseDate(value: String): LocalDate? = runCatching { LocalDate.parse(value.substringBefore('T')) }.getOrNull()

private fun billingDates(start: String, end: String): ClosedRange<LocalDate>? {
    val first = parseDate(start) ?: return null
    val last = parseDate(end) ?: return null
    return (first..last).takeUnless { it.isEmpty() }
}

private fun formatMetricValue(value: Double, metric: StatsMetricType): String = when (metric) {
    StatsMetricType.GIGABYTES -> "${formatTrafficAmount(value)} ГБ"
    StatsMetricType.MINUTES -> "${value.roundToInt()} мин"
}

private fun formatDailyAvg(value: Double, metric: StatsMetricType): String = when (metric) {
    StatsMetricType.GIGABYTES -> "${formatTrafficAmount(value)} ГБ/день"
    StatsMetricType.MINUTES -> String.format(Locale.US, "%.1f мин/день", value)
}

@Immutable
data class StatisticsPeriodOption(
    val id: Int,
    val year: Int,
    val label: String,
    val selectedLabel: String
)

private fun periodAnchor(end: LocalDate, isArchived: Boolean, today: LocalDate): LocalDate =
    if (isArchived) end else minOf(today, end)

private fun buildPeriodOptions(
    periods: List<BillingPeriod>,
    mode: StatsPeriod,
    today: LocalDate
): List<StatisticsPeriodOption> = periods.mapNotNull { period ->
    val dates = billingDates(period.periodStart, period.periodEnd) ?: return@mapNotNull null
    val anchor = periodAnchor(dates.endInclusive, !period.isActive, today)
    val date = if (mode == StatsPeriod.MONTH) dates.start else anchor
    val (label, selectedLabel) = when (mode) {
        StatsPeriod.MONTH -> {
            val month = date.month.getDisplayName(java.time.format.TextStyle.FULL_STANDALONE, Locale.forLanguageTag("ru"))
                .replaceFirstChar { it.uppercaseChar() }
            month to "$month ${date.year}"
        }
        StatsPeriod.WEEK -> {
            val start = anchor.minusDays(6)
            val startLabel = if (start.year == anchor.year) start.format(shortPeriodDate)
                else start.format(fullPeriodDate)
            val range = "$startLabel–${anchor.format(shortPeriodDate)}"
            range to range
        }
        StatsPeriod.YEAR -> date.year.toString().let { it to it }
    }
    date to StatisticsPeriodOption(period.periodId, date.year, label, selectedLabel)
}.sortedByDescending { it.first }.map { it.second }.let { options ->
    if (mode == StatsPeriod.YEAR) options.distinctBy { it.year } else options
}

private fun resolvePeriodId(
    state: StatisticsUiState,
    options: List<StatisticsPeriodOption>,
    today: LocalDate
): Int? {
    if (state.selectedPeriod != StatsPeriod.YEAR || options.any { it.id == state.selectedPeriodId }) {
        return state.selectedPeriodId
    }
    val selected = state.availablePeriods.find { it.periodId == state.selectedPeriodId }
    val year = selected?.let { period ->
        parseDate(period.periodEnd)?.let { periodAnchor(it, !period.isActive, today).year }
    }
    return options.firstOrNull { it.year == year }?.id ?: options.firstOrNull()?.id ?: state.selectedPeriodId
}

private val shortPeriodDate = java.time.format.DateTimeFormatter.ofPattern("dd.MM", Locale.ROOT)
private val fullPeriodDate = java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.ROOT)
