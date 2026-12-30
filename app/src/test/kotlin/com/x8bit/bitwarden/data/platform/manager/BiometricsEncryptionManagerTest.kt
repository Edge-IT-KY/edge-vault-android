package com.x8bit.bitwarden.data.platform.manager

import android.security.keystore.KeyGenParameterSpec
import com.x8bit.bitwarden.data.auth.datasource.disk.AuthDiskSource
import com.x8bit.bitwarden.data.platform.datasource.disk.SettingsDiskSource
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkConstructor
import io.mockk.mockkStatic
import io.mockk.runs
import io.mockk.unmockkConstructor
import io.mockk.unmockkStatic
import io.mockk.verify
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.security.InvalidKeyException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

class BiometricsEncryptionManagerTest {

    private val mockSecretKey = mockk<SecretKey>()
    private val mockCipher = mockk<Cipher>()
    private val mockKeyStore = mockk<KeyStore> {
        every { load(null) } just runs
        every { getKey(any(), null) } returns mockSecretKey
        every { deleteEntry(any()) } just runs
    }
    private val mockKeyGenerator = mockk<KeyGenerator> {
        every { init(any<KeyGenParameterSpec>()) } just runs
        every { generateKey() } returns mockSecretKey
    }
    private val mockAuthDiskSource = mockk<AuthDiskSource>(relaxUnitFun = true) {
        every { getUserBiometricInitVector(USER_ID) } returns null
    }
    private val mockSettingsDiskSource = mockk<SettingsDiskSource>(relaxUnitFun = true) {
        every { systemBiometricIntegritySource } returns "integrity"
        every { systemBiometricIntegritySource = any() } just runs
    }

    @BeforeEach
    fun setUp() {
        mockkStatic(KeyStore::class, KeyGenerator::class, Cipher::class)
        mockkConstructor(KeyGenParameterSpec.Builder::class)
        every { KeyStore.getInstance("AndroidKeyStore") } returns mockKeyStore
        every { KeyGenerator.getInstance("AES", "AndroidKeyStore") } returns mockKeyGenerator
        every { Cipher.getInstance("AES/CBC/PKCS7Padding") } returns mockCipher
        mockKeyGenParameterSpecBuilder()
    }

    @AfterEach
    fun tearDown() {
        unmockkStatic(KeyStore::class, KeyGenerator::class, Cipher::class)
        unmockkConstructor(KeyGenParameterSpec.Builder::class)
    }

    @Test
    fun `getOrCreateCipher should return the initialized cipher`() {
        every { mockCipher.init(Cipher.ENCRYPT_MODE, mockSecretKey) } just runs

        assertEquals(mockCipher, createManager().getOrCreateCipher(USER_ID))
    }

    @Test
    fun `getOrCreateCipher should return null and clear biometrics when the key is invalid`() {
        every {
            mockCipher.init(Cipher.ENCRYPT_MODE, mockSecretKey)
        } throws InvalidKeyException()

        assertNull(createManager().getOrCreateCipher(USER_ID))
        verify(exactly = 1) {
            mockAuthDiskSource.storeUserBiometricUnlockKey(USER_ID, null)
        }
    }

    @Test
    fun `createCipherOrNull should return null when the new key is invalid`() {
        every {
            mockCipher.init(Cipher.ENCRYPT_MODE, mockSecretKey)
        } throws InvalidKeyException()

        assertNull(createManager().createCipherOrNull(USER_ID))
    }

    private fun createManager() = BiometricsEncryptionManagerImpl(
        authDiskSource = mockAuthDiskSource,
        settingsDiskSource = mockSettingsDiskSource,
    )

    private fun mockKeyGenParameterSpecBuilder() {
        every {
            anyConstructed<KeyGenParameterSpec.Builder>().setBlockModes(any())
        } answers { self as KeyGenParameterSpec.Builder }
        every {
            anyConstructed<KeyGenParameterSpec.Builder>().setEncryptionPaddings(any())
        } answers { self as KeyGenParameterSpec.Builder }
        every {
            anyConstructed<KeyGenParameterSpec.Builder>().setUserAuthenticationRequired(any())
        } answers { self as KeyGenParameterSpec.Builder }
        every {
            anyConstructed<KeyGenParameterSpec.Builder>()
                .setInvalidatedByBiometricEnrollment(any())
        } answers { self as KeyGenParameterSpec.Builder }
        every { anyConstructed<KeyGenParameterSpec.Builder>().build() } returns mockk()
    }
}

private const val USER_ID: String = "userId"
