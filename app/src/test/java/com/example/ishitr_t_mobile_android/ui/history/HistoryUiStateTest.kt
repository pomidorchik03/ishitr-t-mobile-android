package com.example.ishitr_t_mobile_android.ui.history

import com.example.ishitr_t_mobile_android.ui.theme.UserRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryUiStateTest {

    private fun item(
        id: Int,
        monthKey: String,
        dateKey: String,
        dateHeader: String
    ) = HistoryItemUiModel(
        id = id,
        title = "Событие $id",
        subtitle = "Подпись",
        dateText = dateKey,
        timeText = "12:00",
        dateKey = dateKey,
        dateHeader = dateHeader,
        monthKey = monthKey
    )

    private val items = listOf(
        item(1, "2026-09", "2026-09-17", "СЕГОДНЯ · 17 СЕНТЯБРЯ"),
        item(2, "2026-09", "2026-09-17", "СЕГОДНЯ · 17 СЕНТЯБРЯ"),
        item(3, "2026-08", "2026-08-10", "10 АВГУСТА 2026")
    )

    @Test
    fun monthOptions_areDerivedFromItemsNewestFirst() {
        val state = HistoryUiState(items = items)

        assertEquals(listOf("2026-09", "2026-08"), state.monthOptions.map { it.key })
        assertEquals(listOf("Сентябрь", "Август"), state.monthOptions.map { it.label })
    }

    @Test
    fun selectedMonth_filtersVisibleItemsAndGroupsByDay() {
        val state = HistoryUiState(userRole = UserRole.OWNER, items = items, selectedMonthKey = "2026-09")

        assertEquals(2, state.visibleItems.size)
        assertEquals(1, state.dayGroups.size)
        assertEquals("СЕГОДНЯ · 17 СЕНТЯБРЯ", state.dayGroups.single().header)
        assertEquals("Сентябрь", state.selectedMonthLabel)
    }

    @Test
    fun allMonthsSelected_keepsAllItemsAndGroups() {
        val state = HistoryUiState(items = items, selectedMonthKey = null)

        assertEquals(3, state.visibleItems.size)
        assertEquals(2, state.dayGroups.size)
        assertEquals("Все месяцы", state.selectedMonthLabel)
    }

    @Test
    fun monthWithoutEvents_showsMonthEmptyState() {
        val state = HistoryUiState(
            items = items,
            selectedMonthKey = "2026-07",
            isLoading = false
        )

        assertTrue(state.visibleItems.isEmpty())
        assertTrue(state.showMonthEmptyState)
        assertFalse(state.showEmptyState)
    }

    @Test
    fun canLoadMore_stopsWhenLastLoadedMonthIsOlderThanSelection() {
        val latestLoaded = HistoryUiState(
            items = items.take(2),
            selectedMonthKey = "2026-09",
            hasMore = true
        )
        val olderLoaded = HistoryUiState(
            items = items,
            selectedMonthKey = "2026-09",
            hasMore = true
        )

        assertTrue(latestLoaded.canLoadMore)
        assertFalse(olderLoaded.canLoadMore)
    }

    @Test
    fun canLoadMore_isTrueForAllMonthsWhileHasMore() {
        val state = HistoryUiState(items = items, selectedMonthKey = null, hasMore = true)

        assertTrue(state.canLoadMore)
    }

    @Test
    fun ownerGroupSubtitle_usesGroupName() {
        val owner = HistoryUiState(userRole = UserRole.OWNER, groupName = "Семья")
        assertEquals("Группа «Семья»", owner.ownerGroupSubtitle)
        assertEquals("Группа", owner.copy(groupName = null).ownerGroupSubtitle)
    }

    @Test
    fun defaultRole_showsClientHistoryTitle() {
        val state = HistoryUiState()

        assertEquals(UserRole.CLIENT, state.userRole)
        assertEquals("История моих лимитов", state.topBarTitle)
    }

    @Test
    fun topBarTitle_dependsOnRole() {
        assertEquals("История изменений", HistoryUiState(userRole = UserRole.OWNER).topBarTitle)
        assertEquals("История моих лимитов", HistoryUiState(userRole = UserRole.CLIENT).topBarTitle)
    }
}
