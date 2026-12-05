package com.example.ishitr_t_mobile_android.ui.navig

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ishitr_t_mobile_android.data.model.UserSession
import com.example.ishitr_t_mobile_android.data.network.NetworkError
import com.example.ishitr_t_mobile_android.data.network.NetworkResult
import com.example.ishitr_t_mobile_android.data.network.SessionEvent
import com.example.ishitr_t_mobile_android.data.network.SessionEventBus
import com.example.ishitr_t_mobile_android.data.repository.AuthRepository
import com.example.ishitr_t_mobile_android.data.repository.TokenStorage
import com.example.ishitr_t_mobile_android.data.repository.UserRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface StartupAuthState {
    data object Loading : StartupAuthState
    data object Authorized : StartupAuthState
    data object NeedsOnboarding : StartupAuthState
    data object Unauthorized : StartupAuthState
}

class AppStartupViewModel(
    private val tokenStorage: TokenStorage,
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
    private val sessionEventBus: SessionEventBus
) : ViewModel() {

    private val _authState = MutableStateFlow<StartupAuthState>(StartupAuthState.Loading)
    val authState: StateFlow<StartupAuthState> = _authState.asStateFlow()

    private val _userSession = MutableStateFlow<UserSession?>(null)
    val userSession: StateFlow<UserSession?> = _userSession.asStateFlow()

    private val _globalMessage = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val globalMessage: SharedFlow<String> = _globalMessage.asSharedFlow()

    init {
        checkSession()
        observeSessionEvents()
    }

    private fun observeSessionEvents() {
        viewModelScope.launch {
            sessionEventBus.events.collect { event ->
                when (event) {
                    is SessionEvent.Unauthorized -> {
                        _userSession.value = null
                        _authState.value = StartupAuthState.Unauthorized
                        _globalMessage.tryEmit(event.message)
                    }
                }
            }
        }
    }

    fun checkSession() {
        viewModelScope.launch {
            if (!tokenStorage.hasValidSession()) {
                _userSession.value = null
                _authState.value = StartupAuthState.Unauthorized
                return@launch
            }

            when (val result = userRepository.getMe()) {
                is NetworkResult.Success -> {
                    _userSession.value = result.data
                    _authState.value = if (result.data.needsOnboarding) {
                        StartupAuthState.NeedsOnboarding
                    } else {
                        StartupAuthState.Authorized
                    }
                }
                is NetworkResult.Error -> {
                    if (result.error is NetworkError.Unauthorized) {
                        _userSession.value = null
                        _authState.value = StartupAuthState.Unauthorized
                    } else {
                        // Временная ошибка сети — не сбрасываем валидную сессию
                        _authState.value = StartupAuthState.Authorized
                    }
                }
            }
        }
    }

    fun onAuthorized(session: UserSession?) {
        _userSession.value = session
        _authState.value = if (session?.needsOnboarding == true) {
            StartupAuthState.NeedsOnboarding
        } else {
            StartupAuthState.Authorized
        }
    }

    fun onOnboardingCompleted(session: UserSession) {
        _userSession.value = session
        _authState.value = StartupAuthState.Authorized
    }

    fun logout(onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            try {
                authRepository.logout()
            } finally {
                _userSession.value = null
                _authState.value = StartupAuthState.Unauthorized
                onComplete()
            }
        }
    }
}