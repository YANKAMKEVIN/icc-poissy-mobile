package com.kevin.icc

import androidx.compose.ui.window.ComposeUIViewController
import com.kevin.icc.core.logging.initLogger
import platform.UIKit.UIViewController

fun MainViewController(): UIViewController {
    initLogger()
    return ComposeUIViewController { App() }
}
