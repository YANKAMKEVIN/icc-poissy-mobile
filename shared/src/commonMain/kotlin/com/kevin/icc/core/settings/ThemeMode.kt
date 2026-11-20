package com.kevin.icc.core.settings

/** Appearance chosen in the profile: follow the phone (Auto), or force light / dark. */
enum class ThemeMode(val key: String) {
    System("system"), Light("light"), Dark("dark");

    /** Whether the app is drawn dark, given the phone's own setting. */
    fun isDark(systemDark: Boolean): Boolean = when (this) {
        System -> systemDark
        Light -> false
        Dark -> true
    }

    companion object {
        /** Unknown or missing value: follow the phone. */
        fun fromKey(key: String?): ThemeMode = entries.firstOrNull { it.key == key } ?: System
    }
}
