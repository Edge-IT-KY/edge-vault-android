package com.x8bit.bitwarden.ui.vault.feature.addedit.util

import com.bitwarden.data.manager.BitwardenPackageManager
import com.bitwarden.ui.platform.base.util.orNullIfBlank
import com.bitwarden.ui.platform.base.util.toHostOrPathOrNull
import com.x8bit.bitwarden.data.platform.util.getHostOrNull
import com.x8bit.bitwarden.data.platform.util.isAndroidApp

private const val ANDROID_APP_PROTOCOL: String = "androidapp://"

/**
 * Returns the readable name a new vault item should get when it is created for this URI:
 *
 * - For a website, its host without a leading "www." (`https://www.test.com/login` -> `test.com`).
 * - For an Android app, the name shown under its icon (`androidapp://com.test.app` -> `Test`), or
 *   the package name when the app cannot be looked up.
 *
 * Returns an empty string when no name can be determined.
 */
fun String.toDefaultItemName(
    bitwardenPackageManager: BitwardenPackageManager,
): String =
    if (this.isAndroidApp()) {
        val packageName = this.removePrefix(ANDROID_APP_PROTOCOL)
        bitwardenPackageManager
            .getAppLabelForPackageOrNull(packageName = packageName)
            .orNullIfBlank()
            ?: packageName
    } else {
        (this.getHostOrNull() ?: this.toHostOrPathOrNull())
            .orEmpty()
            .removePrefix("www.")
    }
