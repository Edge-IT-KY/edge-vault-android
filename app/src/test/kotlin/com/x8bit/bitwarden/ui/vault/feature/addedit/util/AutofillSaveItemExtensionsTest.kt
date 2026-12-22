package com.x8bit.bitwarden.ui.vault.feature.addedit.util

import com.bitwarden.data.manager.BitwardenPackageManager
import com.x8bit.bitwarden.data.autofill.model.AutofillSaveItem
import com.x8bit.bitwarden.ui.vault.feature.addedit.VaultAddEditState
import com.x8bit.bitwarden.ui.vault.feature.addedit.model.UriItem
import com.x8bit.bitwarden.ui.vault.model.VaultCardBrand
import com.x8bit.bitwarden.ui.vault.model.VaultCardExpirationMonth
import com.x8bit.bitwarden.ui.vault.model.VaultItemCipherType
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.util.UUID

class AutofillSaveItemExtensionsTest {
    private val bitwardenPackageManager: BitwardenPackageManager = mockk {
        every { getAppLabelForPackageOrNull(any()) } returns null
    }

    @BeforeEach
    fun setUp() {
        mockkStatic(UUID::randomUUID)
    }

    @BeforeEach
    fun tearDown() {
        unmockkStatic(UUID::randomUUID)
    }

    @Test
    fun `toDefaultAddTypeContent for a Card type should return the correct Content`() {
        assertEquals(
            VaultAddEditState.ViewState.Content(
                common = VaultAddEditState.ViewState.Content.Common(),
                isIndividualVaultDisabled = false,
                type = VaultAddEditState.ViewState.Content.ItemType.Card(
                    cardHolderName = "cardholderName",
                    number = "number",
                    expirationMonth = VaultCardExpirationMonth.JANUARY,
                    expirationYear = "2024",
                    securityCode = "securityCode",
                    brand = VaultCardBrand.VISA,
                ),
            ),
            AutofillSaveItem.Card(
                cardholderName = "cardholderName",
                number = "number",
                expirationMonth = "1",
                expirationYear = "2024",
                securityCode = "securityCode",
                brand = "visa",
            )
                .toDefaultAddTypeContent(
                    isIndividualVaultDisabled = false,
                    bitwardenPackageManager = bitwardenPackageManager,
                ),
        )
    }

    @Test
    fun `toDefaultAddTypeContent for a Login type should return the correct Content`() {
        every { UUID.randomUUID().toString() } returns "uuid"
        assertEquals(
            VaultAddEditState.ViewState.Content(
                common = VaultAddEditState.ViewState.Content.Common(
                    name = "test.com",
                ),
                isIndividualVaultDisabled = true,
                type = VaultAddEditState.ViewState.Content.ItemType.Login(
                    username = "username",
                    password = "password",
                    uriList = listOf(
                        UriItem(
                            id = "uuid",
                            uri = "https://www.test.com",
                            match = null,
                            checksum = null,
                        ),
                    ),
                ),
            ),
            AutofillSaveItem.Login(
                username = "username",
                password = "password",
                uri = "https://www.test.com",
            )
                .toDefaultAddTypeContent(
                    isIndividualVaultDisabled = true,
                    bitwardenPackageManager = bitwardenPackageManager,
                ),
        )
    }

    @Test
    fun `toVaultItemCipherType should return the correct VaultItemCipherType`() {
        assertEquals(
            VaultItemCipherType.CARD,
            mockk<AutofillSaveItem.Card>().toVaultItemCipherType(),
        )

        assertEquals(
            VaultItemCipherType.LOGIN,
            mockk<AutofillSaveItem.Login>().toVaultItemCipherType(),
        )
    }

    @Test
    fun `toDefaultAddTypeContent for a Login in an Android app should use the app label as name`() {
        every {
            bitwardenPackageManager.getAppLabelForPackageOrNull("org.test.app")
        } returns "Test App"
        val content = AutofillSaveItem.Login(
            username = "username",
            password = "password",
            uri = "androidapp://org.test.app",
        )
            .toDefaultAddTypeContent(
                isIndividualVaultDisabled = false,
                bitwardenPackageManager = bitwardenPackageManager,
            )
        assertEquals("Test App", content.common.name)
    }
}
