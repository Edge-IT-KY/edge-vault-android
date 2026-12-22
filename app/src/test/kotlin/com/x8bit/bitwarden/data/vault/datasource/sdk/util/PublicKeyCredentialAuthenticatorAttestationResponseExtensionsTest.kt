package com.x8bit.bitwarden.data.vault.datasource.sdk.util

import android.util.Base64
import com.bitwarden.fido.AuthenticatorAttestationResponse
import com.bitwarden.fido.ClientExtensionResults
import com.bitwarden.fido.CredPropsResult
import com.bitwarden.fido.PublicKeyCredentialAuthenticatorAttestationResponse
import com.bitwarden.fido.SelectedCredential
import com.x8bit.bitwarden.data.vault.datasource.sdk.model.createMockCipherView
import com.x8bit.bitwarden.data.vault.datasource.sdk.model.createMockFido2CredentialView
import io.mockk.every
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class PublicKeyCredentialAuthenticatorAttestationResponseExtensionsTest {

    @BeforeEach
    fun setUp() {
        mockkStatic(Base64::class)
        every { Base64.encodeToString(any(), any()) } returns ""
    }

    @AfterEach
    fun tearDown() {
        unmockkStatic(Base64::class)
    }

    @Test
    fun `authenticatorAttachment should be null when SDK value is null`() {
        val mockSdkResponse = createMockSdkAttestationResponse(number = 1)
        val result = mockSdkResponse.toAndroidAttestationResponse(callingPackageName = "")
        assertNull(result.authenticatorAttachment)
    }

    @Test
    fun `authenticatorAttachment should be populated when SDK value is non-null`() {
        val mockSdkResponse = createMockSdkAttestationResponse(
            number = 1,
            authenticatorAttachment = "mockAuthenticatorAttachment",
        )
        val result = mockSdkResponse.toAndroidAttestationResponse(callingPackageName = "")
        assertNotNull(result.authenticatorAttachment)
    }

    @Test
    fun `clientExtensionResults should be populated when SDK value is null`() {
        val mockSdkResponse = createMockSdkAttestationResponse(number = 1)
        val result = mockSdkResponse.toAndroidAttestationResponse(callingPackageName = "")
        assertNotNull(result.clientExtensionResults)
    }

    @Test
    fun `residentKey should be populated when SDK value is non-null`() {
        val mockSdkResponse = createMockSdkAttestationResponse(
            number = 1,
            credProps = CredPropsResult(
                rk = true,
            ),
        )
        val result = mockSdkResponse.toAndroidAttestationResponse(callingPackageName = "")
        assert(result.clientExtensionResults.credentialProperties?.residentKey ?: false)
    }

    @Suppress("MaxLineLength")
    @Test
    fun `toAndroidAttestationResponse should build specific response when package name is Binance`() {
        val binancePackageName = "com.binance.dev"
        val mockSdkResponse = createMockSdkAttestationResponse(number = 1)

        val result = mockSdkResponse.toAndroidAttestationResponse(callingPackageName = binancePackageName)

        assertNull(result.response.transports)
        assertNotNull(result.response.publicKey)
        assertNotNull(result.response.publicKeyAlgorithm)
        assertNotNull(result.response.authenticatorData)
        assertNotNull(result.response.clientDataJson)
        assertNotNull(result.response.attestationObject)
    }

    @Suppress("MaxLineLength")
    @Test
    fun `toAndroidAttestationResponse should build full response for any package name other than Binance`() {
        val otherPackageName = "com.any.app"
        val mockSdkResponse = createMockSdkAttestationResponse(number = 1)

        val result = mockSdkResponse.toAndroidAttestationResponse(callingPackageName = otherPackageName)

        assertNotNull(result.response.transports)
        assertNotNull(result.response.publicKey)
        assertNotNull(result.response.publicKeyAlgorithm)
        assertNotNull(result.response.authenticatorData)
        assertNotNull(result.response.clientDataJson)
        assertNotNull(result.response.attestationObject)
    }

    @Test
    fun `a new passkey should carry the Edge IT Vault provider ID instead of the SDK one`() {
        every { Base64.encodeToString(any(), any()) } answers { firstArg<ByteArray>().toHexString() }
        val authData = createAuthData(aaguid = SDK_AAGUID)
        val mockSdkResponse = createMockSdkAttestationResponse(
            number = 1,
            authenticatorData = authData.hexToByteArray(),
            attestationObject = "$UNSIGNED_PREFIX$authData".hexToByteArray(),
        )

        val result = mockSdkResponse.toAndroidAttestationResponse(callingPackageName = "")

        val expectedAuthData = createAuthData(aaguid = "07ede72639a847088f6a35631c3c697d")
        assertEquals(expectedAuthData, result.response.authenticatorData)
        assertEquals("$UNSIGNED_PREFIX$expectedAuthData", result.response.attestationObject)
    }

    @Test
    fun `a response that is not laid out as expected should be passed on unchanged`() {
        every { Base64.encodeToString(any(), any()) } answers { firstArg<ByteArray>().toHexString() }
        val authData = createAuthData(aaguid = SDK_AAGUID)
        val otherAuthData = createAuthData(aaguid = "00".repeat(16))
        listOf(
            // Another provider ID.
            otherAuthData to "$UNSIGNED_PREFIX$otherAuthData",
            // A signed attestation ("fmt" is "fido").
            authData to "${UNSIGNED_PREFIX.replace("6e6f6e65", "6669646f")}$authData",
            // The two copies of the authenticator data differ.
            authData to "$UNSIGNED_PREFIX$otherAuthData",
            // Too short to hold a provider ID.
            "00" to "${UNSIGNED_PREFIX}00",
        )
            .forEach { (authenticatorData, attestationObject) ->
                val result = createMockSdkAttestationResponse(
                    number = 1,
                    authenticatorData = authenticatorData.hexToByteArray(),
                    attestationObject = attestationObject.hexToByteArray(),
                )
                    .toAndroidAttestationResponse(callingPackageName = "")

                assertEquals(authenticatorData, result.response.authenticatorData)
                assertEquals(attestationObject, result.response.attestationObject)
            }
    }
}

private const val SDK_AAGUID = "d548826e79b4db40a3d811116f7e8349"

/**
 * CBOR: {"fmt": "none", "attStmt": {}, "authData": <148 bytes>}, up to where the bytes start.
 */
private const val UNSIGNED_PREFIX = "a363666d74646e6f6e656761747453746d74a06861757468446174615894"

/**
 * Hex authenticator data: RP ID hash, flags, counter, AAGUID and 95 bytes of credential data.
 */
private fun createAuthData(aaguid: String): String =
    "${"11".repeat(32)}5d00000000$aaguid${"22".repeat(95)}"

private fun createMockSdkAttestationResponse(
    number: Int,
    authenticatorAttachment: String? = null,
    credProps: CredPropsResult? = null,
    authenticatorData: ByteArray = byteArrayOf(0),
    attestationObject: ByteArray = byteArrayOf(0),
) = PublicKeyCredentialAuthenticatorAttestationResponse(
    id = "mockId-$number",
    rawId = byteArrayOf(0),
    ty = "mockTy-$number",
    authenticatorAttachment = authenticatorAttachment,
    clientExtensionResults = ClientExtensionResults(credProps),
    response = AuthenticatorAttestationResponse(
        clientDataJson = byteArrayOf(0),
        authenticatorData = authenticatorData,
        publicKey = byteArrayOf(0),
        publicKeyAlgorithm = Long.MIN_VALUE,
        attestationObject = attestationObject,
        transports = listOf("internal"),
    ),
    selectedCredential = SelectedCredential(
        cipher = createMockCipherView(number = 1),
        credential = createMockFido2CredentialView(number = 1),
    ),
)
