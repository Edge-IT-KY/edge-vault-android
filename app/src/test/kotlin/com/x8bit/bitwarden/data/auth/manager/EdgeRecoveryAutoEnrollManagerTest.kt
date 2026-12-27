package com.x8bit.bitwarden.data.auth.manager

import com.bitwarden.core.data.manager.dispatcher.FakeDispatcherManager
import com.bitwarden.core.data.util.asFailure
import com.bitwarden.core.data.util.asSuccess
import com.bitwarden.crypto.HashPurpose
import com.bitwarden.network.model.OrganizationKeysResponseJson
import com.bitwarden.network.model.OrganizationStatusType
import com.bitwarden.network.model.PolicyTypeJson
import com.bitwarden.network.model.createMockMasterPasswordUnlock
import com.bitwarden.network.model.createMockOrganizationNetwork
import com.bitwarden.network.model.createMockPolicy
import com.bitwarden.network.model.createMockProfile
import com.bitwarden.network.model.createMockSyncResponse
import com.bitwarden.network.service.OrganizationService
import com.bitwarden.network.service.SyncService
import com.x8bit.bitwarden.data.auth.datasource.disk.AuthDiskSource
import com.x8bit.bitwarden.data.auth.datasource.sdk.AuthSdkSource
import com.x8bit.bitwarden.data.vault.datasource.sdk.VaultSdkSource
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class EdgeRecoveryAutoEnrollManagerTest {

    private val authDiskSource: AuthDiskSource = mockk {
        every {
            userState?.accounts?.get(USER_ID)?.profile?.userDecryptionOptions?.masterPasswordUnlock
        } returns createMockMasterPasswordUnlock(number = 1)
    }
    private val authSdkSource: AuthSdkSource = mockk {
        coEvery {
            hashPassword(
                salt = any(),
                password = PASSWORD,
                kdf = any(),
                purpose = HashPurpose.SERVER_AUTHORIZATION,
            )
        } returns PASSWORD_HASH.asSuccess()
    }
    private val vaultSdkSource: VaultSdkSource = mockk {
        coEvery {
            getResetPasswordKey(orgPublicKey = ORG_PUBLIC_KEY, userId = USER_ID)
        } returns RESET_KEY.asSuccess()
    }
    private val organizationService: OrganizationService = mockk {
        coEvery { getOrganizationKeys(organizationId = any()) } returns
            OrganizationKeysResponseJson(privateKey = null, publicKey = ORG_PUBLIC_KEY).asSuccess()
        coEvery {
            organizationResetPasswordEnroll(
                organizationId = any(),
                userId = USER_ID,
                passwordHash = PASSWORD_HASH,
                resetPasswordKey = RESET_KEY,
            )
        } returns Unit.asSuccess()
    }
    private val syncService: SyncService = mockk()

    private val manager = EdgeRecoveryAutoEnrollManagerImpl(
        authDiskSource = authDiskSource,
        authSdkSource = authSdkSource,
        vaultSdkSource = vaultSdkSource,
        organizationServiceForUser = { userId ->
            organizationService.takeIf { userId == USER_ID }
        },
        syncService = syncService,
        dispatcherManager = FakeDispatcherManager(),
    )

    @Test
    fun `enroll should enroll only confirmed, unenrolled members of auto-enroll organizations`() =
        runTest {
            coEvery { syncService.sync() } returns syncWith(
                organizations = listOf(
                    org(id = "auto"),
                    org(id = "already", resetPasswordEnrolled = true),
                    org(id = "invited", status = OrganizationStatusType.INVITED),
                    org(id = "manual"),
                ),
                policies = listOf(
                    autoEnrollPolicy(orgId = "auto"),
                    autoEnrollPolicy(orgId = "already"),
                    autoEnrollPolicy(orgId = "invited"),
                    autoEnrollPolicy(orgId = "manual", autoEnroll = false),
                ),
            ).asSuccess()

            val enrolled = manager.enroll(userId = USER_ID, masterPassword = PASSWORD)

            assertEquals(listOf("auto"), enrolled)
            coVerify(exactly = 1) {
                organizationService.organizationResetPasswordEnroll(
                    organizationId = "auto",
                    userId = USER_ID,
                    passwordHash = PASSWORD_HASH,
                    resetPasswordKey = RESET_KEY,
                )
            }
        }

    @Test
    fun `enroll should send nothing when no organization needs enrollment`() = runTest {
        coEvery { syncService.sync() } returns syncWith(
            organizations = listOf(org(id = "manual")),
            policies = listOf(autoEnrollPolicy(orgId = "manual", autoEnroll = false)),
        ).asSuccess()

        val enrolled = manager.enroll(userId = USER_ID, masterPassword = PASSWORD)

        assertTrue(enrolled.isEmpty())
        coVerify(exactly = 0) { organizationService.getOrganizationKeys(any()) }
    }

    @Test
    fun `enroll should send nothing when the synced profile is another user`() = runTest {
        coEvery { syncService.sync() } returns syncWith(
            organizations = listOf(org(id = "auto")),
            policies = listOf(autoEnrollPolicy(orgId = "auto")),
            profileId = "user-2",
        ).asSuccess()

        assertTrue(manager.enroll(userId = USER_ID, masterPassword = PASSWORD).isEmpty())
        coVerify(exactly = 0) { organizationService.getOrganizationKeys(any()) }
    }

    @Test
    fun `enroll should not throw when sync fails`() = runTest {
        coEvery { syncService.sync() } returns Throwable("offline").asFailure()

        assertTrue(manager.enroll(userId = USER_ID, masterPassword = PASSWORD).isEmpty())
    }

    @Test
    fun `enroll should keep going when one organization fails`() = runTest {
        coEvery { syncService.sync() } returns syncWith(
            organizations = listOf(org(id = "bad"), org(id = "good")),
            policies = listOf(autoEnrollPolicy(orgId = "bad"), autoEnrollPolicy(orgId = "good")),
        ).asSuccess()
        coEvery { organizationService.getOrganizationKeys(organizationId = "bad") } returns
            Throwable("no keys").asFailure()

        assertEquals(
            listOf("good"),
            manager.enroll(userId = USER_ID, masterPassword = PASSWORD),
        )
    }

    @Test
    fun `isAutoEnrollPolicy should need an enabled reset password policy with auto enroll`() {
        assertTrue(autoEnrollPolicy(orgId = "a").isAutoEnrollPolicy())
        assertFalse(autoEnrollPolicy(orgId = "a", autoEnroll = false).isAutoEnrollPolicy())
        assertFalse(autoEnrollPolicy(orgId = "a", enabled = false).isAutoEnrollPolicy())
        assertFalse(
            createMockPolicy(
                organizationId = "a",
                type = PolicyTypeJson.MASTER_PASSWORD,
                isEnabled = true,
                data = buildJsonObject { put("autoEnrollEnabled", JsonPrimitive(true)) },
            ).isAutoEnrollPolicy(),
        )
    }

    private fun org(
        id: String,
        status: OrganizationStatusType = OrganizationStatusType.CONFIRMED,
        resetPasswordEnrolled: Boolean = false,
    ) = createMockOrganizationNetwork(
        number = 1,
        id = id,
        status = status,
        resetPasswordEnrolled = resetPasswordEnrolled,
    )

    private fun autoEnrollPolicy(
        orgId: String,
        autoEnroll: Boolean = true,
        enabled: Boolean = true,
    ) = createMockPolicy(
        organizationId = orgId,
        type = PolicyTypeJson.RESET_PASSWORD,
        isEnabled = enabled,
        data = buildJsonObject { put("autoEnrollEnabled", JsonPrimitive(autoEnroll)) },
    )

    private fun syncWith(
        organizations: List<com.bitwarden.network.model.SyncResponseJson.Profile.Organization>,
        policies: List<com.bitwarden.network.model.SyncResponseJson.Policy>,
        profileId: String = USER_ID,
    ) = createMockSyncResponse(
        number = 1,
        profile = createMockProfile(number = 1, organizations = organizations)
            .copy(id = profileId),
        policies = policies,
    )

    private companion object {
        const val USER_ID = "user-1"
        const val PASSWORD = "master-password"
        const val PASSWORD_HASH = "password-hash"
        const val ORG_PUBLIC_KEY = "org-public-key"
        const val RESET_KEY = "reset-key"
    }
}
