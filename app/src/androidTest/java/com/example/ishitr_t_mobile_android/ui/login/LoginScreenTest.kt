package com.example.ishitr_t_mobile_android.ui.login

import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.ishitr_t_mobile_android.ui.theme.IshitrtmobileandroidTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LoginScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var backClicks = 0
    private var navigatedPhone: String? = null

    private fun setLoginScreen() {
        composeRule.setContent {
            IshitrtmobileandroidTheme(darkTheme = true, dynamicColor = false) {
                LoginScreen(
                    viewModel = remember { LoginViewModel(authRepository = null) },
                    onBackClick = { backClicks++ },
                    onNavigateToVerification = { phone, _, _ -> navigatedPhone = phone }
                )
            }
        }
    }

    private fun phoneInput() = composeRule.onNode(hasSetTextAction())

    private fun submitButton() = composeRule.onNodeWithText(SUBMIT_TEXT)

    private fun typePhone(value: String) {
        phoneInput().performScrollTo().performTextInput(value)
        composeRule.waitForIdle()
    }

    @Test
    fun initialState_showsPlaceholderHelperAndSubmitButton() {
        setLoginScreen()

        composeRule.onNodeWithText(PHONE_PLACEHOLDER).assertIsDisplayed()
        composeRule.onNodeWithText(PHONE_HELPER_TEXT).assertIsDisplayed()
        submitButton().performScrollTo().assertIsDisplayed()
    }

    @Test
    fun typingNumber_appliesPhoneMask() {
        setLoginScreen()

        typePhone("89991234567")

        composeRule.onNodeWithText(FORMATTED_PHONE).assertIsDisplayed()
        composeRule.onNodeWithText(PHONE_PLACEHOLDER).assertDoesNotExist()
    }

    @Test
    fun typingNumberWithPlusSevenPrefix_appliesPhoneMask() {
        setLoginScreen()

        typePhone("+79991234567")

        composeRule.onNodeWithText(FORMATTED_PHONE).assertIsDisplayed()
    }

    @Test
    fun typingDigitByDigit_keepsCursorAtEndOfMask() {
        setLoginScreen()

        typePhone("9")
        typePhone("9")
        typePhone("9")
        composeRule.onNodeWithText("+7 (999").assertIsDisplayed()

        typePhone("1")

        composeRule.onNodeWithText("+7 (999) 1").assertIsDisplayed()
    }

    @Test
    fun extraDigits_areTruncatedToMaskLength() {
        setLoginScreen()

        typePhone("8999123456700")

        composeRule.onNodeWithText(FORMATTED_PHONE).assertIsDisplayed()
    }

    @Test
    fun nonDigitCharacters_areIgnored() {
        setLoginScreen()

        typePhone("abc")

        composeRule.onNodeWithText("abc").assertDoesNotExist()
        composeRule.onNodeWithText(PHONE_PLACEHOLDER).assertIsDisplayed()
    }

    @Test
    fun clearingField_restoresPlaceholder() {
        setLoginScreen()
        typePhone("89991234567")
        composeRule.onNodeWithText(FORMATTED_PHONE).assertIsDisplayed()

        phoneInput().performTextClearance()
        composeRule.waitForIdle()

        composeRule.onNodeWithText(PHONE_PLACEHOLDER).assertIsDisplayed()
    }

    @Test
    fun submitButton_passesFormattedPhoneToVerification() {
        setLoginScreen()
        typePhone("89991234567")

        submitButton().performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(FORMATTED_PHONE, navigatedPhone)
        assertEquals(0, backClicks)
    }

    @Test
    fun submitButton_withoutInput_doesNotNavigate() {
        setLoginScreen()

        submitButton().performScrollTo().performClick()
        composeRule.waitForIdle()

        assertNull(navigatedPhone)
    }

    @Test
    fun backArrow_invokesOnBackClickWithoutNavigation() {
        setLoginScreen()

        composeRule.onNodeWithContentDescription(BACK_CONTENT_DESCRIPTION).performClick()
        composeRule.waitForIdle()

        assertEquals(1, backClicks)
        assertNull(navigatedPhone)
    }

    private companion object {
        const val FORMATTED_PHONE = "+7 (999) 123-45-67"
        const val PHONE_PLACEHOLDER = "+7 (___) ___-__-__"
        const val PHONE_HELPER_TEXT = "Мы отправим код подтверждения по СМС"
        const val SUBMIT_TEXT = "Получить код"
        const val BACK_CONTENT_DESCRIPTION = "Назад"
    }
}