package com.x8bit.bitwarden.ui.platform

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class EdgeForceUpdateTest {
    @Test
    fun `isFromGooglePlay is true only for Google Play`() {
        assertTrue(EdgeForceUpdate.isFromGooglePlay("com.android.vending"))
        assertFalse(EdgeForceUpdate.isFromGooglePlay("com.google.android.packageinstaller"))
        assertFalse(EdgeForceUpdate.isFromGooglePlay(null))
    }

    @Test
    fun `isBlocked is false when the minimum is off`() {
        assertFalse(EdgeForceUpdate.isBlocked(versionCode = 400, minCode = 0))
        assertFalse(EdgeForceUpdate.isBlocked(versionCode = 400, minCode = -1))
    }

    @Test
    fun `isBlocked is true for an older build`() {
        assertTrue(EdgeForceUpdate.isBlocked(versionCode = 400, minCode = 500))
    }

    @Test
    fun `isBlocked is false for the same or a newer build`() {
        assertFalse(EdgeForceUpdate.isBlocked(versionCode = 500, minCode = 500))
        assertFalse(EdgeForceUpdate.isBlocked(versionCode = 600, minCode = 500))
    }
}
