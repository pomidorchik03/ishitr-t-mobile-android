package com.example.ishitr_t_mobile_android.ui.history

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ishitr_t_mobile_android.data.model.AuditLogEntry
import com.example.ishitr_t_mobile_android.data.model.GroupDetail
import com.example.ishitr_t_mobile_android.data.model.HistoryPage
import com.example.ishitr_t_mobile_android.data.network.NetworkResult
import com.example.ishitr_t_mobile_android.data.repository.GroupRepository
import com.example.ishitr_t_mobile_android.data.repository.StatsRepository
import com.example.ishitr_t_mobile_android.ui.theme.UserRole
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Размер страницы истории (контракт: default 20, максимум 50). */
private const val HISTORY_PAGE_SIZE = 20

/** Подпись фильтра, когда выбраны все загруженные месяцы. */
private const val ALL_MONTHS_LABEL = "Все месяцы"

/**
 * Визуальный тип события: определяет иконку и цвет бейджа в списке истории.
 * Держим в UI-модели, чтобы Compose-слой не зависел от API-контракта напрямую.
 */
enum class HistoryEventKind {
    LIMIT_INCREASE,
    LIMIT_DECREASE,
    MEMBER_ADDED,
    MEMBER_EXCLUDED,
    MEMBER_LEFT,
    OWNERSHIP_TRANSFERRED,
    GROUP_CREATED,
    GROUP_DISBANDED,
    NEUTRAL
}

/** Тональность дельты справа в карточке события. */
enum class HistoryDeltaTone {
    NONE,
    POSITIVE,
    NEGATIVE,
    DANGER
}

@Immutable
data class HistoryItemUiModel(
    val id: Int,
    val title: String,
    val subtitle: String,
    val dateText: String,
    val timeText: String,
    val dateKey: String = "",
    val dateHeader: String = "",
    val monthKey: String = "",
    val deltaText: String = "",
    val deltaTone: HistoryDeltaTone = HistoryDeltaTone.NONE,
    val kind: HistoryEventKind = HistoryEventKind.NEUTRAL
)

/** Одна секция списка — события за конкретный день. */
@Immutable
data class HistoryDayGroupUiModel(
    val dateKey: String,
    val header: String,
    val items: List<HistoryItemUiModel>
)

/** Опция фильтра по месяцу, собранная из уже загруженных событий. */
@Immutable
data class HistoryMonthUiModel(
    val key: String,
    val label: String
)

/** Текущие лимиты участника для верхней сводки на экране «История моих лимитов». */
@Immutable
data class HistoryLimitSummaryUiModel(
    val trafficText: String,
    val minutesText: String
)

@Immutable
data class HistoryUiState(
    val groupId: Int? = null,
    val currentUserId: Int? = null,
    val userRole: UserRole = UserRole.CLIENT,
    val groupName: String? = null,
    val items: List<HistoryItemUiModel> = emptyList(),
    val selectedMonthKey: String? = null,
    val limitSummary: HistoryLimitSummaryUiModel? = null,
    val total: Int = 0,
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val errorMessage: String? = null
) {
    val topBarTitle: String
        get() = if (userRole.isOwner) "История изменений" else "История моих лимитов"

    /** Подзаголовок под топбаром для владельца: «Группа «Семья»». */
    val ownerGroupSubtitle: String
        get() {
            val name = groupName?.takeIf { it.isNotBlank() } ?: return "Группа"
            return "Группа «$name»"
        }

    val emptyText: String
        get() = if (userRole.isOwner) {
            "В группе пока не было изменений"
        } else {
            "Изменений ваших лимитов пока нет"
        }

    /** Месяцы, по которым есть загруженные события (от новых к старым). */
    val monthOptions: List<HistoryMonthUiModel>
        get() = items.asSequence()
            .filter { it.monthKey.isNotBlank() }
            .distinctBy { it.monthKey }
            .map { HistoryMonthUiModel(key = it.monthKey, label = HistoryFormatter.formatMonthLabel(it.monthKey)) }
            .toList()

    val selectedMonthLabel: String
        get() = monthOptions.find { it.key == selectedMonthKey }?.label ?: ALL_MONTHS_LABEL

    val visibleItems: List<HistoryItemUiModel>
        get() = if (selectedMonthKey == null) {
            items
        } else {
            items.filter { it.monthKey == selectedMonthKey }
        }

    /** События, сгруппированные по дням, с заголовком секции. */
    val dayGroups: List<HistoryDayGroupUiModel>
        get() = visibleItems
            .groupBy { it.dateKey }
            .map { (dateKey, dayItems) ->
                HistoryDayGroupUiModel(
                    dateKey = dateKey,
                    header = dayItems.first().dateHeader,
                    items = dayItems
                )
            }

    val showEmptyState: Boolean
        get() = !isLoading && errorMessage == null && items.isEmpty()

    val showMonthEmptyState: Boolean
        get() = !isLoading && errorMessage == null && items.isNotEmpty() && visibleItems.isEmpty()

    /**
     * Нужно ли догружать следующую страницу. При выбранном месяце останавливаемся,
     * когда последняя загруженная запись уже старше этого месяца — более новых
     * совпадений в следующих страницах быть не может (контракт: сортировка DESC).
     */
    val canLoadMore: Boolean
        get() {
            if (!hasMore) return false
            val month = selectedMonthKey ?: return true
            val lastLoadedMonth = items.lastOrNull()?.monthKey?.takeIf { it.isNotBlank() } ?: return true
            return lastLoadedMonth >= month
        }
}

sealed interface HistoryUiEvent {
    data object OnBackClick : HistoryUiEvent
    data object OnRefresh : HistoryUiEvent
    data object OnLoadMore : HistoryUiEvent
    data class OnMonthSelected(val monthKey: String?) : HistoryUiEvent
}

class HistoryViewModel(
    private val statsRepository: StatsRepository,
    private val groupRepository: GroupRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(HistoryUiState())
    val uiState: StateFlow<HistoryUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var entries: List<AuditLogEntry> = emptyList()

    init {
        viewModelScope.launch {
            groupRepository.state.collect { current ->
                val group = current.group
                val previous = _uiState.value
                val accessChanged = previous.currentUserId != current.userId ||
                    previous.groupId != group?.groupId || previous.userRole != current.role
                if (accessChanged) {
                    loadJob?.cancel()
                    entries = emptyList()
                }
                val local = if (accessChanged) HistoryUiState() else previous
                _uiState.value = local.copy(
                    groupId = group?.groupId,
                    currentUserId = current.userId,
                    userRole = current.role,
                    groupName = group?.name,
                    limitSummary = group?.members?.find { it.userId == current.userId }?.let { member ->
                        HistoryLimitSummaryUiModel(
                            trafficText = member.trafficLimit?.takeIf { it.isPersonalLimitSet }
                                ?.let { HistoryFormatter.formatTrafficLimit(it.limitValue) } ?: "—",
                            minutesText = member.minutesLimit?.takeIf { it.isPersonalLimitSet }
                                ?.limitValue?.toInt()?.toString() ?: "—"
                        )
                    },
                    items = formatEntries(group, current.userId, current.role),
                    isLoading = if (group == null) current.isLoading else local.isLoading,
                    errorMessage = if (group != null) local.errorMessage else current.error?.userMessage
                        ?: "Активная семейная группа не найдена".takeUnless { current.isLoading }
                )
                if (group != null && accessChanged) refresh()
            }
        }
    }

    fun onEvent(event: HistoryUiEvent) {
        when (event) {
            HistoryUiEvent.OnBackClick -> Unit
            HistoryUiEvent.OnRefresh -> refresh()
            HistoryUiEvent.OnLoadMore -> loadMore()
            is HistoryUiEvent.OnMonthSelected -> _uiState.update {
                it.copy(selectedMonthKey = event.monthKey)
            }
        }
    }

    fun refresh() {
        val groupId = _uiState.value.groupId ?: return
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(isLoading = true, isLoadingMore = false, errorMessage = null)
            }
            val result = statsRepository.getHistory(groupId, limit = HISTORY_PAGE_SIZE, offset = 0)
            coroutineContext.ensureActive()
            when (result) {
                is NetworkResult.Success -> applyPage(result.data, append = false)
                is NetworkResult.Error -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        isLoadingMore = false,
                        errorMessage = result.error.userMessage
                    )
                }
            }
        }
    }

    private fun loadMore() {
        val state = _uiState.value
        val groupId = state.groupId ?: return
        if (state.isLoading || state.isLoadingMore || !state.hasMore) return

        loadJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true, errorMessage = null) }
            val result = statsRepository.getHistory(groupId, limit = HISTORY_PAGE_SIZE, offset = state.items.size)
            coroutineContext.ensureActive()
            when (result) {
                is NetworkResult.Success -> applyPage(result.data, append = true)
                is NetworkResult.Error -> _uiState.update {
                    it.copy(isLoadingMore = false, errorMessage = result.error.userMessage)
                }
            }
        }
    }

    private fun applyPage(page: HistoryPage, append: Boolean) {
        entries = (if (append) entries + page.items else page.items).distinctBy { it.id }
        val current = groupRepository.state.value
        val items = formatEntries(current.group, current.userId, current.role)
        _uiState.update { current ->
            // При первой загрузке показываем самый свежий месяц; ручной выбор не сбрасываем.
            val selectedMonth = if (append) {
                current.selectedMonthKey
            } else {
                items.firstOrNull { it.monthKey.isNotBlank() }?.monthKey
            }
            current.copy(
                items = items,
                selectedMonthKey = selectedMonth,
                total = page.total,
                hasMore = page.hasMore,
                isLoading = false,
                isLoadingMore = false,
                errorMessage = null
            )
        }
    }

    private fun formatEntries(group: GroupDetail?, userId: Int?, role: UserRole): List<HistoryItemUiModel> {
        val memberNames = group?.members.orEmpty().associate { it.userId to it.name }
        return entries.map { entry ->
            HistoryFormatter.toUiModel(
                entry = entry,
                currentUserId = userId,
                memberNames = memberNames,
                userRole = role
            )
        }
    }
}
