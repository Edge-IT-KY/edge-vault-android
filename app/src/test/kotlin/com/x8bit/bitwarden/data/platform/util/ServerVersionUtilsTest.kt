package com.x8bit.bitwarden.data.platform.util

import com.bitwarden.data.datasource.disk.model.ServerConfig
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ServerVersionUtilsTest {

    private fun serverConfig(version: String): ServerConfig = mockk {
        every { serverData.version } returns version
    }

    @Test
    fun `isServerVersionAtLeast should compare every part of both versions`() {
        assertFalse(isServerVersionAtLeast(serverConfig("2025.1.0"), "2025.1.0.1"))
        assertTrue(isServerVersionAtLeast(serverConfig("2025.1.0.1"), "2025.1.0"))
        assertTrue(isServerVersionAtLeast(serverConfig("2025.1"), "2025.1.0"))
    }
}
