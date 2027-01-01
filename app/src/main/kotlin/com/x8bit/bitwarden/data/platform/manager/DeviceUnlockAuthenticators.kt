@file:OmitFromCoverage

package com.x8bit.bitwarden.data.platform.manager

import android.os.Build
import androidx.biometric.BiometricManager.Authenticators
import com.bitwarden.annotation.OmitFromCoverage
import com.bitwarden.core.util.isBuildVersionAtLeast

/**
 * The authenticators that can unlock the vault: a strong biometric and, where the OS can tie a key
 * to it (Android 11+), the device PIN, pattern or password.
 */
val deviceUnlockAuthenticators: Int
    get() = if (isBuildVersionAtLeast(Build.VERSION_CODES.R)) {
        Authenticators.BIOMETRIC_STRONG or Authenticators.DEVICE_CREDENTIAL
    } else {
        Authenticators.BIOMETRIC_STRONG
    }
