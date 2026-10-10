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

    /**
     * Test account prefilled on the login screen in dev only. Never hardcoded: injected by the
     * platform entry point from untracked local config (Android: local.properties via the dev
     * flavor's BuildConfig; iOS debug: ICC_DEV_LOGIN / ICC_DEV_PASSWORD scheme env vars).
     */
    var devLogin: String = ""
    var devPassword: String = ""
}
