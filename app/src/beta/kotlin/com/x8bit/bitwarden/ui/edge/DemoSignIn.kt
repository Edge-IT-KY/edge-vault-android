@file:Suppress("UNUSED_PARAMETER")

package com.x8bit.bitwarden.ui.edge

import androidx.compose.runtime.Composable

// Store builds have no demo sign-in. The real one is in src/debug only.

/** Nothing outside test builds. */
@Composable
fun DemoLandingSignIn(onEmailChange: (String) -> Unit, onContinueWithPassword: () -> Unit) = Unit

/** Nothing outside test builds. */
@Composable
fun DemoLoginSignIn(email: String, onPasswordChange: (String) -> Unit, onLogin: () -> Unit) = Unit

/** Nothing outside test builds. */
@Composable
fun DemoUnlockSignIn(email: String, onPasswordChange: (String) -> Unit, onUnlock: () -> Unit) = Unit
