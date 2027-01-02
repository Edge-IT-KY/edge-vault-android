package com.x8bit.bitwarden.edge

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import java.io.File

/**
 * Send is turned off, so the app must not be offered in the system share sheet.
 */
class ShareTargetTest {

    @Test
    fun `the manifest does not declare a share target`() {
        val manifest = File("src/main/AndroidManifest.xml").readText()

        assertFalse(manifest.contains("android.intent.action.SEND"))
    }
}
