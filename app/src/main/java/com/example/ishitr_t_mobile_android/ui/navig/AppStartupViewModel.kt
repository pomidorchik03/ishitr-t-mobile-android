package com.example.ishitr_t_mobile_android.ui.navig

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ishitr_t_mobile_android.data.repository.TokenStorage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface  StartupAuthState {
    data object Loading: StartupAuthState
    data object Authorized: StartupAuthState
    data object Unauthorized: StartupAuthState
}

class AppStartupViewModel (
    private val tokenStorage: TokenStorage
) : ViewModel() {

    private val _authState = MutableStateFlow<StartupAuthState>(StartupAuthState.Loading)
    val authState: StateFlow<StartupAuthState> = _authState.asStateFlow()

    init {
        checkSession()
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

            } finally {
                tokenStorage.clearTokens()
                _authState.value = StartupAuthState.Unauthorized
                onComplete()
            }
        }
    }
}