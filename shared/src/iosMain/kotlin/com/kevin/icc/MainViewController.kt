package com.kevin.icc

import androidx.compose.ui.window.ComposeUIViewController
import com.kevin.icc.core.logging.initLogger
import com.kevin.icc.core.platform.AppBuildConfig
import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.Platform
import platform.Foundation.NSProcessInfo
import platform.UIKit.UIViewController

@OptIn(ExperimentalNativeApi::class)
fun MainViewController(): UIViewController {
    // iOS has no product flavors: a debug binary acts as the dev environment.
    AppBuildConfig.isDevEnvironment = Platform.isDebugBinary
    if (Platform.isDebugBinary) {
        // Optional test account, from the (untracked) Xcode scheme's environment variables.
        val env = NSProcessInfo.processInfo.environment
        AppBuildConfig.devLogin = env["ICC_DEV_LOGIN"] as? String ?: ""
        AppBuildConfig.devPassword = env["ICC_DEV_PASSWORD"] as? String ?: ""
    }
    initLogger()
    return ComposeUIViewController { App() }
}
