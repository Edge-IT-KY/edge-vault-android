package com.x8bit.bitwarden.edge

import android.content.Intent
import com.x8bit.bitwarden.CredentialProviderActivity
import com.x8bit.bitwarden.MainActivity
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * The platform's default `onNewIntent(intent, caller)` already calls `onNewIntent(intent)`, so an
 * activity that acts on new intents must override only the single-argument version.
 */
class NewIntentOverrideTest {

    @Test
    fun `activities that act on new intents override only the single argument onNewIntent`() {
        listOf(MainActivity::class.java, CredentialProviderActivity::class.java).forEach { clazz ->
            val overrides = clazz
                .declaredMethods
                .filter { it.name == "onNewIntent" }
                .map { it.parameterTypes.toList() }
            assertEquals(listOf(listOf(Intent::class.java)), overrides, clazz.simpleName)
        }
    }
}
