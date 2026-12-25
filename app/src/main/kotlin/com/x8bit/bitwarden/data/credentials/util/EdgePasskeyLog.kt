package com.x8bit.bitwarden.data.credentials.util

/**
 * Android log tag for the passkey lookup. It is written with `android.util.Log` because release
 * builds plant no Timber tree. Never put names, ids, websites or any vault data in these lines.
 */
const val EDGE_PASSKEY_LOG_TAG: String = "EdgePasskey"
