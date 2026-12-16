package com.example.ishitr_t_mobile_android.ui.history

import com.example.ishitr_t_mobile_android.data.model.AuditActionType
import com.example.ishitr_t_mobile_android.data.model.AuditLogEntry
import com.example.ishitr_t_mobile_android.data.model.ResourceType
import com.example.ishitr_t_mobile_android.ui.common.formatTrafficAmount
import com.example.ishitr_t_mobile_android.ui.theme.UserRole
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.util.Locale
import kotlin.math.abs

/**
 * Преобразование события журнала аудита в UI-модель карточки.
 * Вынесено из ViewModel, чтобы форматирование можно было покрыть unit-тестами
 * без корутин и Android-зависимостей.
 */
internal object HistoryFormatter {

    private val MONTHS_GENITIVE = listOf(
        "января", "февраля", "марта", "апреля", "мая", "июня",
        "июля", "августа", "сентября", "октября", "ноября", "декабря"
    )

    private val MONTHS_NOMINATIVE = listOf(
        "Январь", "Февраль", "Март", "Апрель", "Май", "Июнь",
        "Июль", "Август", "Сентябрь", "Октябрь", "Ноябрь", "Декабрь"
    )

    fun toUiModel(
        entry: AuditLogEntry,
        currentUserId: Int?,
        memberNames: Map<Int, String>,
        userRole: UserRole = UserRole.CLIENT
    ): HistoryItemUiModel {
        val actor = participantName(entry.actorUserId, currentUserId, memberNames)
        val target = entry.targetUserId?.let { participantName(it, currentUserId, memberNames) }
        val action = entry.actionType.canonical

        val presentation = when (action) {
            AuditActionType.GROUP_CREATED -> EventPresentation(
                title = "Группа создана",
                subtitle = "Инициатор: $actor",
                kind = HistoryEventKind.GROUP_CREATED
            )

            AuditActionType.MEMBER_ADDED -> EventPresentation(
                title = "Добавлен участник",
                subtitle = target ?: actor,
                kind = HistoryEventKind.MEMBER_ADDED,
                deltaText = "+1",
                deltaTone = HistoryDeltaTone.POSITIVE
            )

            AuditActionType.MEMBER_EXCLUDED -> EventPresentation(
                title = "Исключён участник",
                subtitle = target ?: actor,
                kind = HistoryEventKind.MEMBER_EXCLUDED,
                deltaText = "−1",
                deltaTone = HistoryDeltaTone.DANGER
            )

            AuditActionType.MEMBER_LEFT -> EventPresentation(
                title = "Выход участника",
                subtitle = target ?: actor,
                kind = HistoryEventKind.MEMBER_LEFT,
                deltaText = "−1",
                deltaTone = HistoryDeltaTone.DANGER
            )

            AuditActionType.LIMIT_CHANGED -> limitChangePresentation(
                entry = entry,
                actor = actor,
                target = target,
                userRole = userRole
            )

            AuditActionType.OWNERSHIP_TRANSFERRED -> EventPresentation(
                title = "Передача прав владельца",
                subtitle = target?.let { "$actor → $it" } ?: actor,
                kind = HistoryEventKind.OWNERSHIP_TRANSFERRED
            )

            AuditActionType.GROUP_DISBANDED -> EventPresentation(
                title = "Группа расформирована",
                subtitle = "Инициатор: $actor",
                kind = HistoryEventKind.GROUP_DISBANDED,
                deltaText = "−1",
                deltaTone = HistoryDeltaTone.DANGER
            )

            AuditActionType.UNKNOWN,
            // Сюда попадаем только если canonical не сработал (защитная ветка).
            AuditActionType.ADD_MEMBER,
            AuditActionType.REMOVE_MEMBER,
            AuditActionType.CHANGE_LIMIT,
            AuditActionType.TRANSFER_OWNERSHIP,
            AuditActionType.DISBAND_GROUP -> EventPresentation(
                title = "Событие",
                subtitle = entry.actionType.apiValue,
                kind = HistoryEventKind.NEUTRAL
            )
        }

        val (dateText, timeText) = formatTimestamp(entry.createdAt)
        val localDate = localDate(entry.createdAt)
        return HistoryItemUiModel(
            id = entry.id,
            title = presentation.title,
            subtitle = presentation.subtitle,
            dateText = dateText,
            timeText = timeText,
            dateKey = localDate?.toString() ?: entry.createdAt.substringBefore("T"),
            dateHeader = localDate?.let { formatDayHeader(it, userRole) } ?: dateText,
            monthKey = localDate?.let { String.format(Locale.US, "%04d-%02d", it.year, it.monthValue) } ?: "",
            deltaText = presentation.deltaText,
            deltaTone = presentation.deltaTone,
            kind = presentation.kind
        )
    }

    private fun limitChangePresentation(
        entry: AuditLogEntry,
        actor: String,
        target: String?,
        userRole: UserRole
    ): EventPresentation {
        val title = when (entry.resourceType) {
            ResourceType.TRAFFIC -> "Изменение лимита интернета"
            ResourceType.MINUTES -> "Изменение лимита минут"
            null -> "Изменение лимита"
        }
        val values = formatLimitChangeValues(entry)
        // Владелец видит, кому изменили лимит; участник — кто изменил его лимит.
        val subtitle = if (userRole.isOwner) {
            target?.let { "$it: $values" } ?: values
        } else {
            "$actor: $values"
        }
        val (deltaText, deltaTone) = formatLimitDelta(entry)
        val kind = when {
            entry.oldLimit != null && entry.newLimit != null && entry.newLimit < entry.oldLimit ->
                HistoryEventKind.LIMIT_DECREASE

            entry.oldLimit != null && entry.newLimit != null && entry.newLimit > entry.oldLimit ->
                HistoryEventKind.LIMIT_INCREASE

            entry.oldLimit == null && entry.newLimit != null -> HistoryEventKind.LIMIT_INCREASE

            else -> HistoryEventKind.LIMIT_DECREASE
        }
        return EventPresentation(
            title = title,
            subtitle = subtitle,
            kind = kind,
            deltaText = deltaText,
            deltaTone = deltaTone
        )
    }

    private fun formatLimitChangeValues(entry: AuditLogEntry): String {
        val oldLimit = entry.oldLimit
        val newLimit = entry.newLimit
        val isMinutes = entry.resourceType == ResourceType.MINUTES
        return when {
            oldLimit != null && newLimit != null -> if (isMinutes) {
                "${oldLimit.toInt()} → ${newLimit.toInt()} мин"
            } else {
                "${formatTrafficLimit(oldLimit)} → ${formatTrafficLimit(newLimit)}"
            }

            newLimit != null -> if (isMinutes) {
                "${newLimit.toInt()} мин"
            } else {
                formatTrafficLimit(newLimit)
            }

            else -> "—"
        }
    }

    private fun formatLimitDelta(entry: AuditLogEntry): Pair<String, HistoryDeltaTone> {
        val oldLimit = entry.oldLimit
        val newLimit = entry.newLimit
        if (oldLimit == null || newLimit == null) return "" to HistoryDeltaTone.NONE

        val difference = newLimit - oldLimit
        if (difference == 0.0) return "" to HistoryDeltaTone.NONE

        val sign = if (difference > 0) "+" else "−"
        val absolute = abs(difference)
        val valueText = if (entry.resourceType == ResourceType.MINUTES) {
            "${absolute.toInt()}"
        } else {
            formatTrafficLimit(absolute)
        }
        val tone = if (difference > 0) HistoryDeltaTone.POSITIVE else HistoryDeltaTone.NEGATIVE
        return "$sign$valueText" to tone
    }

    fun formatTrafficLimit(value: Double): String = "${formatTrafficAmount(value)} ГБ"

    /** «Вы» для текущего пользователя, имя участника или технический fallback по ID. */
    fun participantName(
        userId: Int?,
        currentUserId: Int?,
        memberNames: Map<Int, String>
    ): String {
        if (userId == null) return "Система"
        if (currentUserId != null && userId == currentUserId) return "Вы"
        return memberNames[userId]?.takeIf { it.isNotBlank() } ?: "Участник #$userId"
    }

    /** Заголовок секции дня: для владельца — uppercase, для участника — title case. */
    fun formatDayHeader(date: LocalDate, userRole: UserRole): String {
        val day = date.dayOfMonth
        val monthGenitive = MONTHS_GENITIVE[date.monthValue - 1]
        val today = LocalDate.now()
        return when {
            userRole.isOwner && date == today ->
                "СЕГОДНЯ · $day ${monthGenitive.uppercase(Locale.getDefault())}"

            userRole.isOwner ->
                "$day ${monthGenitive.uppercase(Locale.getDefault())} ${date.year}"

            date == today ->
                "Сегодня $day ${monthGenitive.replaceFirstChar { it.titlecase(Locale.getDefault()) }}"

            date.year == today.year ->
                "$day ${monthGenitive.replaceFirstChar { it.titlecase(Locale.getDefault()) }}"

            else ->
                "$day ${monthGenitive.replaceFirstChar { it.titlecase(Locale.getDefault()) }} ${date.year}"
        }
    }

    /** «2026-09» -> «Сентябрь» для dropdown-фильтра. */
    fun formatMonthLabel(monthKey: String): String {
        val monthNumber = monthKey.substringAfter('-', missingDelimiterValue = "")
            .toIntOrNull()
            ?: return monthKey
        return MONTHS_NOMINATIVE.getOrNull(monthNumber - 1) ?: monthKey
    }

    /** ISO-8601 из контракта -> («5 декабря [2026]», «14:22») в локальной зоне. */
    fun formatTimestamp(isoDateTime: String): Pair<String, String> {
        return runCatching {
            val zoned = OffsetDateTime.parse(isoDateTime)
                .atZoneSameInstant(ZoneId.systemDefault())
            val currentYear = LocalDate.now().year
            val dateText = buildString {
                append(zoned.dayOfMonth)
                append(' ')
                append(MONTHS_GENITIVE[zoned.monthValue - 1])
                if (zoned.year != currentYear) {
                    append(' ')
                    append(zoned.year)
                }
            }
            val timeText = String.format(Locale.US, "%02d:%02d", zoned.hour, zoned.minute)
            dateText to timeText
        }.getOrElse {
            isoDateTime.substringBefore("T") to ""
        }
    }

    private fun localDate(isoDateTime: String): LocalDate? = runCatching {
        OffsetDateTime.parse(isoDateTime)
            .atZoneSameInstant(ZoneId.systemDefault())
            .toLocalDate()
    }.getOrNull()

    private data class EventPresentation(
        val title: String,
        val subtitle: String,
        val kind: HistoryEventKind,
        val deltaText: String = "",
        val deltaTone: HistoryDeltaTone = HistoryDeltaTone.NONE
    )
}
