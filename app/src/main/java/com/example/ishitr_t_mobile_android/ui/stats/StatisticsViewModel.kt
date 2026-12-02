package com.example.ishitr_t_mobile_android.ui.stats

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ishitr_t_mobile_android.data.network.NetworkResult
import com.example.ishitr_t_mobile_android.data.repository.StatsRepository
import com.example.ishitr_t_mobile_android.ui.main.MemberAvatarColor
import com.example.ishitr_t_mobile_android.ui.theme.UserRole
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class StatsMetricType(val label: String, val unitSuffix: String) {
    GIGABYTES(label = "ГБ", unitSuffix = "ГБ"),
    MINUTES(label = "Минуты", unitSuffix = "МИН")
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
data class MetricStatsDataset(
    val shares: List<MemberConsumptionShareUiModel>,
    val forecastTitle: String,
    val forecastSubtitle: String,
    val recentDays: List<DayHistoryUiModel>
)

@Immutable
data class StatisticsUiState(
    val userRole: UserRole = UserRole.OWNER,
    val selectedMonth: String = "Сентябрь",
    val availableMonths: List<String> = listOf("Август", "Сентябрь", "Октябрь"),
    val selectedMetric: StatsMetricType = StatsMetricType.GIGABYTES,
    val selectedPeriod: StatsPeriod = StatsPeriod.MONTH,
    val selectedChartMode: StatsChartMode = StatsChartMode.DONUT,
    val recentDaysHeader: String = "ПОСЛЕДНИЕ ДНИ",
    val remoteDataset: MetricStatsDataset? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,

    val ownerGbDataset: MetricStatsDataset = MetricStatsDataset(
        shares = listOf(
            MemberConsumptionShareUiModel(
                id = "mom",
                name = "Мама",
                percentage = 33,
                fraction = 0.33f,
                formattedValue = "9.9 ГБ",
                averageDailyText = "ср. 0.45 ГБ/день",
                memberColor = MemberAvatarColor.RED
            ),
            MemberConsumptionShareUiModel(
                id = "dad",
                name = "Папа",
                percentage = 26,
                fraction = 0.26f,
                formattedValue = "7.8 ГБ",
                averageDailyText = "ср. 0.35 ГБ/день",
                memberColor = MemberAvatarColor.GREEN
            ),
            MemberConsumptionShareUiModel(
                id = "child_1",
                name = "Ребёнок 1",
                percentage = 24,
                fraction = 0.24f,
                formattedValue = "7.2 ГБ",
                averageDailyText = "ср. 0.32 ГБ/день",
                memberColor = MemberAvatarColor.BLUE
            ),
            MemberConsumptionShareUiModel(
                id = "child_2",
                name = "Ребёнок 2",
                percentage = 17,
                fraction = 0.17f,
                formattedValue = "5.1 ГБ",
                averageDailyText = "ср. 0.23 ГБ/день",
                memberColor = MemberAvatarColor.ORANGE
            )
        ),
        forecastTitle = "Прогноз исчерпания общего пакета",
        forecastSubtitle = "При текущем темпе общий пакет группы закончится 25 октября",
        recentDays = listOf(
            DayHistoryUiModel(
                dateText = "5 октября",
                totalText = "3.9 ГБ",
                breakdownText = "Мама 2.1 ГБ · Папа 1.8 ГБ"
            ),
            DayHistoryUiModel(
                dateText = "4 октября",
                totalText = "2.8 ГБ",
                breakdownText = "Папа 1.4 ГБ · Ребёнок 1 0.9 ГБ · Мама 0.5 ГБ"
            )
        )
    ),

    val ownerMinutesDataset: MetricStatsDataset = MetricStatsDataset(
        shares = listOf(
            MemberConsumptionShareUiModel(
                id = "mom",
                name = "Мама",
                percentage = 40,
                fraction = 0.40f,
                formattedValue = "98 мин",
                averageDailyText = "ср. 8 мин/день",
                memberColor = MemberAvatarColor.RED
            ),
            MemberConsumptionShareUiModel(
                id = "dad",
                name = "Папа",
                percentage = 30,
                fraction = 0.30f,
                formattedValue = "74 мин",
                averageDailyText = "ср. 6 мин/день",
                memberColor = MemberAvatarColor.GREEN
            ),
            MemberConsumptionShareUiModel(
                id = "child_1",
                name = "Ребёнок 1",
                percentage = 18,
                fraction = 0.18f,
                formattedValue = "44 мин",
                averageDailyText = "ср. 4 мин/день",
                memberColor = MemberAvatarColor.BLUE
            ),
            MemberConsumptionShareUiModel(
                id = "child_2",
                name = "Ребёнок 2",
                percentage = 12,
                fraction = 0.12f,
                formattedValue = "29 мин",
                averageDailyText = "ср. 2.5 мин/день",
                memberColor = MemberAvatarColor.ORANGE
            )
        ),
        forecastTitle = "Прогноз исчерпания общего пакета",
        forecastSubtitle = "При текущем темпе общего пакета минут хватит на 18 дней",
        recentDays = listOf(
            DayHistoryUiModel(
                dateText = "5 октября",
                totalText = "97 МИН",
                breakdownText = "Мама 52 мин · Папа 45 мин"
            ),
            DayHistoryUiModel(
                dateText = "4 октября",
                totalText = "64 МИН",
                breakdownText = "Папа 30 мин · Ребёнок 1 20 мин · Мама 14 мин"
            )
        )
    ),

    val clientGbDataset: MetricStatsDataset = MetricStatsDataset(
        shares = listOf(
            MemberConsumptionShareUiModel(
                id = "self_used",
                name = "Потрачено мной",
                percentage = 82,
                fraction = 0.82f,
                formattedValue = "8.2 ГБ из 10 ГБ",
                averageDailyText = "моё среднее: 0.35 ГБ/день",
                memberColor = MemberAvatarColor.GREEN
            ),
            MemberConsumptionShareUiModel(
                id = "self_left",
                name = "Мой остаток лимита",
                percentage = 18,
                fraction = 0.18f,
                formattedValue = "1.8 ГБ доступно",
                averageDailyText = "статус: не заблокирован",
                memberColor = MemberAvatarColor.GREY
            )
        ),
        forecastTitle = "Мой прогноз исчерпания",
        forecastSubtitle = "Свой прогноз: при среднем расходе 0.35 ГБ/день лимит закончится 22 октября",
        recentDays = listOf(
            DayHistoryUiModel(
                dateText = "5 октября",
                totalText = "1.8 ГБ",
                breakdownText = "Только моё потребление за день"
            ),
            DayHistoryUiModel(
                dateText = "4 октября",
                totalText = "1.4 ГБ",
                breakdownText = "Только моё потребление за день"
            )
        )
    ),

    val clientMinutesDataset: MetricStatsDataset = MetricStatsDataset(
        shares = listOf(
            MemberConsumptionShareUiModel(
                id = "self_used",
                name = "Потрачено мной",
                percentage = 37,
                fraction = 0.37f,
                formattedValue = "74 мин из 200 мин",
                averageDailyText = "моё среднее: 6 мин/день",
                memberColor = MemberAvatarColor.GREEN
            ),
            MemberConsumptionShareUiModel(
                id = "self_left",
                name = "Мой остаток лимита",
                percentage = 63,
                fraction = 0.63f,
                formattedValue = "126 мин доступно",
                averageDailyText = "статус: не заблокирован",
                memberColor = MemberAvatarColor.GREY
            )
        ),
        forecastTitle = "Мой прогноз исчерпания",
        forecastSubtitle = "Свой прогноз: при среднем расходе 6 мин/день лимита хватит до конца месяца",
        recentDays = listOf(
            DayHistoryUiModel(
                dateText = "5 октября",
                totalText = "45 МИН",
                breakdownText = "Только мои звонки за день"
            ),
            DayHistoryUiModel(
                dateText = "4 октября",
                totalText = "30 МИН",
                breakdownText = "Только мои звонки за день"
            )
        )
    )
) {
    val topBarTitle: String
        get() = if (userRole.isOwner) "Статистика семьи" else "Моя статистика"

    val historyButtonText: String
        get() = if (userRole.isOwner) "История изменений" else "История моих лимитов"

    val currentDataset: MetricStatsDataset
        get() = remoteDataset ?: when {
            userRole.isOwner && selectedMetric == StatsMetricType.GIGABYTES -> ownerGbDataset
            userRole.isOwner && selectedMetric == StatsMetricType.MINUTES -> ownerMinutesDataset
            !userRole.isOwner && selectedMetric == StatsMetricType.GIGABYTES -> clientGbDataset
            else -> clientMinutesDataset
        }
}

sealed interface StatisticsUiEvent {
    data class OnRoleChanged(val role: UserRole) : StatisticsUiEvent
    data object OnBackClick : StatisticsUiEvent
    data object OnMonthFilterClick : StatisticsUiEvent
    data class OnMetricSelected(val metric: StatsMetricType) : StatisticsUiEvent
    data class OnPeriodSelected(val period: StatsPeriod) : StatisticsUiEvent
    data class OnChartModeSelected(val mode: StatsChartMode) : StatisticsUiEvent
    data object OnForecastClick : StatisticsUiEvent
    data object OnHistoryClick : StatisticsUiEvent
}

class StatisticsViewModel(
    initialRole: UserRole = UserRole.OWNER,
    private val statsRepository: StatsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(StatisticsUiState(userRole = initialRole))
    val uiState: StateFlow<StatisticsUiState> = _uiState.asStateFlow()

    init {
        loadStats()
    }

    fun setRole(role: UserRole) {
        val roleChanged = _uiState.value.userRole != role
        _uiState.update { it.copy(userRole = role, errorMessage = null) }
        if (roleChanged) {
            loadStats()
        }
    }

    fun onEvent(event: StatisticsUiEvent) {
        when (event) {
            is StatisticsUiEvent.OnRoleChanged -> {
                _uiState.update { it.copy(userRole = event.role, errorMessage = null) }
                loadStats()
            }
            StatisticsUiEvent.OnBackClick -> Unit
            StatisticsUiEvent.OnMonthFilterClick -> {
                _uiState.update { current ->
                    val nextIndex = (current.availableMonths.indexOf(current.selectedMonth) + 1) %
                            current.availableMonths.size
                    current.copy(selectedMonth = current.availableMonths[nextIndex], errorMessage = null)
                }
                loadStats()
            }
            is StatisticsUiEvent.OnMetricSelected -> {
                _uiState.update { it.copy(selectedMetric = event.metric, errorMessage = null) }
                loadStats()
            }
            is StatisticsUiEvent.OnPeriodSelected -> {
                _uiState.update { it.copy(selectedPeriod = event.period, errorMessage = null) }
                loadStats()
            }
            is StatisticsUiEvent.OnChartModeSelected -> {
                _uiState.update { it.copy(selectedChartMode = event.mode) }
            }
            StatisticsUiEvent.OnForecastClick -> Unit
            StatisticsUiEvent.OnHistoryClick -> Unit
        }
    }

    fun loadStats() {
        val current = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (
                val result = statsRepository.loadDataset(
                    userRole = current.userRole,
                    metric = current.selectedMetric,
                    period = current.selectedPeriod,
                    month = current.selectedMonth
                )
            ) {
                is NetworkResult.Success -> {
                    _uiState.update {
                        it.copy(
                            remoteDataset = result.data,
                            isLoading = false,
                            errorMessage = null
                        )
                    }
                }
                is NetworkResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = result.error.userMessage
                        )
                    }
                }
            }
        }
    }
}