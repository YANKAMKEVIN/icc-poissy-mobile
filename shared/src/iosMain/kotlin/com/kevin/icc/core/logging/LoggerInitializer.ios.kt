package com.kevin.icc.core.logging

import io.github.aakira.napier.DebugAntilog
import com.kevin.icc.core.platform.AppBuildConfig
import io.github.aakira.napier.Napier

actual fun initLogger() {
    // Dev builds only: prod must not write API URLs / error details to the system log.
    // Must be called after AppBuildConfig.isDevEnvironment is set.
    Napier.takeLogarithm() // idempotent: MainActivity.onCreate runs again on recreation
    if (AppBuildConfig.isDevEnvironment) Napier.base(DebugAntilog())
}
