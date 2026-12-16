package com.example.ishitr_t_mobile_android.ui.memberdetails

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ishitr_t_mobile_android.data.model.ResourceType
import com.example.ishitr_t_mobile_android.ui.common.displayPhone
import com.example.ishitr_t_mobile_android.ui.common.formatTrafficAmount
import com.example.ishitr_t_mobile_android.ui.common.memberInitials
import com.example.ishitr_t_mobile_android.ui.theme.*
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun MemberDetailsScreen(groupId: Int, memberId: Int, onBack: () -> Unit, modifier: Modifier = Modifier,
    model: MemberDetailsViewModel = koinViewModel { parametersOf(groupId, memberId) }) {
    val state by model.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.done) { if (state.done) onBack() }
    BackHandler { model.back() }
    MemberDetailsContent(state, model::back, model::edit, model::step, model::save, model::request, model::confirm, model::dismiss, modifier)
}

@Composable
internal fun MemberDetailsContent(s: MemberDetailsUiState, back: () -> Unit, edit: (ResourceType, String) -> Unit,
    step: (ResourceType, Boolean) -> Unit, save: () -> Unit, request: (MemberConfirmation) -> Unit,
    confirm: () -> Unit, dismiss: () -> Unit, modifier: Modifier = Modifier) {
    val colors = AppTheme.colorScheme
    val member = s.member
    val month = remember(s.tariff?.periodStart) { runCatching {
        LocalDate.parse(s.tariff?.periodStart?.take(10)).format(DateTimeFormatter.ofPattern("LLLL", Locale.forLanguageTag("ru"))).uppercase(Locale.ROOT)
    }.getOrNull() }
    TMobileMemberPage("Карточка участника", if (s.busy) "ПОДОЖДИТЕ…" else "СОХРАНИТЬ ИЗМЕНЕНИЯ", s.canSave,
        back, save, modifier) { area ->
        Column(area.verticalScroll(rememberScrollState()).padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (member != null) {
                TMobileSurfaceCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TMobileMemberAvatar(memberInitials(member.name), AppTheme.extendedColors.memberBlue, 58.dp)
                        Column(Modifier.padding(start = 14.dp)) {
                            Text(member.name, style = AppTheme.typography.memberName, color = colors.onSurface)
                            Text(displayPhone(member.phoneNumber), style = AppTheme.typography.memberSubtitle, color = colors.onSurfaceVariant)
                        }
                    }
                }
                TMobileSurfaceCard {
                    TMobileSectionTitle(month?.let { "ПОТРЕБЛЕНИЕ ЗА $it" } ?: "ПОТРЕБЛЕНИЕ ЗА ПЕРИОД")
                    ResourceType.entries.forEach { type ->
                        val limit = s.limit(type)
                        val used = limit?.usedValue
                        val total = s.current(type)
                        val accent = if (type == ResourceType.TRAFFIC) colors.primary else colors.secondary
                        Spacer(Modifier.height(12.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(type.caption, style = AppTheme.typography.buttonSmall)
                            Text(when {
                                used == null -> "Нет данных"
                                total == null -> "${type.displayAmount(used)} ${type.unit}"
                                else -> "${type.displayAmount(used)} из ${type.displayAmount(total)} ${type.unit}"
                            }, style = AppTheme.typography.buttonSmall, color = accent)
                        }
                        if (total != null && total > 0 && used != null) {
                            Spacer(Modifier.height(6.dp))
                            TMobileProgressBar((used / total).toFloat(), accent)
                        }
                        if (limit?.isBlocked == true) Text("Доступ заблокирован", color = colors.error, style = AppTheme.typography.memberSubtitle)
                    }
                    s.forecast?.let { Spacer(Modifier.height(8.dp)); Text(it, style = AppTheme.typography.memberSubtitle, color = colors.onSurfaceVariant) }
                }
                TMobileSurfaceCard {
                    TMobileSectionTitle("ИНДИВИДУАЛЬНЫЕ ЛИМИТЫ")
                    if (s.tariff == null) Text("Чтобы изменить лимиты, нужны данные тарифа.")
                    else ResourceType.entries.forEach { type -> LimitStepper(s, type, edit, step) }
                }
                HorizontalDivider(color = colors.outline)
                Surface(onClick = { request(MemberConfirmation.TRANSFER) }, enabled = !s.busy && !s.pending,
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp), color = colors.surface) {
                    Text(if (s.pending) "Передача ожидает подтверждения" else "Передать права владельца", Modifier.padding(14.dp))
                }
                Surface(onClick = { request(MemberConfirmation.EXCLUDE) }, enabled = !s.busy,
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp), color = colors.errorContainer) {
                    Text("Исключить из группы", Modifier.padding(14.dp), color = colors.error, style = AppTheme.typography.buttonSmall)
                }
            }
            s.message?.let { Text(it, color = colors.onBackground, style = AppTheme.typography.memberSubtitle) }
        }
    }
    val action = s.confirmation ?: return
    val (title, message, button) = when (action) {
        MemberConfirmation.DISCARD -> Triple("Выйти без сохранения?", "Изменения лимитов не будут сохранены.", "Выйти")
        MemberConfirmation.BLOCK -> Triple("Ограничить доступ?", "Новый лимит ниже текущего потребления: " + s.blockedByChange.joinToString { it.caption } + ". Доступ к этому ресурсу будет заблокирован.", "Установить лимит")
        MemberConfirmation.TRANSFER -> Triple("Передать права владельца?", "${member?.name.orEmpty()} получит предложение. Права перейдут после подтверждения.", "Передать")
        MemberConfirmation.EXCLUDE -> Triple("Исключить участника?", "${member?.name.orEmpty()} потеряет доступ к общему пакету группы.", "Исключить")
    }
    TMobileConfirmDialog(title, message, button, onConfirm = confirm, onDismiss = dismiss)
}

private fun ResourceType.displayAmount(value: Double): String =
    if (this == ResourceType.TRAFFIC) formatTrafficAmount(value) else amount(value)

@Composable
private fun LimitStepper(s: MemberDetailsUiState, type: ResourceType, edit: (ResourceType, String) -> Unit, step: (ResourceType, Boolean) -> Unit) {
    var manual by rememberSaveable { mutableStateOf(false) }
    val display = if (type == ResourceType.TRAFFIC) s.value(type)?.let(::formatTrafficAmount) else null
    TMobileLimitStepper(
        label = type.caption,
        displayValue = "${display ?: s.input(type)} ${type.unit}",
        changed = type in s.changes,
        canDecrease = !s.busy && (s.value(type) ?: Double.MAX_VALUE) > (s.min(type) ?: 0.0),
        canIncrease = !s.busy && (s.value(type) ?: 0.0) < (s.max(type) ?: 0.0),
        canEdit = !s.busy,
        onDecrease = { step(type, false) },
        onIncrease = { step(type, true) },
        onEdit = { manual = true }
    )
    if (manual) {
        var input by rememberSaveable { mutableStateOf(s.input(type)) }
        val valid = s.copy(drafts = s.drafts + (type to input)).valid(type)
        TMobileLimitInputDialog(
            title = type.caption,
            value = input,
            rangeLabel = "${s.min(type)?.let(type::displayAmount)}–${s.max(type)?.let(type::displayAmount)} ${type.unit}",
            keyboardType = if (type == ResourceType.MINUTES) KeyboardType.Number else KeyboardType.Decimal,
            valid = valid,
            onValueChange = { input = it },
            onApply = {
                edit(type, input)
                manual = false
            },
            onDismiss = { manual = false }
        )
    }
}