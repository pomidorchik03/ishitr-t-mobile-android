package com.example.ishitr_t_mobile_android.ui.navig

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ishitr_t_mobile_android.data.model.UserSession
import com.example.ishitr_t_mobile_android.data.network.NetworkError
import com.example.ishitr_t_mobile_android.data.network.NetworkResult
import com.example.ishitr_t_mobile_android.data.network.SessionEvent
import com.example.ishitr_t_mobile_android.data.network.SessionEventBus
import com.example.ishitr_t_mobile_android.data.repository.AuthRepository
import com.example.ishitr_t_mobile_android.data.repository.GroupRepository
import com.example.ishitr_t_mobile_android.data.repository.TokenStorage
import com.example.ishitr_t_mobile_android.data.repository.UserRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

sealed interface StartupAuthState {
    data object Loading : StartupAuthState
    data object Authorized : StartupAuthState
    data object NeedsOnboarding : StartupAuthState
    data object Unauthorized : StartupAuthState
    data class Error(val message: String) : StartupAuthState
}

class AppStartupViewModel(
    private val tokenStorage: TokenStorage,
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
    private val sessionEventBus: SessionEventBus,
    private val groupRepository: GroupRepository
) : ViewModel() {

    private val _authState = MutableStateFlow<StartupAuthState>(StartupAuthState.Loading)
    val authState: StateFlow<StartupAuthState> = _authState.asStateFlow()

    private val _userSession = MutableStateFlow<UserSession?>(null)
    val userSession: StateFlow<UserSession?> = _userSession.asStateFlow()

    private val _globalMessage = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val globalMessage: SharedFlow<String> = _globalMessage.asSharedFlow()

    private val sessionCheckInProgress = AtomicBoolean(false)
    private var sessionVersion = 0L
    private var logoutInProgress = false

    init {
        observeSessionEvents()
        checkSession()
    }

    private fun observeSessionEvents() {
        viewModelScope.launch {
            sessionEventBus.events.collect { event ->
                when (event) {
                    is SessionEvent.Unauthorized -> {
                        endSession()
                        _globalMessage.tryEmit(event.message)
                    }
                }
            }
        }
    }

    fun checkSession() {
        if (logoutInProgress) return
        if (!sessionCheckInProgress.compareAndSet(false, true)) return

        val version = sessionVersion
        _authState.value = StartupAuthState.Loading
        viewModelScope.launch {
            val hasValidSession = tokenStorage.hasValidSession()
            if (version != sessionVersion) return@launch
            if (!hasValidSession) {
                endSession()
                return@launch
            }

            val result = userRepository.getMe()
            if (version != sessionVersion) return@launch
            when (result) {
                is NetworkResult.Success -> onAuthorized(result.data)
                is NetworkResult.Error -> {
                    if (result.error is NetworkError.Unauthorized) {
                        endSession()
                    } else {
                        _authState.value = StartupAuthState.Error(result.error.userMessage)
                    }
                }
            }
        }.invokeOnCompletion { sessionCheckInProgress.set(false) }
    }

    fun onAuthorized(session: UserSession) {
        if (logoutInProgress) return
        sessionVersion++
        groupRepository.startSession(session.user.userId)
        _userSession.value = session
        _authState.value = if (session.needsOnboarding) {
            StartupAuthState.NeedsOnboarding
        } else {
            StartupAuthState.Authorized
        }
    }

    fun onOnboardingCompleted(session: UserSession) {
        if (logoutInProgress || _userSession.value?.user?.userId != session.user.userId) return
        _userSession.value = session
        _authState.value = StartupAuthState.Authorized
    }

    private fun endSession() {
        sessionVersion++
        groupRepository.clearSession()
        _userSession.value = null
        _authState.value = StartupAuthState.Unauthorized
    }

    fun logout(onComplete: () -> Unit = {}) {
        if (logoutInProgress) return
        logoutInProgress = true
        sessionVersion++
        groupRepository.clearSession()
        viewModelScope.launch {
            try {
                authRepository.logout()
            } finally {
                endSession()
                logoutInProgress = false
                onComplete()
            }
        }
    }
}