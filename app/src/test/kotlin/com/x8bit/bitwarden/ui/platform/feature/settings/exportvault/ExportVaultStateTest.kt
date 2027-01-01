package com.x8bit.bitwarden.ui.platform.feature.settings.exportvault

import android.os.Parcel
import com.bitwarden.ui.platform.base.BaseRobolectricTest
import com.x8bit.bitwarden.ui.auth.feature.completeregistration.PasswordStrengthState
import com.x8bit.bitwarden.ui.platform.feature.settings.exportvault.model.ExportVaultFormat
import org.junit.Assert.assertEquals
import org.junit.Test

class ExportVaultStateTest : BaseRobolectricTest() {

    @Test
    fun `restored state should keep the selected options and reset the form input`() {
        val state = ExportVaultState(
            confirmFilePasswordInput = "confirm",
            dialogState = null,
            exportData = "data",
            exportFormat = ExportVaultFormat.JSON_ENCRYPTED,
            filePasswordInput = "file",
            passwordInput = "password",
            passwordStrengthState = PasswordStrengthState.STRONG,
            policyPreventsExport = false,
            showSendCodeButton = true,
        )

        val parcel = Parcel.obtain()
        parcel.writeParcelable(state, 0)
        parcel.setDataPosition(0)
        val restored = parcel.readParcelable(
            ExportVaultState::class.java.classLoader,
            ExportVaultState::class.java,
        )
        parcel.recycle()

        assertEquals(
            ExportVaultState(
                dialogState = null,
                exportFormat = ExportVaultFormat.JSON_ENCRYPTED,
                policyPreventsExport = false,
                showSendCodeButton = true,
            ),
            restored,
        )
    }
}
