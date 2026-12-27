package com.x8bit.bitwarden.data.auth.manager

import com.bitwarden.data.datasource.disk.model.EnvironmentUrlDataJson
import com.bitwarden.network.model.AuthTokenData
import com.bitwarden.network.model.BitwardenServiceClientConfig
import com.x8bit.bitwarden.data.auth.datasource.disk.AuthDiskSource
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.Clock

class EdgeAccountOrganizationServiceTest {

    private val tokenData = AuthTokenData(
        userId = "user-1",
        accessToken = "token-1",
        expiresAtSec = 1L,
    )
    private val config = BitwardenServiceClientConfig(
        clientData = mockk(),
        appIdProvider = mockk(),
        baseUrlsProvider = mockk(),
        authTokenProvider = mockk {
            every { getAuthTokenDataOrNull(userId = "user-1") } returns tokenData
        },
        certificateProvider = mockk(),
        cookieProvider = mockk(),
        permissionProvider = mockk(),
        clock = Clock.systemUTC(),
    )
    private val authDiskSource: AuthDiskSource = mockk {
        every { userState?.accounts?.get("user-1")?.settings?.environmentUrlData } returns
            EnvironmentUrlDataJson(base = "https://one.example.com")
        every { userState?.accounts?.get("user-2") } returns null
    }

    @Test
    fun `forAccount should use the server and token of that account only`() {
        val pinned = requireNotNull(config.forAccount("user-1", authDiskSource))

        assertEquals("https://one.example.com/api", pinned.baseUrlsProvider.getBaseApiUrl())
        assertEquals(tokenData, pinned.authTokenProvider.getAuthTokenDataOrNull())
    }

    @Test
    fun `forAccount should return null for an unknown account`() {
        assertNull(config.forAccount("user-2", authDiskSource))
    }
}
