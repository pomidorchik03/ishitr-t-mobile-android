package com.example.ishitr_t_mobile_android.ui.verification

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ishitr_t_mobile_android.data.model.UserSession
import com.example.ishitr_t_mobile_android.data.network.NetworkError
import com.example.ishitr_t_mobile_android.data.network.NetworkResult
import com.example.ishitr_t_mobile_android.data.repository.AuthRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
    val sessionId: String = "",
    val otpCode: String = "",
    val resendPrefixText: String = "Повторная отправка через ",
    val resendSecondsLeft: Int = 60,
    val resendActionText: String = "Отправить код повторно",
    val confirmButtonText: String = "Подтвердить",
    val changePhoneText: String = "Изменить номер",
    val isLoading: Boolean = false,
    val errorMessage: String? = null
) {
    val canResend: Boolean
        get() = resendSecondsLeft <= 0 && !isLoading

    val isConfirmEnabled: Boolean
        get() = !isLoading && otpCode.length == 4

    val resendTimerText: String
        get() {
            val safe = resendSecondsLeft.coerceAtLeast(0)
            val minutes = safe / 60
            val seconds = safe % 60
            return "$minutes:${seconds.toString().padStart(2, '0')}"
        }
}

sealed interface VerificationUiEvent {
    data object OnBackClick : VerificationUiEvent
    data class OnOtpCodeChanged(val code: String) : VerificationUiEvent
    data object OnConfirmClick : VerificationUiEvent
    data object OnResendCodeClick : VerificationUiEvent
    data object OnChangePhoneClick : VerificationUiEvent
}

class VerificationViewModel(
    initialPhone: String = "",
    initialSessionId: String = "",
    initialCooldownSeconds: Int = 60,
    private val authRepository: AuthRepository? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        VerificationUiState(
            phoneNumber = initialPhone.ifBlank { "+7 (999) 123-45-67" },
            sessionId = initialSessionId,
            resendSecondsLeft = initialCooldownSeconds.coerceAtLeast(0)
        )
    )
    val uiState: StateFlow<VerificationUiState> = _uiState.asStateFlow()

    private var timerJob: Job? = null

    init {
        startCooldownTimer(initialCooldownSeconds)
    }

    fun setPhoneNumber(phone: String) {
        if (phone.isNotBlank()) {
            _uiState.update { it.copy(phoneNumber = phone) }
        }
    }

    fun confirmAndSaveTokens(onSuccess: (UserSession?) -> Unit) {
        val state = _uiState.value
        if (!state.isConfirmEnabled) return

        val repo = authRepository
        if (repo == null) {
            onSuccess(null)
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = repo.verifyCode(state.sessionId, state.otpCode)) {
                is NetworkResult.Success -> {
                    _uiState.update { it.copy(isLoading = false) }
                    onSuccess(result.data)
                }
                is NetworkResult.Error -> {
                    if (result.error is NetworkError.RateLimited && result.error.retryAfterSeconds != null) {
                        startCooldownTimer(result.error.retryAfterSeconds)
                    }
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
            VerificationUiEvent.OnChangePhoneClick,
            VerificationUiEvent.OnConfirmClick -> Unit
            is VerificationUiEvent.OnOtpCodeChanged -> {
                _uiState.update { it.copy(otpCode = event.code, errorMessage = null) }
            }
            VerificationUiEvent.OnResendCodeClick -> resendCode()
        }
    }

    private fun resendCode() {
        val state = _uiState.value
        if (!state.canResend) return
        val repo = authRepository ?: return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = repo.requestCode(state.phoneNumber)) {
                is NetworkResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            sessionId = result.data.sessionId,
                            otpCode = ""
                        )
                    }
                    startCooldownTimer(result.data.cooldownSeconds)
                }
                is NetworkResult.Error -> {
                    if (result.error is NetworkError.RateLimited && result.error.retryAfterSeconds != null) {
                        startCooldownTimer(result.error.retryAfterSeconds)
                    }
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

    private fun startCooldownTimer(seconds: Int) {
        timerJob?.cancel()
        val initial = seconds.coerceAtLeast(0)
        _uiState.update { it.copy(resendSecondsLeft = initial) }
        if (initial == 0) return

        timerJob = viewModelScope.launch {
            var remaining = initial
            while (remaining > 0) {
                delay(1_000L)
                remaining -= 1
                _uiState.update { it.copy(resendSecondsLeft = remaining) }
            }
        }
    }
}