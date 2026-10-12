package com.kevin.icc.data.api

import com.kevin.icc.domain.model.ApiError
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.contentOrNull

private val errorJson = Json { ignoreUnknownKeys = true; isLenient = true }

/**
 * Parses both error shapes the ICC backend produces:
 *  - JWT/security layer (401): flat `{"code":401,"message":"..."}`
 *  - Application errors (400/403/404/409/500): enveloped `{"error":{"code":...,"message":"..."}}`
 */
fun parseApiError(body: String, statusCode: Int?, retryAfterSeconds: Int? = null): ApiError {
    var code: Int? = statusCode
    var message: String? = null

    if (body.isNotBlank()) {
        runCatching {
            val root = errorJson.parseToJsonElement(body).jsonObject
            val node = (root["error"]?.jsonObject) ?: root
            node["code"]?.jsonPrimitive?.intOrNull?.let { code = it }
            node["message"]?.jsonPrimitive?.contentOrNull?.let { message = it }
        }
    }

    return ApiError(
        code = code,
        message = message,
        kind = kindFor(code),
        retryAfterSeconds = retryAfterSeconds
    )
}

fun kindFor(code: Int?): ApiError.Kind = when (code) {
    400 -> ApiError.Kind.BadRequest
    401 -> ApiError.Kind.Unauthorized
    403 -> ApiError.Kind.Forbidden
    404 -> ApiError.Kind.NotFound
    409 -> ApiError.Kind.Conflict
    429 -> ApiError.Kind.RateLimited
    in 500..599 -> ApiError.Kind.Server
    else -> ApiError.Kind.Unknown
}

/** Best-effort French label for surfacing an error in the UI. */
fun ApiError.userMessage(): String {
    // Technical failures carry a raw exception dump as `message` — never surface it.
    when (kind) {
        ApiError.Kind.Network -> return "Pas de connexion internet. Vérifiez votre réseau et réessayez."
        ApiError.Kind.Server -> return "Erreur serveur, réessayez plus tard."
        ApiError.Kind.Unknown -> return "Une erreur est survenue. Réessayez."
        else -> Unit
    }
    // Application errors: prefer the backend's (French) message, else a sensible default.
    return message?.takeIf { it.isNotBlank() } ?: when (kind) {
        ApiError.Kind.Unauthorized -> "Session expirée, reconnectez-vous."
        ApiError.Kind.Forbidden -> "Accès non autorisé."
        ApiError.Kind.NotFound -> "Élément introuvable."
        ApiError.Kind.Conflict -> "Conflit : l'action a déjà été effectuée."
        ApiError.Kind.BadRequest -> "Requête invalide."
        // The backend sends a displayable French message; this is only the fallback.
        ApiError.Kind.RateLimited -> retryAfterSeconds?.let {
            "Trop de tentatives. Réessayez dans ${(it + 59) / 60} min."
        } ?: "Trop de tentatives. Réessayez dans quelques minutes."
        else -> "Une erreur est survenue."
    }
}
