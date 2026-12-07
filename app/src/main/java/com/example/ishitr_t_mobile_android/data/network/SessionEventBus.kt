package com.example.ishitr_t_mobile_android.data.network

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

sealed interface SessionEvent {
    data class Unauthorized(val message: String) : SessionEvent
}

class SessionEventBus {
    private val _events = MutableSharedFlow<SessionEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<SessionEvent> = _events.asSharedFlow()

    fun emitUnauthorized(message: String = NetworkError.Unauthorized().userMessage) {
        _events.tryEmit(SessionEvent.Unauthorized(message))
    }
}