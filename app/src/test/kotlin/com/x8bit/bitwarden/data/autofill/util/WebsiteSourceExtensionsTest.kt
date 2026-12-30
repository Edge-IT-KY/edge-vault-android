package com.x8bit.bitwarden.data.autofill.util

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class WebsiteSourceExtensionsTest {
    @Test
    fun `isWebsiteSource should be true for known browsers`() {
        listOf(
            "com.android.chrome",
            "org.mozilla.firefox",
            "com.microsoft.emmx",
            "com.sec.android.app.sbrowser",
            "com.brave.browser",
            "cz.seznam.sbrowser",
        )
            .forEach { assertTrue(it.isWebsiteSource(), it) }
    }

    @Test
    fun `isWebsiteSource should be false for other apps`() {
        listOf(
            "",
            "com.example.app",
            "com.android.chrome.example",
            "com.android.htmlviewer",
            "com.google.android.gms",
        )
            .forEach { assertFalse(it.isWebsiteSource(), it) }
    }
}
