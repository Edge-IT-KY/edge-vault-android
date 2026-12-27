package com.x8bit.bitwarden.data.auth.manager

import com.bitwarden.data.repository.util.baseApiUrl
import com.bitwarden.data.repository.util.baseEventsUrl
import com.bitwarden.data.repository.util.baseIdentityUrl
import com.bitwarden.data.repository.util.toEnvironmentUrlsOrDefault
import com.bitwarden.network.interceptor.AuthTokenProvider
import com.bitwarden.network.interceptor.BaseUrlsProvider
import com.bitwarden.network.model.AuthTokenData
import com.bitwarden.network.model.BitwardenServiceClientConfig
import com.x8bit.bitwarden.data.auth.datasource.disk.AuthDiskSource

/**
 * A copy of this config tied to the account [userId]: requests always go to that account's server
 * with that account's token, whichever account is active. Returns null when the account or its
 * server is unknown.
 *
 * A client built from it has no token refresh, so the account's token has to be current already.
 */
internal fun BitwardenServiceClientConfig.forAccount(
    userId: String,
    authDiskSource: AuthDiskSource,
): BitwardenServiceClientConfig? {
    val urls = authDiskSource
        .userState
        ?.accounts
        ?.get(userId)
        ?.settings
        ?.environmentUrlData
        ?.toEnvironmentUrlsOrDefault()
        ?: return null
    val tokens = authTokenProvider
    return copy(
        baseUrlsProvider = object : BaseUrlsProvider {
            override fun getBaseApiUrl(): String = urls.baseApiUrl
            override fun getBaseIdentityUrl(): String = urls.baseIdentityUrl
            override fun getBaseEventsUrl(): String = urls.baseEventsUrl
            override fun getBaseFillAssistUrl(): String? = null
        },
        authTokenProvider = object : AuthTokenProvider {
            override fun getAuthTokenDataOrNull(userId: String): AuthTokenData? =
                tokens.getAuthTokenDataOrNull(userId = userId)

            override fun getAuthTokenDataOrNull(): AuthTokenData? =
                tokens.getAuthTokenDataOrNull(userId = userId)
        },
    )
}
