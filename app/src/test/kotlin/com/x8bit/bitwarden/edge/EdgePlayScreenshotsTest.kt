package com.x8bit.bitwarden.edge

import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.result.ActivityResultLauncher
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import com.bitwarden.core.data.repository.util.bufferedMutableSharedFlow
import com.bitwarden.data.repository.model.Environment
import com.bitwarden.data.repository.util.baseIconUrl
import com.bitwarden.ui.platform.components.account.model.AccountSummary
import com.bitwarden.ui.platform.manager.IntentManager
import com.bitwarden.ui.platform.resource.BitwardenString
import com.bitwarden.ui.util.asText
import com.x8bit.bitwarden.data.auth.repository.model.VaultUnlockType
import com.x8bit.bitwarden.data.platform.manager.util.AppResumeStateManager
import com.x8bit.bitwarden.ui.auth.feature.enterprisesignon.EnterpriseSignOnEvent
import com.x8bit.bitwarden.ui.auth.feature.enterprisesignon.EnterpriseSignOnScreen
import com.x8bit.bitwarden.ui.auth.feature.enterprisesignon.EnterpriseSignOnState
import com.x8bit.bitwarden.ui.auth.feature.enterprisesignon.EnterpriseSignOnViewModel
import com.x8bit.bitwarden.ui.auth.feature.landing.LandingEvent
import com.x8bit.bitwarden.ui.auth.feature.landing.LandingScreen
import com.x8bit.bitwarden.ui.auth.feature.landing.LandingState
import com.x8bit.bitwarden.ui.auth.feature.landing.LandingViewModel
import com.x8bit.bitwarden.ui.auth.feature.vaultunlock.VaultUnlockEvent
import com.x8bit.bitwarden.ui.auth.feature.vaultunlock.VaultUnlockScreen
import com.x8bit.bitwarden.ui.auth.feature.vaultunlock.VaultUnlockState
import com.x8bit.bitwarden.ui.auth.feature.vaultunlock.VaultUnlockViewModel
import com.x8bit.bitwarden.ui.platform.base.BitwardenComposeTest
import com.x8bit.bitwarden.ui.platform.manager.biometrics.BiometricsManager
import com.x8bit.bitwarden.ui.platform.manager.review.AppReviewManager
import com.x8bit.bitwarden.ui.platform.model.AuthTabLaunchers
import com.x8bit.bitwarden.ui.platform.model.FeatureFlagsState
import com.x8bit.bitwarden.ui.tools.feature.generator.GeneratorEvent
import com.x8bit.bitwarden.ui.tools.feature.generator.GeneratorScreen
import com.x8bit.bitwarden.ui.tools.feature.generator.GeneratorState
import com.x8bit.bitwarden.ui.tools.feature.generator.GeneratorViewModel
import com.x8bit.bitwarden.ui.vault.feature.vault.VaultEvent
import com.x8bit.bitwarden.ui.vault.feature.vault.VaultScreen
import com.x8bit.bitwarden.ui.vault.feature.vault.VaultState
import com.x8bit.bitwarden.ui.vault.feature.vault.VaultViewModel
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import java.io.File
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Edge IT: renders real app screens with sample data and saves them as PNG files for the
 * Google Play store listing. Runs only when EDGE_SCREENSHOTS=1 (see edge-screenshots.yml).
 * Output: app/build/edge-screenshots/.
 */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp-xxxhdpi")
class EdgePlayScreenshotsTest : BitwardenComposeTest() {

    private val outDir = File("build/edge-screenshots")

    @Before
    fun onlyWhenAsked() {
        assumeTrue(System.getenv("EDGE_SCREENSHOTS") == "1")
        outDir.mkdirs()
    }

    private fun save(name: String) {
        composeTestRule.waitForIdle()
        val bitmap = composeTestRule.onRoot().captureToImage().asAndroidBitmap()
        File(outDir, "$name.png").outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test
    fun `1 vault`() {
        val state = MutableStateFlow(VAULT_STATE)
        val viewModel = mockk<VaultViewModel>(relaxed = true) {
            every { eventFlow } returns bufferedMutableSharedFlow<VaultEvent>()
            every { stateFlow } returns state
        }
        val appReviewManager: AppReviewManager = mockk {
            every { promptForReview() } just runs
        }
        setContent(
            intentManager = mockk<IntentManager>(relaxed = true),
            appReviewManager = appReviewManager,
            featureFlagsState = FeatureFlagsState(isVfo1FoundationEnabled = true),
        ) {
            VaultScreen(
                viewModel = viewModel,
                onNavigateToVaultAddItemScreen = {},
                onNavigateToVaultItemScreen = {},
                onNavigateToVaultEditItemScreen = {},
                onNavigateToVaultItemListingScreen = {},
                onDimBottomNavBarRequest = {},
                onNavigateToVerificationCodeScreen = {},
                onNavigateToSearchVault = {},
                onNavigateToImportLogins = {},
                onNavigateToAddFolderScreen = {},
                onNavigateToAboutScreen = {},
                onNavigateToAutofillScreen = {},
                onNavigateToPlan = {},
            )
        }
        save("1-vault")
    }

    @Test
    fun `2 generator`() {
        val state = MutableStateFlow(
            GeneratorState(
                generatedText = "vT7#qLm2!xRp9@Kd",
                selectedType = GeneratorState.MainType.Password(),
                currentEmailAddress = "you@yourcompany.com",
                shouldShowCoachMarkTour = false,
            ),
        )
        val viewModel = mockk<GeneratorViewModel>(relaxed = true) {
            every { eventFlow } returns bufferedMutableSharedFlow<GeneratorEvent>()
            every { stateFlow } returns state
        }
        val intentManager: IntentManager = mockk {
            every { launchUri(any()) } just runs
        }
        setContent(
            intentManager = intentManager,
            appResumeStateManager = mockk<AppResumeStateManager>(relaxed = true),
        ) {
            GeneratorScreen(
                viewModel = viewModel,
                navigateToVaultAddItem = {},
                onNavigateToPasswordHistory = {},
                onNavigateBack = {},
                onDimNavBarRequest = {},
            )
        }
        save("2-generator")
    }

    @Test
    fun `3 sign in`() {
        val state = MutableStateFlow(
            LandingState(
                emailInput = "you@yourcompany.com",
                isContinueButtonEnabled = true,
                isRememberEmailEnabled = true,
                selectedEnvironmentType = Environment.Type.SELF_HOSTED,
                selectedEnvironmentLabel = "vault.edgeitky.com",
                isSelectedEnvironmentFedRamp = false,
                dialog = null,
                accountSummaries = persistentListOf(),
                isFedRampEnabled = false,
                disableCreateAccount = true,
            ),
        )
        val viewModel = mockk<LandingViewModel>(relaxed = true) {
            every { eventFlow } returns bufferedMutableSharedFlow<LandingEvent>()
            every { stateFlow } returns state
        }
        setContent {
            LandingScreen(
                onNavigateToLogin = {},
                onNavigateToEnterpriseSignOn = {},
                onNavigateToEnvironment = {},
                onNavigateToStartRegistration = {},
                onNavigateToPreAuthSettings = {},
                viewModel = viewModel,
            )
        }
        save("3-sign-in")
    }

    @Test
    fun `review sso continue`() {
        val state = MutableStateFlow(
            EnterpriseSignOnState(
                dialogState = null,
                orgIdentifierInput = "edge-it-vault",
                emailAddress = "you@yourcompany.com",
            ),
        )
        val viewModel = mockk<EnterpriseSignOnViewModel>(relaxed = true) {
            every { eventFlow } returns bufferedMutableSharedFlow<EnterpriseSignOnEvent>()
            every { stateFlow } returns state
        }
        setContent(
            authTabLaunchers = AuthTabLaunchers(
                duo = mockk(),
                sso = mockk<ActivityResultLauncher<Intent>>(),
                webAuthn = mockk(),
                cookie = mockk(),
                premiumCheckout = mockk(),
                stripePortal = mockk(),
            ),
            intentManager = mockk<IntentManager>(relaxed = true),
        ) {
            EnterpriseSignOnScreen(
                onNavigateBack = {},
                onNavigateToSetPassword = {},
                onNavigateToTwoFactorLogin = { _, _ -> },
                viewModel = viewModel,
            )
        }
        save("review-sso-continue")
    }

    @Test
    fun `review unlock`() {
        val state = MutableStateFlow(
            VaultUnlockState(
                accountSummaries = persistentListOf(),
                avatarColorString = "#1565c0",
                dialog = null,
                email = "you@yourcompany.com",
                environmentUrl = "vault.edgeitky.com",
                hideInput = false,
                initials = "EI",
                input = "",
                isBiometricsValid = false,
                isBiometricEnabled = false,
                showAccountMenu = false,
                showBiometricInvalidatedMessage = false,
                userId = "edge",
                vaultUnlockType = VaultUnlockType.MASTER_PASSWORD,
                hasMasterPassword = true,
                isFromLockFlow = false,
            ),
        )
        val viewModel = mockk<VaultUnlockViewModel>(relaxed = true) {
            every { eventFlow } returns bufferedMutableSharedFlow<VaultUnlockEvent>()
            every { stateFlow } returns state
        }
        val biometricsManager: BiometricsManager = mockk(relaxed = true) {
            every { isBiometricsSupported } returns false
        }
        setContent(biometricsManager = biometricsManager) {
            VaultUnlockScreen(viewModel = viewModel)
        }
        save("review-unlock")
    }
}

private fun login(id: String, name: String, user: String) = VaultState.ViewState.VaultItem.Login(
    id = id,
    name = name.asText(),
    username = user.asText(),
    overflowOptions = persistentListOf(),
    shouldShowMasterPasswordReprompt = false,
    hasDecryptionError = false,
)

private val VAULT_STATE: VaultState = VaultState(
    appBarTitle = BitwardenString.my_vault.asText(),
    avatarColorString = "#1565c0",
    initials = "EI",
    accountSummaries = persistentListOf(
        AccountSummary(
            userId = "edge",
            name = "Edge IT",
            email = "you@yourcompany.com",
            avatarColorHex = "#1565c0",
            environmentLabel = "vault.edgeitky.com",
            isActive = true,
            isLoggedIn = true,
            isVaultUnlocked = true,
        ),
    ),
    viewState = VaultState.ViewState.Content(
        loginItemsCount = 24,
        cardItemsCount = 2,
        identityItemsCount = 1,
        secureNoteItemsCount = 5,
        favoriteItems = listOf(
            login("1", "Microsoft 365", "you@yourcompany.com"),
            login("2", "QuickBooks Online", "accounting@yourcompany.com"),
            login("3", "Bank portal", "yourcompany-admin"),
        ),
        folderItems = listOf(
            VaultState.ViewState.FolderItem(id = "f1", name = "Business".asText(), itemCount = 12),
            VaultState.ViewState.FolderItem(id = "f2", name = "Vendors".asText(), itemCount = 7),
            VaultState.ViewState.FolderItem(id = null, name = "No folder".asText(), itemCount = 5),
        ),
        noFolderItems = emptyList(),
        collectionItems = emptyList(),
        trashItemsCount = 0,
        totpItemsCount = 3,
        itemTypesCount = 4,
        sshKeyItemsCount = 0,
        bankAccountItemsCount = 0,
        licenseItemsCount = 0,
        passportItemsCount = 0,
        archivedItemsCount = 0,
        archiveSubText = null,
        archiveEndIcon = null,
        showCardGroup = true,
        showBankAccountGroup = false,
        showLicenseGroup = false,
        showPassportGroup = false,
    ),
    isPremium = true,
    isPullToRefreshSettingEnabled = false,
    baseIconUrl = Environment.Prod.Us.baseIconUrl,
    isIconLoadingDisabled = true,
    hasMasterPassword = true,
    isRefreshing = false,
    showImportActionCard = false,
    flightRecorderSnackBar = null,
    cipherDecryptionFailureIds = persistentListOf(),
    hasShownDecryptionFailureAlert = false,
    restrictItemTypesPolicyOrgIds = emptyList(),
    isIntroducingArchiveActionCardDismissed = true,
    validTotpIds = persistentSetOf(),
    policyBanner = null,
)
