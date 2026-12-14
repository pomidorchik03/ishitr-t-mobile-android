package com.example.ishitr_t_mobile_android.ui.onboarding

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ishitr_t_mobile_android.data.model.UserSession
import com.example.ishitr_t_mobile_android.data.network.NetworkResult
import com.example.ishitr_t_mobile_android.data.repository.UserRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class OnboardingUiState(
    val title: String = "Как к вам обращаться?",
    val subtitle: String = "Имя увидят участники вашей семейной группы",
    val nameLabel: String = "ВАШЕ ИМЯ",
    val name: String = "",
    val namePlaceholder: String = "Например, Иван",
    val helperText: String = "От 2 до 50 символов",
    val submitButtonText: String = "Продолжить",
    val isLoading: Boolean = false,
    val errorMessage: String? = null
) {
    val isSubmitEnabled: Boolean
        get() = !isLoading && name.trim().length in MIN_NAME_LENGTH..MAX_NAME_LENGTH

    companion object {
        const val MIN_NAME_LENGTH = 2
        const val MAX_NAME_LENGTH = 50
    }
}

sealed interface OnboardingUiEvent {
    data object OnBackClick : OnboardingUiEvent
    data class OnNameChanged(val value: String) : OnboardingUiEvent
    data object OnSubmitClick : OnboardingUiEvent
}

sealed interface OnboardingUiEffect {
    data class Completed(val session: UserSession) : OnboardingUiEffect
}

class OnboardingViewModel(
    private val userRepository: UserRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<OnboardingUiEffect>(extraBufferCapacity = 1)
    val effects: SharedFlow<OnboardingUiEffect> = _effects.asSharedFlow()

    fun onEvent(event: OnboardingUiEvent) {
        when (event) {
            OnboardingUiEvent.OnBackClick -> Unit
            is OnboardingUiEvent.OnNameChanged -> {
                val limited = event.value.take(OnboardingUiState.MAX_NAME_LENGTH)
                _uiState.update { it.copy(name = limited, errorMessage = null) }
            }
            OnboardingUiEvent.OnSubmitClick -> submitName()
        }
    }

    private fun submitName() {
        val state = _uiState.value
        val trimmed = state.name.trim()
        if (state.isLoading) return

        if (trimmed.length < OnboardingUiState.MIN_NAME_LENGTH) {
            _uiState.update {
                it.copy(errorMessage = "Введите имя длиной минимум 2 символа")
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = userRepository.updateName(trimmed)) {
                is NetworkResult.Success -> {
                    _uiState.update { it.copy(isLoading = false) }
                    _effects.emit(OnboardingUiEffect.Completed(result.data))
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