package com.x8bit.bitwarden.data.autofill.util

import android.text.InputType

/**
 * Whether this [Int] is a password [InputType].
 */
val Int.isPasswordInputType: Boolean
    get() {
        // The legacy xamarin app mentions that multi-line input types are coming through with
        // TYPE_TEXT_VARIATION_PASSWORD flags. We have no other context to this.
        if (this.hasFlag(InputType.TYPE_TEXT_FLAG_MULTI_LINE)) return false

        // The variation is a value within a mask, not a set of independent flags.
        return when (this and InputType.TYPE_MASK_VARIATION) {
            InputType.TYPE_TEXT_VARIATION_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
                -> true

            else -> false
        }
    }

/**
 * Whether this [Int] is a username [InputType].
 */
val Int.isUsernameInputType: Boolean
    get() = this.hasFlag(InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS)

/**
 * Whether this [Int] contains [flag].
 */
private fun Int.hasFlag(flag: Int): Boolean = (this and flag) == flag
