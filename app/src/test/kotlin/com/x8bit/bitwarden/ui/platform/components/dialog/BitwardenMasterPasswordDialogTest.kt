package com.x8bit.bitwarden.ui.platform.components.dialog

import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import com.x8bit.bitwarden.ui.platform.base.BitwardenComposeTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class BitwardenMasterPasswordDialogTest : BitwardenComposeTest() {

    private val confirmed = mutableListOf<String>()

    @Before
    fun setUp() {
        setContent {
            BitwardenMasterPasswordDialog(
                onConfirmClick = { confirmed.add(it) },
                onDismissRequest = {},
            )
        }
    }

    @Test
    fun `keyboard done with an empty field should not confirm`() {
        composeTestRule
            .onNodeWithTag("AlertInputField")
            .performImeAction()

        assertEquals(emptyList<String>(), confirmed)
    }

    @Test
    fun `keyboard done with text entered should confirm with that text`() {
        composeTestRule
            .onNodeWithTag("AlertInputField")
            .performTextInput("text")
        composeTestRule
            .onNodeWithTag("AlertInputField")
            .performImeAction()

        assertEquals(listOf("text"), confirmed)
    }
}
