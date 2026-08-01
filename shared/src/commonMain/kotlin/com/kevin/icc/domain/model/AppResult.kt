package com.kevin.icc.domain.model

/**
 * A functional Result wrapper to avoid try/catch blocks in ViewModels
 * and enforce error handling in the UI layer.
 */
sealed interface AppResult<out T> {
    data class Success<T>(val data: T) : AppResult<T>
    data class Error(val error: ApiError) : AppResult<Nothing>
}

/** Converts a [AppResult] to its data or throws if it's an error. Use sparingly. */
fun <T> AppResult<T>.getOrThrow(): T = when (this) {
    is AppResult.Success -> data
    is AppResult.Error -> throw IccApiException(error)
}

/** Maps the data if success, preserves error otherwise. */
fun <T, R> AppResult<T>.map(transform: (T) -> R): AppResult<R> = when (this) {
    is AppResult.Success -> AppResult.Success(transform(data))
    is AppResult.Error -> AppResult.Error(error)
}

/** Recovers from an error by providing a fallback result. */
fun <T> AppResult<T>.recover(transform: (ApiError) -> AppResult<T>): AppResult<T> = when (this) {
    is AppResult.Success -> this
    is AppResult.Error -> transform(error)
}
