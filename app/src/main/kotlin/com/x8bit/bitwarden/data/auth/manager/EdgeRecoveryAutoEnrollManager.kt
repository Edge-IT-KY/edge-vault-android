package com.x8bit.bitwarden.data.auth.manager

/**
 * Edge IT Vault: automatic account recovery enrollment.
 *
 * When an organization turns on the "Account recovery administration" policy with automatic
 * enrollment, the server only enrolls people who join after that. This manager enrolls members
 * who joined earlier, right after they type their master password (sign-in or unlock), the same
 * way the Edge IT Vault browser extension does (extension 0.11.0).
 */
interface EdgeRecoveryAutoEnrollManager {

    /**
     * Enrolls [userId] in account recovery in every organization that has automatic enrollment
     * on and where the user is a confirmed member who is not enrolled yet. Runs in the
     * background, never throws, and sends nothing when there is nothing to enroll. Call it only
     * right after the user typed their [masterPassword] and the vault is unlocked.
     */
    fun enrollAfterPasswordEntry(userId: String, masterPassword: String)
}
