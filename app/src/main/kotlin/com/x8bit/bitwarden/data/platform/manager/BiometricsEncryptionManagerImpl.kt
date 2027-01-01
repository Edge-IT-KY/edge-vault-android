package com.x8bit.bitwarden.data.platform.manager

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import com.bitwarden.annotation.OmitFromCoverage
import com.bitwarden.core.util.isBuildVersionAtLeast
import com.x8bit.bitwarden.BuildConfig
import com.x8bit.bitwarden.data.auth.datasource.disk.AuthDiskSource
import com.x8bit.bitwarden.data.platform.datasource.disk.SettingsDiskSource
import timber.log.Timber
import java.security.InvalidAlgorithmParameterException
import java.security.InvalidKeyException
import java.security.KeyStore
import java.security.KeyStoreException
import java.security.NoSuchAlgorithmException
import java.security.NoSuchProviderException
import java.security.ProviderException
import java.security.UnrecoverableKeyException
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.NoSuchPaddingException
import javax.crypto.SecretKey
import javax.crypto.spec.IvParameterSpec

/**
 * Default implementation of [BiometricsEncryptionManager] for managing Android keystore encryption
 * and decryption.
 */
@Suppress("TooManyFunctions")
@OmitFromCoverage
class BiometricsEncryptionManagerImpl(
    private val authDiskSource: AuthDiskSource,
    private val settingsDiskSource: SettingsDiskSource,
) : BiometricsEncryptionManager {
    private val keystore = KeyStore
        .getInstance(ENCRYPTION_KEYSTORE_NAME)
        .also { it.load(null) }

    override fun createCipherOrNull(userId: String): Cipher? {
        retireBiometricOnlyKey(userId = userId)
        val secretKey: SecretKey = generateKeyOrNull(userId = userId)
            ?: run {
                // user removed all biometrics from the device
                destroyBiometrics(userId = userId)
                return null
            }
        val cipher = try {
            Cipher.getInstance(CIPHER_TRANSFORMATION)
        } catch (nsae: NoSuchAlgorithmException) {
            Timber.w(nsae, "createCipherOrNull failed to get cipher instance")
            return null
        } catch (nspe: NoSuchPaddingException) {
            Timber.w(nspe, "createCipherOrNull failed to get cipher instance")
            return null
        }
        // Instantiate integrity values.
        createIntegrityValues(userId = userId)
        // A newly generated key should always initialize, but never hand back an unusable cipher.
        val isCipherInitialized = cipher.initializeCipher(userId = userId, secretKey = secretKey)
        return cipher.takeIf { isCipherInitialized }
    }

    override fun createCipherForUpdateOrNull(userId: String): Cipher? {
        retireBiometricOnlyKey(userId = userId)
        // Generating a key replaces the one the stored data depends on, so reuse the existing key.
        val secretKey = getSecretKeyOrNull(userId = userId)
            ?: getSecretKeyOrNull(userId = null)
            ?: return recreateCipherOrNull(userId = userId)
        return try {
            Cipher
                .getInstance(CIPHER_TRANSFORMATION)
                .apply { init(Cipher.ENCRYPT_MODE, secretKey) }
        } catch (nsae: NoSuchAlgorithmException) {
            Timber.w(nsae, "createCipherForUpdateOrNull failed to get cipher instance")
            null
        } catch (nspe: NoSuchPaddingException) {
            Timber.w(nspe, "createCipherForUpdateOrNull failed to get cipher instance")
            null
        } catch (ike: InvalidKeyException) {
            // The key can no longer be used, so neither can the data stored with it.
            Timber.w(ike, "createCipherForUpdateOrNull failed to initialize cipher")
            recreateCipherOrNull(userId = userId)
        }
    }

    override fun clearBiometrics(userId: String) {
        settingsDiskSource.systemBiometricIntegritySource?.let { systemBioIntegrityState ->
            settingsDiskSource.storeAccountBiometricIntegrityValidity(
                userId = userId,
                systemBioIntegrityState = systemBioIntegrityState,
                value = null,
            )
        }
        authDiskSource.storeUserBiometricUnlockKey(userId = userId, biometricsKey = null)
        authDiskSource.storeUserBiometricInitVector(userId = userId, iv = null)
        keystore.deleteEntry(encryptionKeyName(userId = userId))
    }

    override fun getOrCreateCipher(userId: String): Cipher? {
        retireBiometricOnlyKey(userId = userId)
        // Attempt to get the user scoped key. If that fails, we check to see if a legacy key
        // is available. If neither succeeds, then we need to generate a new one.
        val secretKey: SecretKey = getSecretKeyOrNull(userId = userId)
            ?: getSecretKeyOrNull(userId = null)
            ?: generateKeyOrNull(userId = userId)
            ?: run {
                // user removed all biometrics from the device
                destroyBiometrics(userId = userId)
                return null
            }

        val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
        val isCipherInitialized = cipher.initializeCipher(userId = userId, secretKey = secretKey)
        return cipher?.takeIf { isCipherInitialized }
    }

    override fun isBiometricIntegrityValid(userId: String): Boolean =
        isSystemBiometricIntegrityValid(userId) && isAccountBiometricIntegrityValid(userId)

    override fun isAccountBiometricIntegrityValid(userId: String): Boolean {
        val systemBioIntegrityState = settingsDiskSource
            .systemBiometricIntegritySource
            ?: return false
        return settingsDiskSource
            .getAccountBiometricIntegrityValidity(
                userId = userId,
                systemBioIntegrityState = systemBioIntegrityState,
            )
            ?: false
    }

    private fun getKeyGenParameterSpec(userId: String): KeyGenParameterSpec =
        KeyGenParameterSpec
            .Builder(
                encryptionKeyName(userId = userId),
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
            .setBlockModes(KeyProperties.BLOCK_MODE_CBC)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_PKCS7)
            .setUserAuthenticationRequired(true)
            .setInvalidatedByBiometricEnrollment(true)
            .apply {
                if (isBuildVersionAtLeast(Build.VERSION_CODES.R)) {
                    // A timeout of 0 requires authentication for every use of the key.
                    setUserAuthenticationParameters(
                        0,
                        KeyProperties.AUTH_BIOMETRIC_STRONG or KeyProperties.AUTH_DEVICE_CREDENTIAL,
                    )
                }
            }
            .build()

    private fun encryptionKeyName(userId: String?): String =
        if (isBuildVersionAtLeast(Build.VERSION_CODES.R)) {
            keyAlias(prefix = "device_unlock", userId = userId)
        } else {
            keyAlias(prefix = "biometric_integrity", userId = userId)
        }

    private fun keyAlias(prefix: String, userId: String?): String =
        "${BuildConfig.APPLICATION_ID}.$prefix${userId?.let { ".$it" }.orEmpty()}"

    /**
     * Removes a key from an earlier version that cannot be used with the device credential, along
     * with the data it protects, so that it is set up again.
     */
    private fun retireBiometricOnlyKey(userId: String) {
        if (!isBuildVersionAtLeast(Build.VERSION_CODES.R)) return
        val oldAliases = listOf(userId, null)
            .map { keyAlias(prefix = "biometric_integrity", userId = it) }
            .filter { keystore.containsAlias(it) }
        if (oldAliases.isEmpty()) return
        clearBiometrics(userId = userId)
        oldAliases.forEach { keystore.deleteEntry(it) }
    }

    /**
     * Generates a [SecretKey] from which the [Cipher] will be generated, or `null` if a key cannot
     * be generated.
     */
    private fun generateKeyOrNull(userId: String): SecretKey? {
        val keyGen = try {
            KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ENCRYPTION_KEYSTORE_NAME)
        } catch (nsae: NoSuchAlgorithmException) {
            Timber.w(nsae, "generateKeyOrNull failed to get key generator instance")
            return null
        } catch (nspe: NoSuchProviderException) {
            Timber.w(nspe, "generateKeyOrNull failed to get key generator instance")
            return null
        } catch (iae: IllegalArgumentException) {
            Timber.w(iae, "generateKeyOrNull failed to get key generator instance")
            return null
        }

        return try {
            keyGen.init(getKeyGenParameterSpec(userId = userId))
            keyGen.generateKey()
        } catch (iape: InvalidAlgorithmParameterException) {
            Timber.w(iape, "generateKeyOrNull failed to initialize and generate key")
            null
        } catch (pe: ProviderException) {
            Timber.w(pe, "generateKeyOrNull failed to initialize and generate key")
            null
        }
    }

    /**
     * Returns the [SecretKey] stored in the keystore, or null if there isn't one.
     */
    private fun getSecretKeyOrNull(userId: String?): SecretKey? =
        try {
            keystore
                .getKey(encryptionKeyName(userId = userId), null)
                ?.let { it as SecretKey }
        } catch (kse: KeyStoreException) {
            // keystore was not loaded
            Timber.w(kse, "getSecretKeyOrNull failed to retrieve secret key")
            null
        } catch (nsae: NoSuchAlgorithmException) {
            // keystore algorithm cannot be found
            Timber.w(nsae, "getSecretKeyOrNull failed to retrieve secret key")
            null
        } catch (uke: UnrecoverableKeyException) {
            // key could not be recovered
            Timber.w(uke, "getSecretKeyOrNull failed to retrieve secret key")
            null
        }

    /**
     * Initialize a [Cipher] and return a boolean indicating whether it is valid.
     */
    private fun Cipher.initializeCipher(
        userId: String,
        secretKey: SecretKey,
    ): Boolean =
        try {
            authDiskSource
                .getUserBiometricInitVector(userId = userId)
                ?.let { init(Cipher.DECRYPT_MODE, secretKey, IvParameterSpec(it)) }
                ?: init(Cipher.ENCRYPT_MODE, secretKey)
            true
        } catch (kpie: KeyPermanentlyInvalidatedException) {
            // Biometric has changed
            Timber.w(kpie, "initializeCipher failed to initialize cipher")
            destroyBiometrics(userId = userId)
            false
        } catch (uke: UnrecoverableKeyException) {
            // Biometric was disabled and re-enabled
            Timber.w(uke, "initializeCipher failed to initialize cipher")
            destroyBiometrics(userId = userId)
            false
        } catch (ike: InvalidKeyException) {
            // User has no key
            Timber.w(ike, "initializeCipher failed to initialize cipher")
            destroyBiometrics(userId = userId)
            false
        }

    /**
     * Validates the keystore key and decrypts it, if decryption is successful `true` is returned,
     * `false` otherwise.
     */
    private fun isSystemBiometricIntegrityValid(userId: String): Boolean {
        // Attempt to get the user scoped key. If that fails, we check to see if a legacy key
        // is available.
        val cipher = getOrCreateCipher(userId = userId)
        val secretKey = getSecretKeyOrNull(userId = userId) ?: getSecretKeyOrNull(userId = null)
        return if (cipher != null && secretKey != null) {
            cipher.initializeCipher(userId = userId, secretKey = secretKey)
        } else {
            false
        }
    }

    /**
     * Creates the initial values to be used for biometrics, including the key from which the
     * master [Cipher] will be generated.
     */
    private fun createIntegrityValues(userId: String) {
        val systemBiometricIntegritySource = settingsDiskSource
            .systemBiometricIntegritySource
            ?: UUID.randomUUID().toString()
        settingsDiskSource.systemBiometricIntegritySource = systemBiometricIntegritySource
        settingsDiskSource.storeAccountBiometricIntegrityValidity(
            userId = userId,
            systemBioIntegrityState = systemBiometricIntegritySource,
            value = true,
        )
    }

    private fun recreateCipherOrNull(userId: String): Cipher? {
        clearBiometrics(userId = userId)
        return createCipherOrNull(userId = userId)
    }

    private fun destroyBiometrics(userId: String) {
        clearBiometrics(userId = userId)
        settingsDiskSource.systemBiometricIntegritySource = null
    }
}

private const val ENCRYPTION_KEYSTORE_NAME: String = "AndroidKeyStore"
private const val CIPHER_TRANSFORMATION =
    KeyProperties.KEY_ALGORITHM_AES + "/" +
        KeyProperties.BLOCK_MODE_CBC + "/" +
        KeyProperties.ENCRYPTION_PADDING_PKCS7
