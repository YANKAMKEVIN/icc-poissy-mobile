package com.kevin.icc.core.config

actual fun defaultApiEnvironment(): ApiEnvironment = ApiEnvironment.Prod

// 10.0.2.2 is the Android emulator's alias for the host machine's localhost.
actual fun localDevelopmentApiBaseUrl(): String = "http://10.0.2.2"
