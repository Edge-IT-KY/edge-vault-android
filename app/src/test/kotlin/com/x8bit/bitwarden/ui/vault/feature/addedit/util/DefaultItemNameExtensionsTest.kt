package com.x8bit.bitwarden.ui.vault.feature.addedit.util

import com.bitwarden.data.manager.BitwardenPackageManager
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class DefaultItemNameExtensionsTest {
    private val bitwardenPackageManager: BitwardenPackageManager = mockk {
        every { getAppLabelForPackageOrNull(any()) } returns null
    }

    @Test
    fun `toDefaultItemName for a website should return the host without www`() {
        mapOf(
            "https://www.test.com" to "test.com",
            "https://login.test.com/path?query=1" to "login.test.com",
            "http://test.com:8080" to "test.com",
            // The autofill save flow removes the scheme.
            "www.test.com" to "test.com",
            "test.com:8443" to "test.com",
            "localhost" to "localhost",
        )
            .forEach { (uri, expected) ->
                assertEquals(expected, uri.toDefaultItemName(bitwardenPackageManager))
            }
    }

    @Test
    fun `toDefaultItemName for an Android app should return the app label`() {
        every {
            bitwardenPackageManager.getAppLabelForPackageOrNull("org.test_bank.app")
        } returns "Test Bank"
        assertEquals(
            "Test Bank",
            "androidapp://org.test_bank.app".toDefaultItemName(bitwardenPackageManager),
        )
    }

    @Test
    fun `toDefaultItemName for an Android app without a label should return the package name`() {
        assertEquals(
            "org.test.app",
            "androidapp://org.test.app".toDefaultItemName(bitwardenPackageManager),
        )
        every { bitwardenPackageManager.getAppLabelForPackageOrNull("org.test.app") } returns " "
        assertEquals(
            "org.test.app",
            "androidapp://org.test.app".toDefaultItemName(bitwardenPackageManager),
        )
    }

    @Test
    fun `toDefaultItemName for an invalid URI should return an empty string`() {
        assertEquals("", "not a uri".toDefaultItemName(bitwardenPackageManager))
    }
}
