package com.example.ishitr_t_mobile_android.ui.history

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.ishitr_t_mobile_android.ui.theme.IshitrtmobileandroidTheme
import com.example.ishitr_t_mobile_android.ui.theme.UserRole
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HistoryScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val events = mutableListOf<HistoryUiEvent>()

    private fun setScreen(state: HistoryUiState) {
        composeRule.setContent {
            IshitrtmobileandroidTheme(darkTheme = true, dynamicColor = false) {
                HistoryScreenContent(
                    state = state,
                    onEvent = { events += it }
                )
            }
        }
    }

    @Test
    fun owner_seesFullHistoryTitleEventAndDayHeader() {
        setScreen(
            HistoryUiState(
                userRole = UserRole.OWNER,
                groupName = "Семья",
                isLoading = false,
                total = 1,
                selectedMonthKey = "2026-11",
                items = listOf(SAMPLE_ITEM)
            )
        )

        composeRule.onNodeWithText("История изменений").assertIsDisplayed()
        composeRule.onNodeWithText("Группа «Семья»").assertIsDisplayed()
        composeRule.onNodeWithText("СЕГОДНЯ · 17 НОЯБРЯ").assertIsDisplayed()
        composeRule.onNodeWithText(SAMPLE_ITEM.title).assertIsDisplayed()
        composeRule.onNodeWithText(SAMPLE_ITEM.deltaText).assertIsDisplayed()
        composeRule.onNodeWithText("Это все события").assertIsDisplayed()
    }

    @Test
    fun client_seesUppercaseOwnLimitsTitleAndEmptyState() {
        setScreen(HistoryUiState(userRole = UserRole.CLIENT, isLoading = false))

        composeRule.onNodeWithText("ИСТОРИЯ МОИХ ЛИМИТОВ").assertIsDisplayed()
        composeRule.onNodeWithText("Изменений ваших лимитов пока нет").assertIsDisplayed()
    }

    @Test
    fun client_seesCurrentLimitsSummaryCard() {
        setScreen(
            HistoryUiState(
                userRole = UserRole.CLIENT,
                isLoading = false,
                limitSummary = HistoryLimitSummaryUiModel(
                    trafficText = "8 ГБ",
                    minutesText = "250"
                )
            )
        )

        composeRule.onNodeWithText("ИНТЕРНЕТ · ЛИМИТ").assertIsDisplayed()
        composeRule.onNodeWithText("МИНУТЫ · ЛИМИТ").assertIsDisplayed()
        composeRule.onNodeWithText("8 ГБ").assertIsDisplayed()
        composeRule.onNodeWithText("250").assertIsDisplayed()
    }

    @Test
    fun selectedMonth_filtersOutOtherMonths() {
        setScreen(
            HistoryUiState(
                userRole = UserRole.OWNER,
                isLoading = false,
                selectedMonthKey = "2026-09",
                items = listOf(
                    SAMPLE_ITEM.copy(
                        id = 1,
                        title = "Событие сентября",
                        monthKey = "2026-09",
                        dateKey = "2026-09-17",
                        dateHeader = "17 СЕНТЯБРЯ 2026"
                    ),
                    SAMPLE_ITEM.copy(
                        id = 2,
                        title = "Событие августа",
                        monthKey = "2026-08",
                        dateKey = "2026-08-10",
                        dateHeader = "10 АВГУСТА 2026"
                    )
                )
            )
        )

        composeRule.onNodeWithText("Сентябрь").assertIsDisplayed()
        composeRule.onNodeWithText("Событие сентября").assertIsDisplayed()
        composeRule.onNodeWithText("Событие августа").assertDoesNotExist()
    }

    @Test
    fun error_showsRetryButtonWhichEmitsRefresh() {
        setScreen(
            HistoryUiState(
                userRole = UserRole.OWNER,
                isLoading = false,
                errorMessage = "Нет подключения к интернету. Проверьте сеть."
            )
        )

        composeRule.onNodeWithText("Повторить").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(HistoryUiEvent.OnRefresh), events)
    }

    @Test
    fun backArrow_emitsBackEvent() {
        setScreen(HistoryUiState(userRole = UserRole.OWNER, isLoading = false))

        composeRule.onNodeWithContentDescription("Назад").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(HistoryUiEvent.OnBackClick), events)
    }

    private companion object {
        val SAMPLE_ITEM = HistoryItemUiModel(
            id = 1,
            title = "Изменение лимита интернета",
            subtitle = "Мария: 10 ГБ → 8 ГБ",
            dateText = "17 ноября",
            timeText = "14:22",
            dateKey = "2026-11-17",
            dateHeader = "СЕГОДНЯ · 17 НОЯБРЯ",
            monthKey = "2026-11",
            deltaText = "−2 ГБ",
            deltaTone = HistoryDeltaTone.NEGATIVE,
            kind = HistoryEventKind.LIMIT_DECREASE
        )
    }
}
