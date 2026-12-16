package com.example.ishitr_t_mobile_android.ui.history

import com.example.ishitr_t_mobile_android.data.model.AuditActionType
import com.example.ishitr_t_mobile_android.data.model.AuditLogEntry
import com.example.ishitr_t_mobile_android.data.model.ResourceType
import com.example.ishitr_t_mobile_android.ui.theme.UserRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HistoryFormatterTest {

    private fun entry(
        action: AuditActionType,
        actor: Int = 1,
        target: Int? = null,
        resourceType: ResourceType? = null,
        oldLimit: Double? = null,
        newLimit: Double? = null,
        createdAt: String = "2026-11-17T14:22:00Z"
    ) = AuditLogEntry(
        id = 1,
        groupId = 7,
        actorUserId = actor,
        actionType = action,
        targetUserId = target,
        resourceType = resourceType,
        oldLimit = oldLimit,
        newLimit = newLimit,
        createdAt = createdAt
    )

    @Test
    fun limitChanged_showsResourceAndOldNewValues() {
        val model = HistoryFormatter.toUiModel(
            entry = entry(
                action = AuditActionType.LIMIT_CHANGED,
                actor = 1,
                target = 2,
                resourceType = ResourceType.TRAFFIC,
                oldLimit = 5.0,
                newLimit = 10.0
            ),
            currentUserId = 1,
            memberNames = mapOf(1 to "Мама", 2 to "Папа"),
            userRole = UserRole.OWNER
        )

        assertEquals("Изменение лимита интернета", model.title)
        assertEquals("Папа: 5 ГБ → 10 ГБ", model.subtitle)
        assertEquals("+5 ГБ", model.deltaText)
        assertEquals(HistoryDeltaTone.POSITIVE, model.deltaTone)
        assertEquals(HistoryEventKind.LIMIT_INCREASE, model.kind)
        assertTrue(model.dateHeader.contains("НОЯБРЯ"))
        assertEquals("2026-11", model.monthKey)
        assertTrue(model.timeText.matches(Regex("\\d{2}:\\d{2}")))
    }

    @Test
    fun fractionalTrafficChange_truncatesValuesAndDeltaIndependently() {
        val model = HistoryFormatter.toUiModel(
            entry = entry(AuditActionType.LIMIT_CHANGED, resourceType = ResourceType.TRAFFIC,
                oldLimit = 12.39, newLimit = 10.11),
            currentUserId = 1,
            memberNames = emptyMap()
        )

        assertEquals("Вы: 12.3 ГБ → 10.1 ГБ", model.subtitle)
        assertEquals("−2.2 ГБ", model.deltaText)
    }

    @Test
    fun limitDecrease_usesMinusAndNegativeTone() {
        val model = HistoryFormatter.toUiModel(
            entry = entry(
                action = AuditActionType.LIMIT_CHANGED,
                actor = 1,
                target = 2,
                resourceType = ResourceType.TRAFFIC,
                oldLimit = 10.0,
                newLimit = 8.0
            ),
            currentUserId = 1,
            memberNames = mapOf(2 to "Мария"),
            userRole = UserRole.OWNER
        )

        assertEquals("Мария: 10 ГБ → 8 ГБ", model.subtitle)
        assertEquals("−2 ГБ", model.deltaText)
        assertEquals(HistoryDeltaTone.NEGATIVE, model.deltaTone)
        assertEquals(HistoryEventKind.LIMIT_DECREASE, model.kind)
    }

    @Test
    fun limitChangedForMinutes_usesMinutesUnit() {
        val model = HistoryFormatter.toUiModel(
            entry = entry(
                action = AuditActionType.CHANGE_LIMIT,
                actor = 1,
                target = 2,
                resourceType = ResourceType.MINUTES,
                oldLimit = 100.0,
                newLimit = 250.0
            ),
            currentUserId = 1,
            memberNames = mapOf(2 to "Папа"),
            userRole = UserRole.OWNER
        )

        assertEquals("Изменение лимита минут", model.title)
        assertEquals("Папа: 100 → 250 мин", model.subtitle)
        assertEquals("+150", model.deltaText)
    }

    @Test
    fun omittedRole_showsActorInLimitSubtitle() {
        val model = HistoryFormatter.toUiModel(
            entry = entry(
                action = AuditActionType.LIMIT_CHANGED,
                actor = 1,
                target = 2,
                resourceType = ResourceType.MINUTES,
                oldLimit = 100.0,
                newLimit = 250.0
            ),
            currentUserId = 2,
            memberNames = mapOf(1 to "Мама")
        )

        assertEquals("Мама: 100 → 250 мин", model.subtitle)
    }

    @Test
    fun clientSeesActorInsteadOfTargetInLimitSubtitle() {
        val model = HistoryFormatter.toUiModel(
            entry = entry(
                action = AuditActionType.LIMIT_CHANGED,
                actor = 1,
                target = 2,
                resourceType = ResourceType.TRAFFIC,
                oldLimit = 10.0,
                newLimit = 8.0
            ),
            currentUserId = 2,
            memberNames = mapOf(1 to "Мама", 2 to "Папа"),
            userRole = UserRole.CLIENT
        )

        assertEquals("Мама: 10 ГБ → 8 ГБ", model.subtitle)
        assertTrue(model.dateHeader.contains("Ноября") || model.dateHeader.contains("Сегодня"))
    }

    @Test
    fun legacyActionTypes_areMappedToCanonicalTitles() {
        val model = HistoryFormatter.toUiModel(
            entry = entry(action = AuditActionType.ADD_MEMBER, actor = 1, target = 2),
            currentUserId = 1,
            memberNames = mapOf(2 to "Мария")
        )

        assertEquals("Добавлен участник", model.title)
        assertEquals("Мария", model.subtitle)
        assertEquals("+1", model.deltaText)
        assertEquals(HistoryDeltaTone.POSITIVE, model.deltaTone)
        assertEquals(HistoryEventKind.MEMBER_ADDED, model.kind)
    }

    @Test
    fun memberLeft_showsTargetNameAndDangerDelta() {
        val model = HistoryFormatter.toUiModel(
            entry = entry(action = AuditActionType.MEMBER_LEFT, actor = 2, target = 2),
            currentUserId = 1,
            memberNames = mapOf(2 to "Папа")
        )

        assertEquals("Выход участника", model.title)
        assertEquals("Папа", model.subtitle)
        assertEquals("−1", model.deltaText)
        assertEquals(HistoryDeltaTone.DANGER, model.deltaTone)
        assertEquals(HistoryEventKind.MEMBER_LEFT, model.kind)
    }

    @Test
    fun unknownParticipant_fallsBackToId() {
        val name = HistoryFormatter.participantName(
            userId = 42,
            currentUserId = 1,
            memberNames = emptyMap()
        )

        assertEquals("Участник #42", name)
    }

    @Test
    fun currentUser_isRenderedAsYou() {
        val name = HistoryFormatter.participantName(
            userId = 1,
            currentUserId = 1,
            memberNames = mapOf(1 to "Мама")
        )

        assertEquals("Вы", name)
    }

    @Test
    fun invalidTimestamp_fallsBackToRawDatePart() {
        val (date, time) = HistoryFormatter.formatTimestamp("not-a-date")

        assertEquals("not-a-date", date)
        assertEquals("", time)
    }

    @Test
    fun monthLabel_isNominativeRussianMonth() {
        assertEquals("Сентябрь", HistoryFormatter.formatMonthLabel("2026-09"))
        assertEquals("2026-13", HistoryFormatter.formatMonthLabel("2026-13"))
    }

    @Test
    fun ownerDayHeader_isUppercaseWithYear() {
        val header = HistoryFormatter.formatDayHeader(LocalDate.of(2026, 11, 15), UserRole.OWNER)

        assertEquals("15 НОЯБРЯ 2026", header)
    }

    @Test
    fun clientDayHeader_usesTitleCase() {
        val header = HistoryFormatter.formatDayHeader(LocalDate.of(2026, 9, 15), UserRole.CLIENT)

        assertTrue(header.contains("Сентября"))
        assertTrue(header.startsWith("15"))
    }
}
