package com.example.ishitr_t_mobile_android.ui.verification

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

@Immutable
data class VerificationUiState(
    val title: String = "Введите код из СМС",
    val subtitlePrefix: String = "Мы отправили код на номер",
    val phoneNumber: String = "+7 (999) 123-45-67",
    val otpCode: String = "",
    val resendPrefixText: String = "Повторная отправка через ",
    val resendTimerText: String = "0:42",
    val confirmButtonText: String = "Подтвердить",
    val changePhoneText: String = "Изменить номер"
)

sealed interface VerificationUiEvent {
    data object OnBackClick : VerificationUiEvent
    data class OnOtpCodeChanged(val code: String) : VerificationUiEvent
    data object OnConfirmClick : VerificationUiEvent
    data object OnChangePhoneClick : VerificationUiEvent
}


class VerificationViewModel(
    initialPhone: String = ""
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        VerificationUiState(
            phoneNumber = initialPhone.ifBlank { "+7 (999) 123-45-67" }
        )
    )
    val uiState: StateFlow<VerificationUiState> = _uiState.asStateFlow()

    fun setPhoneNumber(phone: String) {
        if (phone.isNotBlank()) {
            _uiState.update { it.copy(phoneNumber = phone) }
        }
    }

    fun onEvent(event: VerificationUiEvent) {
        when (event) {
            VerificationUiEvent.OnBackClick,
            VerificationUiEvent.OnChangePhoneClick -> { }
            is VerificationUiEvent.OnOtpCodeChanged -> {
                _uiState.update { it.copy(otpCode = event.code) }
            }
            VerificationUiEvent.OnConfirmClick -> { }
        }
    }
}