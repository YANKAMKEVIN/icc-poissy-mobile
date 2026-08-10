package com.kevin.icc.core.util

/** None = empty, Weak = below the accepted minimum, Medium = accepted, Excellent = strong. */
enum class PasswordStrength { None, Weak, Medium, Excellent }

object PasswordPolicy {
    const val MIN_LENGTH = 8

    fun hasDigit(p: String) = p.any { it.isDigit() }
    fun hasSpecial(p: String) = p.any { !it.isLetterOrDigit() }
    fun hasUpper(p: String) = p.any { it.isUpperCase() }
    fun hasLower(p: String) = p.any { it.isLowerCase() }

    /** Minimum accepted policy: ≥ 8 chars, at least one digit and one special character. */
    fun meetsMinimum(p: String): Boolean =
        p.length >= MIN_LENGTH && hasDigit(p) && hasSpecial(p)

    fun evaluate(p: String): PasswordStrength = when {
        p.isEmpty() -> PasswordStrength.None
        !meetsMinimum(p) -> PasswordStrength.Weak
        hasUpper(p) && hasLower(p) && p.length >= 12 -> PasswordStrength.Excellent
        else -> PasswordStrength.Medium
    }

    /** Medium and above are accepted for submission. */
    fun isAcceptable(p: String): Boolean = evaluate(p) >= PasswordStrength.Medium
}
