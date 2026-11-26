package com.example.ishitr_t_mobile_android.ui.login

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import com.example.ishitr_t_mobile_android.ui.common.formatPhoneNumberInput
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

@Immutable
data class LoginUiState(
    val brandTitle: String = "Т-Мобайл",
    val brandSubtitle: String = "Войдите или создайте аккаунт",
    val phoneLabel: String = "НОМЕР ТЕЛЕФОНА",
    val phoneNumber: String = "",
    val phonePlaceholder: String = "+7 (___) ___-__-__",
    val phoneHelperText: String = "Мы отправим код подтверждения по СМС",
    val submitButtonText: String = "Получить код"
)

sealed interface LoginUiEvent {
    data object OnBackClick : LoginUiEvent
    data class OnPhoneNumberChanged(val value: String) : LoginUiEvent
    data object OnGetCodeClick : LoginUiEvent
}

class LoginViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun onEvent(event: LoginUiEvent) {
        when (event) {
            LoginUiEvent.OnBackClick -> { }
            is LoginUiEvent.OnPhoneNumberChanged -> {
                _uiState.update {
                    it.copy(phoneNumber = formatPhoneNumberInput(it.phoneNumber, event.value))
                }
            }
            LoginUiEvent.OnGetCodeClick -> { }
        }
    }
}