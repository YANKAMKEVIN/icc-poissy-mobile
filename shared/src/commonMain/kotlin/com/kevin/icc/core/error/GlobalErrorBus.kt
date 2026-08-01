package com.kevin.icc.core.error

import com.kevin.icc.domain.model.ApiError
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * A global event bus to broadcast critical errors that need top-level handling
 * (e.g., redirection to login on 401, showing a maintenance screen on 503).
 */
class GlobalErrorBus {
    private val _errors = MutableSharedFlow<ApiError>(extraBufferCapacity = 1)
    val errors = _errors.asSharedFlow()

    /** Emit a critical error to be handled by the main UI shell. */
    suspend fun emit(error: ApiError) {
        _errors.emit(error)
    }

    /** Non-suspending version for use in non-coroutine contexts if needed. */
    fun tryEmit(error: ApiError) {
        _errors.tryEmit(error)
    }
}
