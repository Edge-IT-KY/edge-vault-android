package com.x8bit.bitwarden.ui.platform

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import com.x8bit.bitwarden.ui.platform.base.BitwardenComposeTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EdgeForceUpdateGateTest : BitwardenComposeTest() {

    private var isSplashScreenRemoved: Boolean = false

    @Test
    fun `below the minimum shows the update screen and removes the splash screen`() {
        setGate(minCode = 500)

        composeTestRule.onNodeWithText("Update now").assertIsDisplayed()
        composeTestRule.onNodeWithText(CONTENT).assertDoesNotExist()
        assertTrue(isSplashScreenRemoved)
    }

    @Test
    fun `at the minimum shows the content and leaves the splash screen to it`() {
        setGate(minCode = 400)

        composeTestRule.onNodeWithText(CONTENT).assertIsDisplayed()
        assertFalse(isSplashScreenRemoved)
    }

    @Test
    fun `unreadable minimum shows the content and leaves the splash screen to it`() {
        setGate(minCode = null)

        composeTestRule.onNodeWithText(CONTENT).assertIsDisplayed()
        assertFalse(isSplashScreenRemoved)
    }

    private fun setGate(minCode: Int?) {
        setContent {
            EdgeForceUpdateGate(
                onSplashScreenRemoved = { isSplashScreenRemoved = true },
                versionCode = 400,
                fetchMinCode = { minCode },
            ) {
                Text(text = CONTENT)
            }
        }
    }
}

private const val CONTENT = "App content"
