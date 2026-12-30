package com.x8bit.bitwarden.data.platform.datasource.disk.legacy

import com.bitwarden.data.datasource.disk.base.FakeSharedPreferences
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class LegacySecureStorageMigratorTest {

    private val legacySecureStorage = mockk<LegacySecureStorage>()
    private val sharedPreferences = FakeSharedPreferences()
    private val migrator = LegacySecureStorageMigratorImpl(
        legacySecureStorage = legacySecureStorage,
        encryptedSharedPreferences = sharedPreferences,
    )

    @Test
    fun `migrateIfNecessary should move readable values and keep unreadable ones`() {
        every {
            legacySecureStorage.getRawKeys()
        } returns setOf(READABLE_KEY, UNREADABLE_KEY)
        every { legacySecureStorage.get(READABLE_KEY) } returns "value"
        every { legacySecureStorage.get(UNREADABLE_KEY) } returns null
        every { legacySecureStorage.remove(any()) } just runs

        migrator.migrateIfNecessary()

        assertEquals("value", sharedPreferences.getString(READABLE_KEY, null))
        verify(exactly = 1) { legacySecureStorage.remove(READABLE_KEY) }
        verify(exactly = 0) { legacySecureStorage.remove(UNREADABLE_KEY) }
    }
}

private const val READABLE_KEY: String = "bwSecureStorage:readable"
private const val UNREADABLE_KEY: String = "bwSecureStorage:unreadable"
