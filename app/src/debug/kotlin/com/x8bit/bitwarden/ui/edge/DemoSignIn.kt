package com.x8bit.bitwarden.ui.edge

import android.content.Context
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.bitwarden.ui.platform.base.util.standardHorizontalMargin
import com.bitwarden.ui.platform.components.button.BitwardenOutlinedButton
import org.json.JSONObject
import java.io.File

/*
 * Test builds only (the debug build type): a "Use demo account" button so testing needs no typed
 * password. Release and beta compile the empty functions in their own source sets instead.
 *
 * No sign-in is built into the app or kept in the repo. The button appears only when the tester has
 * put demo-account.json on the phone (see docs/TEST-BUILD.md).
 */

private const val DEMO_FILE = "demo-account.json"
private const val DEMO_LABEL = "Use demo account"

private data class DemoAccount(val email: String, val password: String)

// Set by the first screen's button so the password screen it opens finishes the sign-in.
private var pendingSignIn = false

private fun readDemoAccount(context: Context): DemoAccount? = runCatching {
    val json = JSONObject(File(context.filesDir, DEMO_FILE).readText())
    DemoAccount(email = json.getString("email"), password = json.getString("password"))
}.getOrNull()

@Composable
private fun rememberDemoAccount(): DemoAccount? {
    val context = LocalContext.current
    return remember { readDemoAccount(context) }
}

@Composable
private fun DemoButton(onClick: () -> Unit) {
    Spacer(modifier = Modifier.height(12.dp))
    BitwardenOutlinedButton(
        label = DEMO_LABEL,
        onClick = onClick,
        modifier = Modifier
            .testTag("DemoAccountButton")
            .standardHorizontalMargin()
            .fillMaxWidth(),
    )
}

/** First screen: enters the demo email and moves on to the password screen. */
@Composable
fun DemoLandingSignIn(
    onEmailChange: (String) -> Unit,
    onContinueWithPassword: () -> Unit,
) {
    val account = rememberDemoAccount() ?: return
    DemoButton {
        pendingSignIn = true
        onEmailChange(account.email)
        onContinueWithPassword()
    }
}

/** Password screen. Only ever fills the password for the demo account's own email. */
@Composable
fun DemoLoginSignIn(
    email: String,
    onPasswordChange: (String) -> Unit,
    onLogin: () -> Unit,
) {
    val account = rememberDemoAccount()?.takeIf { it.email.equals(email, ignoreCase = true) }
    val signIn = {
        if (account != null) {
            onPasswordChange(account.password)
            onLogin()
        }
    }
    LaunchedEffect(Unit) {
        if (pendingSignIn) {
            pendingSignIn = false
            signIn()
        }
    }
    if (account != null) DemoButton(onClick = signIn)
}

/** Lock screen of the demo account. */
@Composable
fun DemoUnlockSignIn(
    email: String,
    onPasswordChange: (String) -> Unit,
    onUnlock: () -> Unit,
) {
    val account = rememberDemoAccount()
        ?.takeIf { it.email.equals(email, ignoreCase = true) }
        ?: return
    DemoButton {
        onPasswordChange(account.password)
        onUnlock()
    }
}
