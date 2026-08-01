package com.kevin.icc.domain.model

/** Unified error type surfaced to the UI, regardless of the wire shape. */
data class ApiError(
    val code: Int?,
    val message: String?,
    val kind: Kind
) {
    enum class Kind { Unauthorized, Forbidden, NotFound, Conflict, BadRequest, Server, Network, Unknown }
}

class IccApiException(val error: ApiError) : RuntimeException(error.message ?: "Erreur API")
