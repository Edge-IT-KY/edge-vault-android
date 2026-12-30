package com.x8bit.bitwarden.ui.platform

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import com.bitwarden.ui.platform.feature.settings.appearance.model.AppTheme
import com.bitwarden.ui.platform.theme.color.darkBitwardenColorScheme
import com.bitwarden.ui.platform.theme.color.lightBitwardenColorScheme
import com.x8bit.bitwarden.ui.platform.base.BitwardenComposeTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.GraphicsMode

/**
 * Draws the screen for real, because the bug this guards against (black text on a black window) can't be seen in the
 * semantics tree.
 */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class EdgeForceUpdateScreenTest : BitwardenComposeTest() {

    @Test
    fun `screen is readable in light mode`() {
        assertReadable(
            theme = AppTheme.LIGHT,
            background = lightBitwardenColorScheme.background.primary,
        )
    }

    @Test
    fun `screen is readable in dark mode`() {
        assertReadable(
            theme = AppTheme.DARK,
            background = darkBitwardenColorScheme.background.primary,
        )
    }

    @Test
    fun `a copy not installed by Google Play also says how to move to it`() {
        setContent { EdgeForceUpdateScreen(installerPackageName = null) }

        composeTestRule.onNodeWithText("Update now").assertIsDisplayed()
        composeTestRule
            .onNodeWithText(text = "not installed by Google Play", substring = true)
            .assertExists()
    }

    @Test
    fun `a copy installed by Google Play shows no extra steps`() {
        setContent { EdgeForceUpdateScreen(installerPackageName = "com.android.vending") }

        composeTestRule
            .onNodeWithText(text = "not installed by Google Play", substring = true)
            .assertDoesNotExist()
    }

    private fun assertReadable(theme: AppTheme, background: Color) {
        setContent(theme = theme) { EdgeForceUpdateScreen() }

        val corner = composeTestRule.onRoot().captureToImage().toPixelMap()[0, 0]
        assertEquals(background, corner)

        listOf("Update needed", "This version of Edge IT Vault").forEach { text ->
            val pixels = composeTestRule
                .onNodeWithText(text = text, substring = true)
                .captureToImage()
                .toPixelMap()
            val luminances = (0 until pixels.height).flatMap { y ->
                (0 until pixels.width).map { x -> pixels[x, y].luminance() }
            }
            val contrast = (luminances.max() + 0.05f) / (luminances.min() + 0.05f)
            assertTrue("\"$text\" has a contrast of only $contrast", contrast >= MIN_CONTRAST)
        }
    }
}

/** The WCAG AA minimum contrast for normal text. */
private const val MIN_CONTRAST = 4.5f
