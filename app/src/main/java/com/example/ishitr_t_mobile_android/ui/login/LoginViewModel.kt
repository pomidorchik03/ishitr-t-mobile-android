package com.example.ishitr_t_mobile_android.ui.login

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ishitr_t_mobile_android.data.network.NetworkResult
import com.example.ishitr_t_mobile_android.data.repository.AuthRepository
import com.example.ishitr_t_mobile_android.ui.common.formatPhoneNumberInput
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class LoginUiState(
    val brandTitle: String = "Т-Мобайл",
    val brandSubtitle: String = "Войдите или создайте аккаунт",
    val phoneLabel: String = "НОМЕР ТЕЛЕФОНА",
    val phoneNumber: String = "",
    val phonePlaceholder: String = "+7 (___) ___-__-__",
    val phoneHelperText: String = "Мы отправим код подтверждения по СМС",
    val submitButtonText: String = "Получить код",
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

sealed interface LoginUiEvent {
    data object OnBackClick : LoginUiEvent
    data class OnPhoneNumberChanged(val value: String) : LoginUiEvent
    data object OnGetCodeClick : LoginUiEvent
}

sealed interface LoginUiEffect {
    data class NavigateToVerification(
        val phone: String,
        val sessionId: String,
        val cooldownSeconds: Int
    ) : LoginUiEffect
}

class LoginViewModel(
    private val authRepository: AuthRepository? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<LoginUiEffect>(extraBufferCapacity = 1)
    val effects: SharedFlow<LoginUiEffect> = _effects.asSharedFlow()

    fun onEvent(event: LoginUiEvent) {
        when (event) {
            LoginUiEvent.OnBackClick -> Unit
            is LoginUiEvent.OnPhoneNumberChanged -> {
                _uiState.update {
                    it.copy(
                        phoneNumber = formatPhoneNumberInput(it.phoneNumber, event.value),
                        errorMessage = null
                    )
                }
            }
            LoginUiEvent.OnGetCodeClick -> requestCode()
        }
    }

    private fun requestCode() {
        val phone = _uiState.value.phoneNumber
        if (_uiState.value.isLoading || phone.isBlank()) return

        val repo = authRepository
        if (repo == null) {
            _effects.tryEmit(
                LoginUiEffect.NavigateToVerification(
                    phone = phone,
                    sessionId = "",
                    cooldownSeconds = 60
                )
            )
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = repo.requestCode(phone)) {
                is NetworkResult.Success -> {
                    _uiState.update { it.copy(isLoading = false) }
                    _effects.emit(
                        LoginUiEffect.NavigateToVerification(
                            phone = phone,
                            sessionId = result.data.sessionId,
                            cooldownSeconds = result.data.cooldownSeconds
                        )
                    )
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
}