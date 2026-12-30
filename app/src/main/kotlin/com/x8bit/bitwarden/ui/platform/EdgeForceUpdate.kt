package com.x8bit.bitwarden.ui.platform

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.bitwarden.core.util.isBuildVersionAtLeast
import com.bitwarden.ui.platform.theme.BitwardenTheme
import com.x8bit.bitwarden.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Edge IT: automatic force update.
 *
 * A small file on the `app-min` branch of this repo (`min.json`, written by the "Force update" workflow once a
 * Google Play version is really live) says the oldest version code that may still be used. When this build is
 * older, the app shows only an "Update now" screen that opens Google Play. Any problem reading the file
 * (offline, bad JSON, timeout) means no gate, so a broken file can never lock people out. A min of 0 means off.
 *
 * Google Play may be unable to update a copy that it did not install (a different signing key), so for such a copy the
 * screen also says how to move to the Google Play version.
 */
object EdgeForceUpdate {
    private const val MIN_URL =
        "https://raw.githubusercontent.com/Edge-IT-KY/edge-vault-android/app-min/min.json"
    const val STORE_URL: String = "https://play.google.com/store/apps/details?id=com.edgeitky.vault"
    private const val PLAY_PACKAGE = "com.android.vending"

    /** Whether [versionCode] is older than [minCode] (a [minCode] of 0 or less never gates). */
    fun isBlocked(versionCode: Int, minCode: Int): Boolean = minCode > 0 && versionCode < minCode

    /** Whether [installerPackageName] is Google Play. Unknown (null) counts as not Google Play. */
    fun isFromGooglePlay(installerPackageName: String?): Boolean =
        installerPackageName == PLAY_PACKAGE

    /** The package that installed this app, or null when Android does not say. */
    @Suppress("DEPRECATION", "TooGenericExceptionCaught", "SwallowedException")
    fun installerPackageName(context: Context): String? =
        try {
            if (isBuildVersionAtLeast(Build.VERSION_CODES.R)) {
                context.packageManager
                    .getInstallSourceInfo(context.packageName)
                    .installingPackageName
            } else {
                context.packageManager.getInstallerPackageName(context.packageName)
            }
        } catch (e: Exception) {
            null
        }

    /** Reads the minimum version code, or null when it can't be read. */
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    suspend fun fetchMinCode(): Int? = withContext(Dispatchers.IO) {
        try {
            val connection = URL(MIN_URL).openConnection() as HttpURLConnection
            connection.connectTimeout = 8_000
            connection.readTimeout = 8_000
            connection.useCaches = false
            connection.setRequestProperty("Cache-Control", "no-cache")
            try {
                if (connection.responseCode != HttpURLConnection.HTTP_OK) return@withContext null
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                JSONObject(body).getInt("min_code")
            } finally {
                connection.disconnect()
            }
        } catch (e: Exception) {
            null
        }
    }
}

/**
 * Shows [content] normally, or only the "Update now" screen when this build is older than the minimum.
 * Checked every time the app comes to the front.
 *
 * The splash screen stays up until [onSplashScreenRemoved] is called. [content] normally does that, so the gate
 * calls it itself when it shows the "Update now" screen instead.
 */
@Composable
fun EdgeForceUpdateGate(
    onSplashScreenRemoved: () -> Unit,
    versionCode: Int = BuildConfig.VERSION_CODE,
    fetchMinCode: suspend () -> Int? = EdgeForceUpdate::fetchMinCode,
    content: @Composable () -> Unit,
) {
    var blocked by remember { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val minCode = fetchMinCode() ?: return@repeatOnLifecycle
            blocked = EdgeForceUpdate.isBlocked(versionCode = versionCode, minCode = minCode)
        }
    }
    if (blocked) {
        LaunchedEffect(Unit) { onSplashScreenRemoved() }
        EdgeForceUpdateScreen()
    } else {
        content()
    }
}

/**
 * The "Update now" screen. It replaces the NavHost, which normally paints the app background, so it must set its
 * own background and text colors: the window behind it is transparent (black) on most Android versions.
 */
@Composable
internal fun EdgeForceUpdateScreen(
    installerPackageName: String? = EdgeForceUpdate.installerPackageName(LocalContext.current),
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BitwardenTheme.colorScheme.background.primary)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "Update needed",
            style = MaterialTheme.typography.headlineMedium,
            color = BitwardenTheme.colorScheme.text.primary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "This version of Edge IT Vault is out of date. Update it from Google Play to keep " +
                "using it. Your vault is safe and nothing was lost.",
            style = MaterialTheme.typography.bodyLarge,
            color = BitwardenTheme.colorScheme.text.primary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(EdgeForceUpdate.STORE_URL))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            },
        ) {
            Text(text = "Update now")
        }
        if (!EdgeForceUpdate.isFromGooglePlay(installerPackageName)) {
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = "This copy was not installed by Google Play, so Google Play may not be able " +
                    "to update it. If it can't, uninstall Edge IT Vault, install it from Google " +
                    "Play, then sign in again. Your saved items stay in your account. App settings " +
                    "on this phone need to be set up again.",
                style = MaterialTheme.typography.bodyMedium,
                color = BitwardenTheme.colorScheme.text.primary,
                textAlign = TextAlign.Center,
            )
        }
    }
}
