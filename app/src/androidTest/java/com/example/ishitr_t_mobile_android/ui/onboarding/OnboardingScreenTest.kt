package com.example.ishitr_t_mobile_android.ui.onboarding

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.ishitr_t_mobile_android.ui.theme.IshitrtmobileandroidTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OnboardingScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val events = mutableListOf<OnboardingUiEvent>()

    private fun setScreen(state: OnboardingUiState = OnboardingUiState()) {
        composeRule.setContent {
            IshitrtmobileandroidTheme(darkTheme = true, dynamicColor = false) {
                OnboardingScreenContent(
                    state = state,
                    onEvent = { events += it }
                )
            }
        }
    }

    @Test
    fun initialScreen_showsTitlePlaceholderAndBackButton() {
        setScreen()

        composeRule.onNodeWithText("Как к вам обращаться?").assertIsDisplayed()
        composeRule.onNodeWithText("Например, Иван").assertIsDisplayed()
        composeRule.onNodeWithContentDescription(BACK_CONTENT_DESCRIPTION).assertIsDisplayed()
    }

    @Test
    fun backArrow_emitsOnBackClickEvent() {
        setScreen()

        composeRule.onNodeWithContentDescription(BACK_CONTENT_DESCRIPTION)
            .performClick()
        composeRule.waitForIdle()

        assertEquals(listOf<OnboardingUiEvent>(OnboardingUiEvent.OnBackClick), events)
    }

    private companion object {
        const val BACK_CONTENT_DESCRIPTION = "Назад"
    }
}
