package com.x8bit.bitwarden.data.platform.manager

import android.security.keystore.KeyPermanentlyInvalidatedException
import com.x8bit.bitwarden.data.auth.datasource.disk.AuthDiskSource
import com.x8bit.bitwarden.data.platform.datasource.disk.SettingsDiskSource
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.runs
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
import javax.crypto.SecretKey

class BiometricsEncryptionManagerImplTest {

    private val secretKey: SecretKey = mockk()
    private val cipher: Cipher = mockk {
        every { init(Cipher.ENCRYPT_MODE, secretKey) } just runs
    }
    private val keyStore: KeyStore = mockk {
        every { load(null) } just runs
        every { getKey(any(), null) } returns secretKey
        every { deleteEntry(any()) } just runs
    }
    private val authDiskSource: AuthDiskSource = mockk(relaxUnitFun = true)
    private val settingsDiskSource: SettingsDiskSource = mockk(relaxUnitFun = true) {
        every { systemBiometricIntegritySource } returns null
    }

    @BeforeEach
    fun setUp() {
        mockkStatic(KeyStore::class, Cipher::class)
        every { KeyStore.getInstance("AndroidKeyStore") } returns keyStore
        every { Cipher.getInstance("AES/CBC/PKCS7Padding") } returns cipher
    }

    @AfterEach
    fun tearDown() {
        unmockkStatic(KeyStore::class, Cipher::class)
    }

    @Test
    fun `createCipherForUpdateOrNull should reuse the key and keep the stored data`() {
        val result = createManager().createCipherForUpdateOrNull(userId = USER_ID)

        assertEquals(cipher, result)
        verify(exactly = 1) {
            cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        }
        verify(exactly = 0) {
            keyStore.deleteEntry(any())
            authDiskSource.storeUserBiometricUnlockKey(userId = any(), biometricsKey = any())
            authDiskSource.storeUserBiometricInitVector(userId = any(), iv = any())
        }
    }

    @Test
    fun `createCipherForUpdateOrNull should clear the stored data when the key is unusable`() {
        every {
            cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        } throws InvalidKeyException()

        // A new key cannot be generated outside of a device, so there is no cipher to return.
        val result = createManager().createCipherForUpdateOrNull(userId = USER_ID)

        assertNull(result)
        verify {
            authDiskSource.storeUserBiometricUnlockKey(userId = USER_ID, biometricsKey = null)
            authDiskSource.storeUserBiometricInitVector(userId = USER_ID, iv = null)
        }
    }

    private fun createManager(): BiometricsEncryptionManagerImpl =
        BiometricsEncryptionManagerImpl(
            authDiskSource = authDiskSource,
            settingsDiskSource = settingsDiskSource,
        )
}

private const val USER_ID: String = "userId"
