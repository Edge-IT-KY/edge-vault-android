package com.x8bit.bitwarden.data.auth.manager

import com.bitwarden.core.data.manager.dispatcher.DispatcherManager
import com.bitwarden.core.data.util.flatMap
import com.bitwarden.crypto.HashPurpose
import com.bitwarden.network.model.OrganizationStatusType
import com.bitwarden.network.model.PolicyTypeJson
import com.bitwarden.network.model.SyncResponseJson
import com.bitwarden.network.service.OrganizationService
import com.bitwarden.network.service.SyncService
import com.x8bit.bitwarden.data.auth.datasource.disk.AuthDiskSource
import com.x8bit.bitwarden.data.auth.datasource.sdk.AuthSdkSource
import com.x8bit.bitwarden.data.auth.datasource.sdk.util.toKdf
import com.x8bit.bitwarden.data.vault.datasource.sdk.VaultSdkSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonPrimitive
import timber.log.Timber
import java.util.concurrent.ConcurrentHashMap

/**
 * Default implementation of [EdgeRecoveryAutoEnrollManager].
 */
class EdgeRecoveryAutoEnrollManagerImpl(
    private val authDiskSource: AuthDiskSource,
    private val authSdkSource: AuthSdkSource,
    private val vaultSdkSource: VaultSdkSource,
    private val organizationServiceForUser: (userId: String) -> OrganizationService?,
    private val syncService: SyncService,
    dispatcherManager: DispatcherManager,
) : EdgeRecoveryAutoEnrollManager {

    private val ioScope = CoroutineScope(dispatcherManager.io)

    /** One run per user at a time; a second unlock while one runs is ignored. */
    private val running = ConcurrentHashMap.newKeySet<String>()

    override fun enrollAfterPasswordEntry(userId: String, masterPassword: String) {
        if (masterPassword.isEmpty() || !running.add(userId)) return
        ioScope.launch {
            try {
                enroll(userId = userId, masterPassword = masterPassword)
            } finally {
                running.remove(userId)
            }
        }
    }

    /**
     * Does the work of [enrollAfterPasswordEntry] and returns the ids of the organizations the
     * user was enrolled in. Never throws.
     */
    @Suppress("TooGenericExceptionCaught")
    internal suspend fun enroll(userId: String, masterPassword: String): List<String> {
        val enrolled = mutableListOf<String>()
        try {
            val sync = syncService
                .sync()
                .getOrElse {
                    Timber.w("EdgeRecoveryAutoEnroll: sync failed, skipped")
                    return enrolled
                }
            if (sync.profile.id != userId) return enrolled
            val orgIds = pendingOrganizationIds(sync)
            if (orgIds.isEmpty()) return enrolled

            val masterPasswordUnlock = authDiskSource
                .userState
                ?.accounts
                ?.get(userId)
                ?.profile
                ?.userDecryptionOptions
                ?.masterPasswordUnlock
                ?: return enrolled
            val passwordHash = authSdkSource
                .hashPassword(
                    salt = masterPasswordUnlock.salt,
                    password = masterPassword,
                    kdf = masterPasswordUnlock.kdf.toKdf(),
                    purpose = HashPurpose.SERVER_AUTHORIZATION,
                )
                .getOrElse { return enrolled }

            val organizationService = organizationServiceForUser(userId) ?: return enrolled
            for (orgId in orgIds) {
                organizationService
                    .getOrganizationKeys(organizationId = orgId)
                    .flatMap { keys ->
                        vaultSdkSource.getResetPasswordKey(
                            orgPublicKey = keys.publicKey,
                            userId = userId,
                        )
                    }
                    .flatMap { resetPasswordKey ->
                        organizationService.organizationResetPasswordEnroll(
                            organizationId = orgId,
                            userId = userId,
                            passwordHash = passwordHash,
                            resetPasswordKey = resetPasswordKey,
                        )
                    }
                    .onSuccess { enrolled.add(orgId) }
                    .onFailure { Timber.w("EdgeRecoveryAutoEnroll: could not enroll in $orgId") }
            }
        } catch (e: Exception) {
            // Never let enrollment get in the way of signing in or unlocking.
            Timber.w("EdgeRecoveryAutoEnroll: skipped (${e.javaClass.simpleName})")
        }
        return enrolled
    }

}

/**
 * Organization ids from [sync] where the user is a confirmed member, the "Account recovery
 * administration" policy is on with automatic enrollment, and the user is not enrolled yet.
 */
internal fun pendingOrganizationIds(sync: SyncResponseJson): List<String> {
    val autoEnrollOrgIds = sync
        .policies
        .orEmpty()
        .filter { it.isAutoEnrollPolicy() }
        .map { it.organizationId }
        .toSet()
    return sync
        .profile
        .organizations
        .orEmpty()
        .filter {
            it.id in autoEnrollOrgIds &&
                it.status == OrganizationStatusType.CONFIRMED &&
                !it.resetPasswordEnrolled
        }
        .map { it.id }
}

/** The "Account recovery administration" policy, turned on with automatic enrollment. */
internal fun SyncResponseJson.Policy.isAutoEnrollPolicy(): Boolean {
    if (type != PolicyTypeJson.RESET_PASSWORD || !isEnabled) return false
    val data = data ?: return false
    val value = data["autoEnrollEnabled"] ?: data["AutoEnrollEnabled"] ?: return false
    return runCatching { value.jsonPrimitive.booleanOrNull }.getOrNull() == true
}
