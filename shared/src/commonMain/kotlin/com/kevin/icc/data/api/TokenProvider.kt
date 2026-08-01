package com.kevin.icc.data.api

/** Bridge between the Ktor Auth plugin and the app's session store. */
interface TokenProvider {
    suspend fun getAccessToken(): String?
    suspend fun getRefreshToken(): String?
    suspend fun updateTokens(accessToken: String, refreshToken: String)
    suspend fun clearTokens()
}
