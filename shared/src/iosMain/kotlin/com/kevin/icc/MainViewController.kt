package com.kevin.icc

import androidx.compose.ui.window.ComposeUIViewController
import com.kevin.icc.core.logging.initLogger
import com.kevin.icc.core.platform.AppBuildConfig
import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.Platform
import platform.UIKit.UIViewController

@OptIn(ExperimentalNativeApi::class)
fun MainViewController(): UIViewController {
    // iOS has no product flavors: a debug binary acts as the dev environment.
    AppBuildConfig.isDevEnvironment = Platform.isDebugBinary
    initLogger()
    return ComposeUIViewController { App() }
}
