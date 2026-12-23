package com.x8bit.bitwarden.data.vault.datasource.sdk.util

import android.util.Base64
import com.bitwarden.fido.AuthenticatorAttestationResponse
import com.bitwarden.fido.PublicKeyCredentialAuthenticatorAttestationResponse
import com.x8bit.bitwarden.data.credentials.model.Fido2AttestationResponse

private const val BINANCE_PACKAGE_NAME = "com.binance.dev"

/**
 * The provider ID (AAGUID) compiled into the SDK, d548826e-79b4-db40-a3d8-11116f7e8349.
 */
private val SDK_AAGUID: ByteArray = "d548826e79b4db40a3d811116f7e8349".hexToByteArray()

/**
 * Edge IT Vault's own provider ID (AAGUID), 07ede726-39a8-4708-8f6a-35631c3c697d. Sites name a new
 * passkey by it. Never change it: every Edge IT Vault app and the FIDO listing use this value.
 */
private val EDGE_AAGUID: ByteArray = "07ede72639a847088f6a35631c3c697d".hexToByteArray()

/**
 * Where the AAGUID starts in the authenticator data: after the RP ID hash (32 bytes), the flags (1)
 * and the signature counter (4).
 */
private const val AAGUID_OFFSET = 37

/**
 * How an attestation object without a signature starts: a CBOR map of 3 with "fmt": "none" and an
 * empty "attStmt", followed by the "authData" key.
 */
private val UNSIGNED_ATTESTATION_PREFIX: ByteArray =
    "a363666d74646e6f6e656761747453746d74a0686175746844617461".hexToByteArray()

/**
 * Converts the SDK attestation response to a [Fido2AttestationResponse] that can be serialized into
 * the expected system JSON.
 */
fun PublicKeyCredentialAuthenticatorAttestationResponse.toAndroidAttestationResponse(
    callingPackageName: String?,
): Fido2AttestationResponse {
    val (authenticatorData, attestationObject) = response.withEdgeAaguid()
    val registrationResponse = Fido2AttestationResponse.RegistrationResponse(
        clientDataJson = response.clientDataJson.base64EncodeForFido2Response(),
        attestationObject = attestationObject.base64EncodeForFido2Response(),
        transports = response.transports.takeUnless {
            // Setting transports as null, otherwise Binance labels the passkey broken
            // PM-26734 remove this flow if not necessary anymore
            callingPackageName == BINANCE_PACKAGE_NAME
        },
        publicKeyAlgorithm = response.publicKeyAlgorithm,
        publicKey = response.publicKey?.base64EncodeForFido2Response(),
        authenticatorData = authenticatorData.base64EncodeForFido2Response(),
    )

    return Fido2AttestationResponse(
        id = id,
        type = ty,
        rawId = rawId.base64EncodeForFido2Response(),
        response = registrationResponse,
        clientExtensionResults = clientExtensionResults
            .credProps
            ?.rk
            ?.let { residentKey ->
                Fido2AttestationResponse.ClientExtensionResults(
                    credentialProperties = Fido2AttestationResponse
                        .ClientExtensionResults
                        .CredentialProperties(residentKey = residentKey),
                )
            } ?: Fido2AttestationResponse.ClientExtensionResults(),
        authenticatorAttachment = authenticatorAttachment,
    )
}

/**
 * Returns the authenticator data and the attestation object with the SDK's AAGUID replaced by Edge
 * IT Vault's. The SDK does not sign either one ("none" attestation), so the swap is safe. If
 * anything is not laid out as expected, both are returned unchanged so the passkey still works.
 */
private fun AuthenticatorAttestationResponse.withEdgeAaguid(): Pair<ByteArray, ByteArray> {
    val authDataStart = attestationObject.size - authenticatorData.size
    val isExpectedLayout = authenticatorData.hasSdkAaguidAt(AAGUID_OFFSET) &&
        authDataStart > UNSIGNED_ATTESTATION_PREFIX.size &&
        attestationObject
            .copyOf(UNSIGNED_ATTESTATION_PREFIX.size)
            .contentEquals(UNSIGNED_ATTESTATION_PREFIX) &&
        attestationObject
            .copyOfRange(authDataStart, attestationObject.size)
            .contentEquals(authenticatorData)
    if (!isExpectedLayout) return authenticatorData to attestationObject
    return authenticatorData.copyOf().also {
        EDGE_AAGUID.copyInto(destination = it, destinationOffset = AAGUID_OFFSET)
    } to attestationObject.copyOf().also {
        EDGE_AAGUID.copyInto(destination = it, destinationOffset = authDataStart + AAGUID_OFFSET)
    }
}

private fun ByteArray.hasSdkAaguidAt(offset: Int): Boolean =
    size >= offset + SDK_AAGUID.size &&
        copyOfRange(offset, offset + SDK_AAGUID.size).contentEquals(SDK_AAGUID)

/**
 * Attestation response fields of type [ByteArray] must be base 64 encoded in a url safe format
 * without newline or padding symbols according to the FIDO 2 spec.
 */
private fun ByteArray.base64EncodeForFido2Response(): String =
    Base64.encodeToString(
        this,
        Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING,
    )
