package com.kevin.icc.core.platform

/**
 * Bridges suspend permission requests from non-UI code to an Activity-registered launcher.
 * [MainActivity] calls [bind] with a handler that launches the system prompt and awaits the result.
 */
object AndroidPermissions {
    private var handler: (suspend (String) -> Boolean)? = null

    fun bind(handler: suspend (String) -> Boolean) {
        this.handler = handler
    }

    suspend fun request(permission: String): Boolean = handler?.invoke(permission) ?: false
}
