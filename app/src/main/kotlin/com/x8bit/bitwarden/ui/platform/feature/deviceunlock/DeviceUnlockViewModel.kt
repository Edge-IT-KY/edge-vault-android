package com.x8bit.bitwarden.ui.platform.feature.deviceunlock

import androidx.lifecycle.viewModelScope
import com.bitwarden.ui.platform.base.BaseViewModel
import com.x8bit.bitwarden.data.auth.repository.AuthRepository
import com.x8bit.bitwarden.data.platform.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.crypto.Cipher
import javax.inject.Inject

/**
 * Turns on unlocking with the device lock once the vault has been opened another way.
 */
@HiltViewModel
class DeviceUnlockViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val settingsRepository: SettingsRepository,
) : BaseViewModel<Boolean, DeviceUnlockEvent, DeviceUnlockAction>(
    // Whether the prompt has already been offered since the vault was opened.
    initialState = false,
) {
    override fun handleAction(action: DeviceUnlockAction) {
        when (action) {
            DeviceUnlockAction.Available -> handleAvailable()
            is DeviceUnlockAction.Authenticated -> handleAuthenticated(action)
        }
    }

    private fun handleAvailable() {
        if (state) return
        val account = authRepository.userStateFlow.value?.activeAccount ?: return
        if (account.isBiometricsEnabled || !account.isVaultUnlocked) return
        mutableStateFlow.value = true
        authRepository
            .createCipherOrNull(userId = account.userId)
            ?.let { sendEvent(DeviceUnlockEvent.Authenticate(cipher = it)) }
    }

    private fun handleAuthenticated(action: DeviceUnlockAction.Authenticated) {
        viewModelScope.launch { settingsRepository.setupBiometricsKey(cipher = action.cipher) }
    }
}

/**
 * Events for [DeviceUnlockViewModel].
 */
sealed class DeviceUnlockEvent {
    /**
     * Ask the user to authenticate with the device so that the [cipher] can be used.
     */
    data class Authenticate(val cipher: Cipher) : DeviceUnlockEvent()
}

/**
 * Actions for [DeviceUnlockViewModel].
 */
sealed class DeviceUnlockAction {
    /**
     * The device can unlock the vault.
     */
    data object Available : DeviceUnlockAction()

    /**
     * The user authenticated and the [cipher] is ready.
     */
    data class Authenticated(val cipher: Cipher) : DeviceUnlockAction()
}
