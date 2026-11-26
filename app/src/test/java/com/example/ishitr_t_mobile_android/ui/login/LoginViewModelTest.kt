package com.example.ishitr_t_mobile_android.ui.login

import org.junit.Assert.assertEquals
import org.junit.Test


class LoginViewModelTest {

    private val viewModel = LoginViewModel()

    private val state: LoginUiState
        get() = viewModel.uiState.value

    @Test
    fun initialState_hasEmptyPhoneNumberAndDesignCopy() {
        assertEquals("", state.phoneNumber)
        assertEquals("НОМЕР ТЕЛЕФОНА", state.phoneLabel)
        assertEquals("+7 (___) ___-__-__", state.phonePlaceholder)
        assertEquals("Мы отправим код подтверждения по СМС", state.phoneHelperText)
        assertEquals("Получить код", state.submitButtonText)
    }

    @Test
    fun pastedNumberWithEightPrefix_isFormattedWithMask() {
        viewModel.onEvent(LoginUiEvent.OnPhoneNumberChanged("89991234567"))

        assertEquals("+7 (999) 123-45-67", state.phoneNumber)
    }

    @Test
    fun pastedNumberWithPlusSevenPrefix_isFormattedWithMask() {
        viewModel.onEvent(LoginUiEvent.OnPhoneNumberChanged("+79991234567"))

        assertEquals("+7 (999) 123-45-67", state.phoneNumber)
    }

    @Test
    fun pastedNationalNumberWithoutPrefix_isFormattedWithMask() {
        viewModel.onEvent(LoginUiEvent.OnPhoneNumberChanged("9991234567"))

        assertEquals("+7 (999) 123-45-67", state.phoneNumber)
    }

    @Test
    fun typingDigitByDigit_buildsMaskStepByStep() {
        val expectedAfterEachDigit = listOf(
            "+7 (9",
            "+7 (99",
            "+7 (999",
            "+7 (999) 1",
            "+7 (999) 12",
            "+7 (999) 123",
            "+7 (999) 123-4",
            "+7 (999) 123-45",
            "+7 (999) 123-45-6",
            "+7 (999) 123-45-67"
        )

        "9991234567".forEachIndexed { index, digit ->
            // Поле контролируемое: каждый новый ввод приходит как "текущее значение + символ".
            viewModel.onEvent(LoginUiEvent.OnPhoneNumberChanged(state.phoneNumber + digit))

            assertEquals(expectedAfterEachDigit[index], state.phoneNumber)
        }
    }

    @Test
    fun deletingLastCharacter_stepsMaskBack() {
        viewModel.onEvent(LoginUiEvent.OnPhoneNumberChanged("89991234567"))
        viewModel.onEvent(
            LoginUiEvent.OnPhoneNumberChanged(state.phoneNumber.dropLast(1))
        )

        assertEquals("+7 (999) 123-45-6", state.phoneNumber)
    }

    @Test
    fun deletingSeparator_removesDigitInsteadOfSeparator() {
        viewModel.onEvent(LoginUiEvent.OnPhoneNumberChanged("89991"))
        assertEquals("+7 (999) 1", state.phoneNumber)

        viewModel.onEvent(LoginUiEvent.OnPhoneNumberChanged("+7 (999) "))

        assertEquals("+7 (999", state.phoneNumber)
    }

    @Test
    fun clearingField_resetsPhoneNumber() {
        viewModel.onEvent(LoginUiEvent.OnPhoneNumberChanged("89991234567"))

        viewModel.onEvent(LoginUiEvent.OnPhoneNumberChanged(""))

        assertEquals("", state.phoneNumber)
    }

    @Test
    fun nonDigitInput_isIgnored() {
        viewModel.onEvent(LoginUiEvent.OnPhoneNumberChanged("8999123"))
        viewModel.onEvent(LoginUiEvent.OnPhoneNumberChanged(state.phoneNumber + "a"))

        assertEquals("+7 (999) 123", state.phoneNumber)

        viewModel.onEvent(LoginUiEvent.OnPhoneNumberChanged("abc"))

        assertEquals("", state.phoneNumber)
    }

    @Test
    fun extraDigits_areTruncatedToMaskLength() {
        viewModel.onEvent(LoginUiEvent.OnPhoneNumberChanged("8999123456700"))

        assertEquals("+7 (999) 123-45-67", state.phoneNumber)
    }

    @Test
    fun alreadyFormattedNumber_staysUnchanged() {
        viewModel.onEvent(LoginUiEvent.OnPhoneNumberChanged("+7 (999) 123-45-67"))

        assertEquals("+7 (999) 123-45-67", state.phoneNumber)
    }

    @Test
    fun phoneNumberChanges_keepOtherScreenContentUntouched() {
        val initial = state

        viewModel.onEvent(LoginUiEvent.OnPhoneNumberChanged("89991234567"))

        assertEquals(initial.copy(phoneNumber = "+7 (999) 123-45-67"), state)
    }

    @Test
    fun backAndSubmitEvents_doNotChangePhoneNumber() {
        viewModel.onEvent(LoginUiEvent.OnPhoneNumberChanged("89991234567"))

        viewModel.onEvent(LoginUiEvent.OnGetCodeClick)
        viewModel.onEvent(LoginUiEvent.OnBackClick)

        assertEquals("+7 (999) 123-45-67", state.phoneNumber)
    }
}
