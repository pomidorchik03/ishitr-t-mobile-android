package com.example.ishitr_t_mobile_android.ui.navig

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ishitr_t_mobile_android.data.network.SessionEvent
import com.example.ishitr_t_mobile_android.data.network.SessionEventBus
import com.example.ishitr_t_mobile_android.data.repository.AuthRepository
import com.example.ishitr_t_mobile_android.data.repository.TokenStorage
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface  StartupAuthState {
    data object Loading: StartupAuthState
    data object Authorized: StartupAuthState
    data object Unauthorized: StartupAuthState
}

class AppStartupViewModel (
    private val tokenStorage: TokenStorage,
    private val authRepository: AuthRepository,
    private val sessionEventBus: SessionEventBus,
) : ViewModel() {

    private val _authState = MutableStateFlow<StartupAuthState>(StartupAuthState.Loading)
    private val _globalMessage = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val authState: StateFlow<StartupAuthState> = _authState.asStateFlow()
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
                        _authState.value = StartupAuthState.Unauthorized
                        _globalMessage.tryEmit(event.message)
                    }
                }
            }
        }
    }
    fun checkSession() {
        viewModelScope.launch {
            val isValid = tokenStorage.hasValidSession()
            _authState.value = if (isValid) {
                StartupAuthState.Authorized
            } else {
                StartupAuthState.Unauthorized
            }
        }
    }

    fun onAuthorized() {
        _authState.value = StartupAuthState.Authorized
    }
    fun logout(onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            try {
                authRepository.logout()
            } finally {
                tokenStorage.clearTokens()
                _authState.value = StartupAuthState.Unauthorized
                onComplete()
            }
        }
    }
}