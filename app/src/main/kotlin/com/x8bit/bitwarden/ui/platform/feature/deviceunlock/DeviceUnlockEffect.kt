package com.x8bit.bitwarden.ui.platform.feature.deviceunlock

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.bitwarden.annotation.OmitFromCoverage
import com.bitwarden.ui.platform.base.util.EventsEffect
import com.x8bit.bitwarden.ui.platform.composition.LocalBiometricsManager
import com.x8bit.bitwarden.ui.platform.manager.biometrics.BiometricsManager

/**
 * Asks the user for the device lock after the vault is opened, until unlocking with it is on.
 */
@OmitFromCoverage
@Composable
fun DeviceUnlockEffect(
    viewModel: DeviceUnlockViewModel = hiltViewModel(),
    biometricsManager: BiometricsManager = LocalBiometricsManager.current,
) {
    EventsEffect(viewModel = viewModel) { event ->
        when (event) {
            is DeviceUnlockEvent.Authenticate -> {
                biometricsManager.promptBiometrics(
                    onSuccess = {
                        viewModel.trySendAction(DeviceUnlockAction.Authenticated(cipher = it))
                    },
                    // Nothing is turned on, and the next unlock asks again.
                    onCancel = {},
                    onLockOut = {},
                    onError = {},
                    cipher = event.cipher,
                )
            }
        }
    }
    LaunchedEffect(Unit) {
        if (biometricsManager.isBiometricsSupported) {
            viewModel.trySendAction(DeviceUnlockAction.Available)
        }
    }
}
