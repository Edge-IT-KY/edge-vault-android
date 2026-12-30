package com.x8bit.bitwarden.data.platform.manager

import javax.crypto.Cipher

/**
 * Responsible for managing Android keystore encryption and decryption.
 */
interface BiometricsEncryptionManager {
    /**
     * Creates a [Cipher] built from a keystore.
     */
    fun createCipherOrNull(
        userId: String,
    ): Cipher?

    /**
     * Creates an encrypting [Cipher] for replacing the stored biometric unlock key. The currently
     * stored data is left in place, so it stays usable until the replacement has been saved. It is
     * only cleared if its keystore key can no longer be used.
     */
    fun createCipherForUpdateOrNull(
        userId: String,
    ): Cipher?

    /**
     * Clears the data associated with the users biometrics.
     */
    fun clearBiometrics(userId: String)

    /**
     * Gets the [Cipher] built from a keystore, or creates one if it doesn't already exist.
     */
    fun getOrCreateCipher(
        userId: String,
    ): Cipher?

    /**
     * Checks to verify that the biometrics integrity is still valid. This returns `true` if the
     * biometrics data has not changed since the app setup biometrics; `false` will be returned if
     * it has changed.
     */
    fun isBiometricIntegrityValid(
        userId: String,
    ): Boolean

    /**
     * Returns a boolean indicating whether the system reflects biometric availability.
     */
    fun isAccountBiometricIntegrityValid(userId: String): Boolean
}
