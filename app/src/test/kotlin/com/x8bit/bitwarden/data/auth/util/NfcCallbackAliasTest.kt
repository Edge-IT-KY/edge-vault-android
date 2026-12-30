package com.x8bit.bitwarden.data.auth.util

import android.content.ComponentName
import android.content.pm.PackageManager
import com.bitwarden.ui.platform.base.BaseRobolectricTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.robolectric.RuntimeEnvironment

class NfcCallbackAliasTest : BaseRobolectricTest() {
    @Test
    fun `the NFC callback alias is private and opens the auth callback activity`() {
        val context = RuntimeEnvironment.getApplication()

        val info = context.packageManager.getActivityInfo(
            ComponentName(context.packageName, NFC_CALLBACK_CLASS_NAME),
            PackageManager.ComponentInfoFlags.of(0),
        )

        assertFalse(info.exported)
        assertEquals("com.x8bit.bitwarden.AuthCallbackActivity", info.targetActivity)
    }
}
