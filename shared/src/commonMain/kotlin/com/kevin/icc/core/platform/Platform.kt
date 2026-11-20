package com.kevin.icc.core.platform

/** True on iOS, false on Android — drives per-platform (iOS-like / Android-like) UI branches. */
expect val isIOS: Boolean

/**
 * Runtime environment flags, initialized once at startup by each platform entry point.
 *  - Android: [isDevEnvironment] is set from the product flavor (`dev` vs `prod`) in MainActivity.
 *  - iOS: set from the build type (debug binary) in MainViewController.
 *
 * [isDevEnvironment] drives dev-only conveniences: prefilled credentials and the WIP Navette tab.
 * Defaults to false (prod-safe) until initialized.
 */
object AppBuildConfig {
    var isDevEnvironment: Boolean = false

    /** Version shown to users (e.g. at the foot of the login screen); empty until set at startup. */
    var versionName: String = ""
}
