package com.example.ishitr_t_mobile_android.ui.main

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import com.example.ishitr_t_mobile_android.ui.theme.IshitrtmobileandroidTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class MainRefreshTest {
    @get:Rule val compose = createComposeRule()
    private val events = mutableListOf<MainUiEvent>()
    private fun render() {
        val state = MainUiState(
            isLoading = false, hasActiveGroup = true, errorMessage = "Не удалось обновить минуты",
            familyGroup = FamilyGroupUiModel(7, title = "Семья", membersCount = 2,
                membersCountText = "2 участника", memberColors = listOf(MemberAvatarColor.RED, MemberAvatarColor.GREEN)),
            trafficMetric = MetricUiModel("Интернет", "12", "ГБ осталось", null,
                MetricAccentType.PRIMARY_YELLOW, "Общий пакет")
        )
        compose.setContent {
            IshitrtmobileandroidTheme(darkTheme = true, dynamicColor = false) {
                MainScreenContent(state, onEvent = { events.add(it) })
            }
        }
    }

    @Test fun retryAndToolbarRefreshPreserveExistingCards() {
        render()
        compose.onNodeWithText("Семья").assertExists()
        compose.onNodeWithText("12").assertExists()
        compose.onNodeWithText("Повторить").performClick()
        compose.onNodeWithContentDescription("Обновить данные").performClick()
        compose.runOnIdle { assertEquals(listOf(MainUiEvent.OnRefresh, MainUiEvent.OnRefresh), events) }
    }

    @Test fun downwardSwipeRequestsRefresh() {
        render()
        compose.onNodeWithText("Семья").performTouchInput { swipeDown(endY = center.y + 900f) }
        compose.runOnIdle { assertEquals(listOf(MainUiEvent.OnRefresh), events) }
    }
}