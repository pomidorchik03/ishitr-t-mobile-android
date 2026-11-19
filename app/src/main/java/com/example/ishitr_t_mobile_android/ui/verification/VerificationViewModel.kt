package com.example.ishitr_t_mobile_android.ui.verification

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import com.example.ishitr_t_mobile_android.data.repository.TokenStorage

@Immutable
data class VerificationUiState(
    val title: String = "Введите код из СМС",
    val subtitlePrefix: String = "Мы отправили код на номер",
    val phoneNumber: String = "+7 (999) 123-45-67",
    val otpCode: String = "",
    val resendPrefixText: String = "Повторная отправка через ",
    val resendTimerText: String = "0:42",
    val confirmButtonText: String = "Подтвердить",
    val changePhoneText: String = "Изменить номер",
    val errorMessage: String? = null
)

sealed interface VerificationUiEvent {
    data object OnBackClick : VerificationUiEvent
    data class OnOtpCodeChanged(val code: String) : VerificationUiEvent
    data object OnConfirmClick : VerificationUiEvent
    data object OnChangePhoneClick : VerificationUiEvent
}


class VerificationViewModel(
    initialPhone: String = "",
    private val tokenStorage: TokenStorage? = null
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

    fun confirmAndSaveTokens(onSuccess: () -> Unit) {
        viewModelScope.launch {
            val mockAccessToken = "access_${UUID.randomUUID()}"
            val mockRefreshToken = "refresh_${UUID.randomUUID()}"
            tokenStorage?.saveTokens(
                accessToken = mockAccessToken,
                refreshToken = mockRefreshToken
            )
            onSuccess()
        }
    }


    fun onEvent(event: VerificationUiEvent) {
        when (event) {
            VerificationUiEvent.OnBackClick,
            VerificationUiEvent.OnChangePhoneClick -> {
            }
            is VerificationUiEvent.OnOtpCodeChanged -> {
                _uiState.update { it.copy(otpCode = event.code, errorMessage = null) }
            }
            VerificationUiEvent.OnConfirmClick -> { }
        }
    }
}