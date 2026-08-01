package com.kevin.icc.core.util

object ValidationUtils {
    private val emailRegex = Regex(
        "[a-zA-Z0-9\\+\\.\\_\\%\\-\\+]{1,256}" +
                "\\@" +
                "[a-zA-Z0-9][a-zA-Z0-9\\-]{0,64}" +
                "(" +
                "\\." +
                "[a-zA-Z0-9][a-zA-Z0-9\\-]{0,25}" +
                ")+"
    )

    /**
     * Checks if a string looks like a valid email.
     */
    fun isValidEmail(email: String): Boolean {
        return email.isNotBlank() && emailRegex.matches(email)
    }

    /**
     * For login fields that accept both username and email:
     * If it contains an '@', it MUST be a valid email.
     * Otherwise, it's treated as a username (only check if not blank).
     */
    fun isValidLogin(login: String): Boolean {
        if (login.isBlank()) return false
        return if (login.contains("@")) {
            isValidEmail(login)
        } else {
            login.length >= 2
        }
    }
}
