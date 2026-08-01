package com.kevin.icc.core.config

actual fun defaultApiEnvironment(): ApiEnvironment = ApiEnvironment.Prod

// The iOS simulator shares the host's localhost.
actual fun localDevelopmentApiBaseUrl(): String = "http://localhost"
