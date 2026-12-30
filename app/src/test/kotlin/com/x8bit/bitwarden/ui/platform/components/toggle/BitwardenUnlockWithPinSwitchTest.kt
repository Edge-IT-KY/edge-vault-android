package com.x8bit.bitwarden.ui.platform.components.toggle

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.filterToOne
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.bitwarden.ui.platform.components.model.CardStyle
import com.bitwarden.ui.platform.theme.BitwardenTheme
import com.bitwarden.ui.util.assertNoDialogExists
import com.x8bit.bitwarden.ui.platform.base.BitwardenComposeTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class BitwardenUnlockWithPinSwitchTest : BitwardenComposeTest() {

    private val actions = mutableListOf<UnlockWithPinState>()
    private val restorationTester by lazy { StateRestorationTester(composeTestRule) }

    @Before
    fun setUp() {
        restorationTester.setContent {
            BitwardenTheme {
                BitwardenUnlockWithPinSwitch(
                    isUnlockWithPasswordEnabled = true,
                    isUnlockWithPinEnabled = false,
                    onUnlockWithPinToggleAction = { actions.add(it) },
                    cardStyle = CardStyle.Full,
                )
            }
        }
    }

    @Test
    fun `PIN should be requested again when the screen is rebuilt during confirmation`() {
        composeTestRule.onNodeWithText("Unlock with PIN code").performClick()
        submitPin(pin = "1234")

        restorationTester.emulateSavedInstanceStateRestore()

        composeTestRule
            .onNodeWithText("Require master password on app restart?")
            .assertDoesNotExist()
        submitPin(pin = "5678")
        clickDialogText(text = "Yes")

        composeTestRule.assertNoDialogExists()
        assertEquals(
            listOf(
                UnlockWithPinState.Enabled(
                    pin = "5678",
                    shouldRequireMasterPasswordOnRestart = true,
                ),
            ),
            actions.filterIsInstance<UnlockWithPinState.Enabled>(),
        )
    }

    @Test
    fun `Cancel after a screen rebuild during confirmation should disable PIN unlock`() {
        composeTestRule.onNodeWithText("Unlock with PIN code").performClick()
        submitPin(pin = "1234")

        restorationTester.emulateSavedInstanceStateRestore()
        clickDialogText(text = "Cancel")

        composeTestRule.assertNoDialogExists()
        assertEquals(UnlockWithPinState.Disabled, actions.last())
    }

    private fun submitPin(pin: String) {
        composeTestRule
            .onAllNodesWithText("PIN")
            .filterToOne(hasAnyAncestor(isDialog()))
            .assertIsDisplayed()
            .performTextInput(pin)
        clickDialogText(text = "Submit")
    }

    private fun clickDialogText(text: String) {
        composeTestRule
            .onAllNodesWithText(text)
            .filterToOne(hasAnyAncestor(isDialog()))
            .performClick()
    }
}
