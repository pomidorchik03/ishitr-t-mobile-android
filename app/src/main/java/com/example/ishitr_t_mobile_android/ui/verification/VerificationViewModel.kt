package com.example.ishitr_t_mobile_android.ui.verification

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ishitr_t_mobile_android.data.network.NetworkResult
import com.example.ishitr_t_mobile_android.data.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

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
    val isLoading: Boolean = false,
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
    private val authRepository: AuthRepository? = null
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
        val state = _uiState.value
        if (state.isLoading) return

        val repo = authRepository
        if (repo == null) {
            onSuccess()
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = repo.verifyCode(state.phoneNumber, state.otpCode)) {
                is NetworkResult.Success -> {
                    _uiState.update { it.copy(isLoading = false) }
                    onSuccess()
                }
                is NetworkResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = result.error.userMessage
                        )
                    }
                }
            }
        }
    }

    fun onEvent(event: VerificationUiEvent) {
        when (event) {
            VerificationUiEvent.OnBackClick,
            VerificationUiEvent.OnChangePhoneClick -> Unit
            is VerificationUiEvent.OnOtpCodeChanged -> {
                _uiState.update { it.copy(otpCode = event.code, errorMessage = null) }
            }
            VerificationUiEvent.OnConfirmClick -> Unit
        }
    }
}