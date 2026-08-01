package com.kevin.icc.core.config

enum class ApiEnvironment { Dev, Prod }

data class ApiRuntimeConfig(
    val environment: ApiEnvironment,
    val baseUrl: String
)

/** Debug builds default to Dev, release builds to Prod. */
expect fun defaultApiEnvironment(): ApiEnvironment

/** Platform-specific local dev URL (Android emulator vs iOS simulator differ). */
expect fun localDevelopmentApiBaseUrl(): String

const val PROD_BASE_URL = "https://www.iccpoissy.fr"

fun apiBaseUrlFor(environment: ApiEnvironment): String = when (environment) {
    ApiEnvironment.Dev -> localDevelopmentApiBaseUrl()
    ApiEnvironment.Prod -> PROD_BASE_URL
}

fun defaultApiRuntimeConfig(): ApiRuntimeConfig {
    val environment = defaultApiEnvironment()
    return ApiRuntimeConfig(environment, apiBaseUrlFor(environment))
}

fun defaultApiBaseUrl(): String = defaultApiRuntimeConfig().baseUrl
