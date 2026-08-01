package com.kevin.icc.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class User(
    val id: Int,
    val username: String,
    val email: String? = null,
    val firstname: String? = null,
    val lastname: String? = null,
    val phone: String? = null,
    val avatar: String? = null,
    val gender: String? = null,
    val roles: List<String> = emptyList()
) {
    val displayName: String
        get() = listOfNotNull(firstname, lastname)
            .joinToString(" ")
            .ifBlank { username }
}

/** Coarse capability flags exposed by GET /me, used to drive navigation. */
@Serializable
data class Capabilities(
    val navetteDrive: Boolean = false,
    val scan: Boolean = false,
    val affluenceView: Boolean = false,
    val affluenceManage: Boolean = false
)

/** Payload of GET /me: the user plus their permissions and capabilities. */
@Serializable
data class Me(
    val user: User,
    val permissions: List<String> = emptyList(),
    val capabilities: Capabilities = Capabilities()
)

object Roles {
    const val STAR = "ROLE_STAR"
    const val AIDE = "ROLE_AIDE"
    const val ADMIN = "ROLE_ADMIN"
    const val USER = "ROLE_USER"
}

object Permissions {
    const val NAVETTE_DRIVE = "navette.drive"
    const val ATTENDANCE_VIEW = "attendance.view"
    const val ATTENDANCE_MANAGE = "attendance.manage"
    const val DISCIPLES_VIEW = "disciples.view"
}

fun List<String>.hasRole(role: String): Boolean = contains(role)
