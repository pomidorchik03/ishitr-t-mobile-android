package com.example.ishitr_t_mobile_android.ui.memberdetails

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ishitr_t_mobile_android.data.model.*
import com.example.ishitr_t_mobile_android.data.network.NetworkResult
import com.example.ishitr_t_mobile_android.data.repository.GroupRepository
import com.example.ishitr_t_mobile_android.data.repository.StatsRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.ceil

internal enum class MemberConfirmation { DISCARD, BLOCK, TRANSFER, EXCLUDE }
internal val ResourceType.caption get() = if (this == ResourceType.TRAFFIC) "Интернет" else "Минуты"
internal val ResourceType.unit get() = if (this == ResourceType.TRAFFIC) "ГБ" else "мин"
internal fun amount(value: Double) = value.toBigDecimal().stripTrailingZeros().toPlainString()

internal data class MemberDetailsUiState(
    val member: GroupMember? = null, val tariff: TariffPackage? = null, val pending: Boolean = false,
    val drafts: Map<ResourceType, String> = emptyMap(), val forecast: String? = null,
    val confirmation: MemberConfirmation? = null, val busy: Boolean = false, val done: Boolean = false,
    val message: String? = null
) {
    fun limit(type: ResourceType) = member?.limits?.find { it.resourceType == type }
    fun max(type: ResourceType) = if (type == ResourceType.TRAFFIC) tariff?.totalTrafficGb else tariff?.totalMinutes?.toDouble()
    fun min(type: ResourceType) = max(type)?.let { if (type == ResourceType.MINUTES) ceil(it / 20) else it / 20 }
    fun current(type: ResourceType): Double? = limit(type)?.takeIf { it.isPersonalLimitSet }?.limitValue ?: max(type)
    fun input(type: ResourceType) = drafts[type] ?: current(type)?.let(::amount).orEmpty()
    fun value(type: ResourceType) = input(type).replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }
    fun valid(type: ResourceType): Boolean {
        val n = value(type) ?: return false
        val high = max(type) ?: return false
        return high > 0 && n in (min(type) ?: return false)..high && (type != ResourceType.MINUTES || n % 1 == 0.0)
    }
    val changes get() = drafts.keys.filter { value(it) != current(it) }
    val canSave get() = member != null && !busy && changes.isNotEmpty() && changes.all(::valid)
    val blockedByChange get() = changes.filter { (value(it) ?: Double.MAX_VALUE) < (limit(it)?.usedValue ?: 0.0) }
}

internal class MemberDetailsViewModel(private val groupId: Int, private val memberId: Int,
    private val groups: GroupRepository, private val stats: StatsRepository) : ViewModel() {
    private val _state = MutableStateFlow(MemberDetailsUiState())
    val uiState = _state.asStateFlow()
    private val actor = groups.state.value.userId
    private fun group() = groups.state.value.let { s -> s.group?.takeIf { s.userId == actor && s.role.isOwner &&
        it.groupId == groupId && it.isActive && it.members.any { m -> m.userId == memberId && m.isActive && !m.role.isOwner } } }

    init {
        viewModelScope.launch {
            groups.state.collect {
                val group = group()
                _state.update { s -> if (group == null) MemberDetailsUiState(done = s.done, message = "Участник недоступен") else
                    s.copy(member = group.members.first { it.userId == memberId }, tariff = group.tariffPackage,
                        pending = group.transferPending != null) }
            }
        }
        viewModelScope.launch {
            groups.state.map { group()?.let { it.groupId to it.tariffPackage?.periodEnd } }.distinctUntilChanged().collectLatest { key ->
                _state.update { it.copy(forecast = null) }
                if (key == null) return@collectLatest
                val result = stats.getForecast(groupId, ResourceType.TRAFFIC)
                val f = (result as? NetworkResult.Success)?.data
                val text = when {
                    f == null -> "Прогноз недоступен"
                    !f.isReliable -> "Для прогноза пока недостаточно данных"
                    f.predictedExhaustionDate.isBlank() -> "Расходов пока недостаточно для прогноза даты"
                    else -> runCatching { LocalDate.parse(f.predictedExhaustionDate).format(DateTimeFormatter.ofPattern("dd.MM")) }
                        .getOrNull()?.let { "Прогноз: общего пакета интернета хватит до $it" } ?: "Прогноз недоступен"
                }
                if (group() != null) _state.update { it.copy(forecast = text) }
            }
        }
    }
    fun edit(type: ResourceType, raw: String) {
        if (group() == null || _state.value.busy || _state.value.max(type) == null) return
        _state.update { it.copy(drafts = it.drafts + (type to raw), message = null) }
    }
    fun step(type: ResourceType, increase: Boolean) {
        val state = _state.value
        val lo = state.min(type) ?: return
        val hi = state.max(type) ?: return
        if (hi <= 0 || lo > hi) return
        val step = if (type == ResourceType.MINUTES) 50 else 1
        val base = state.value(type) ?: state.current(type) ?: hi
        edit(type, amount((base.toBigDecimal() + (if (increase) step else -step).toBigDecimal()).toDouble().coerceIn(lo, hi)))
    }
    fun back() {
        if (uiState.value.busy) return
        _state.update { if (it.changes.isEmpty()) it.copy(done = true) else it.copy(confirmation = MemberConfirmation.DISCARD) }
    }
    fun dismiss() = _state.update { it.copy(confirmation = null) }
    fun request(action: MemberConfirmation) {
        if (group() == null || uiState.value.busy || action !in listOf(MemberConfirmation.EXCLUDE, MemberConfirmation.TRANSFER)) return
        if (action == MemberConfirmation.TRANSFER && uiState.value.pending) return
        _state.update { it.copy(confirmation = action) }
    }
    fun save() {
        if (!uiState.value.canSave || group() == null) return
        if (uiState.value.blockedByChange.isNotEmpty()) _state.update { it.copy(confirmation = MemberConfirmation.BLOCK) }
        else persist()
    }
    fun confirm() {
        val action = uiState.value.confirmation ?: return
        dismiss()
        if (action == MemberConfirmation.DISCARD) { _state.update { it.copy(done = true) }; return }
        if (group() == null || uiState.value.busy) return
        if (action == MemberConfirmation.BLOCK) { persist(); return }
        if (action == MemberConfirmation.TRANSFER && group()?.transferPending != null) return
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            val result = if (action == MemberConfirmation.EXCLUDE) groups.excludeMember(groupId, memberId)
                else groups.initiateOwnershipTransfer(groupId, memberId)
            _state.update { s -> when (result) {
                is NetworkResult.Error -> s.copy(busy = false, message = result.error.userMessage)
                is NetworkResult.Success -> if (action == MemberConfirmation.EXCLUDE) s.copy(busy = false, done = true)
                    else s.copy(busy = false, pending = true, message = "Ожидается подтверждение передачи прав")
            } }
        }
    }
    private fun persist() {
        val state = uiState.value
        if (!state.canSave || group() == null) return
        val changes = state.changes
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            val result = groups.updateMemberLimits(groupId, memberId,
                state.value(ResourceType.TRAFFIC).takeIf { ResourceType.TRAFFIC in changes },
                state.value(ResourceType.MINUTES)?.toInt().takeIf { ResourceType.MINUTES in changes })
            _state.update { s -> when (result) {
                is NetworkResult.Error -> s.copy(busy = false, message = result.error.userMessage)
                is NetworkResult.Success -> {
                    val applied = result.data.filterValues { it == LimitChange.Applied }.keys
                    val summary = result.data.entries.joinToString("\n") { (type, change) -> type.caption + ": " + when (change) {
                        LimitChange.Applied -> "сохранено"
                        LimitChange.Unconfirmed -> "изменение не подтверждено"
                        is LimitChange.Rejected -> change.reason ?: "изменение отклонено"
                    } }
                    s.copy(busy = false, drafts = s.drafts - applied, message = summary,
                        done = changes.all { it in applied } && groups.state.value.error == null)
                }
            } }
        }
    }
}