package com.x8bit.bitwarden.data.vault.datasource.disk.database

import android.database.sqlite.SQLiteDatabase
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import com.bitwarden.ui.platform.base.BaseRobolectricTest
import com.x8bit.bitwarden.data.vault.datasource.disk.convertor.InstantTypeConverter
import com.x8bit.bitwarden.data.vault.datasource.disk.entity.CipherEntity
import com.x8bit.bitwarden.data.vault.datasource.disk.entity.CollectionEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.robolectric.RuntimeEnvironment

class VaultDatabaseMigrationTest : BaseRobolectricTest() {
    private val context = RuntimeEnvironment.getApplication()
    private var database: VaultDatabase? = null

    @After
    fun tearDown() {
        database?.close()
        context.deleteDatabase(DATABASE_NAME)
    }

    @Test
    fun `items stored before the upgrade are kept and can be shared by two users`() = runBlocking {
        createVersion10Database()
        val db = openDatabase()

        db.cipherDao().insertCiphers(listOf(CIPHER.copy(userId = USER_2)))
        db.collectionDao().insertCollection(COLLECTION.copy(userId = USER_2))

        assertEquals(listOf(CIPHER), db.cipherDao().getAllCiphers(USER_1))
        assertEquals(
            listOf(CIPHER.copy(userId = USER_2)),
            db.cipherDao().getAllCiphers(USER_2),
        )
        assertEquals(
            listOf(COLLECTION),
            db.collectionDao().getAllCollectionsFlow(USER_1).first(),
        )
        assertEquals(
            listOf(COLLECTION.copy(userId = USER_2)),
            db.collectionDao().getAllCollectionsFlow(USER_2).first(),
        )
    }

    @Test
    fun `removing one user's items leaves the other user's copy`() = runBlocking {
        val db = openDatabase()
        db.cipherDao().insertCiphers(listOf(CIPHER, CIPHER.copy(userId = USER_2)))

        db.cipherDao().deleteAllCiphers(USER_2)

        assertEquals(listOf(CIPHER), db.cipherDao().getAllCiphers(USER_1))
    }

    private fun openDatabase(): VaultDatabase =
        Room
            .databaseBuilder<VaultDatabase>(context = context, name = DATABASE_NAME)
            .addColumnTypeConverter(typeConverter = InstantTypeConverter())
            .setDriver(driver = AndroidSQLiteDriver())
            .build()
            .also { database = it }

    /**
     * Creates the database as version 10 wrote it, from that version's exported schema.
     */
    private fun createVersion10Database() {
        val file = context.getDatabasePath(DATABASE_NAME).apply { parentFile?.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            VERSION_10_SCHEMA.forEach(db::execSQL)
            db.execSQL(
                "INSERT INTO ciphers (id, user_id, cipher_type, cipher_json, organization_id) " +
                    "VALUES ('cipher', '$USER_1', '1', '{}', 'org')",
            )
            db.execSQL(
                "INSERT INTO collections (id, user_id, organization_id, should_hide_passwords, " +
                    "name, external_id, read_only, manage, default_user_collection_email, type) " +
                    "VALUES ('collection', '$USER_1', 'org', 0, 'name', NULL, 0, NULL, NULL, '0')",
            )
            db.version = 10
        }
    }
}

private const val DATABASE_NAME: String = "vault_migration_test"
private const val USER_1: String = "user-1"
private const val USER_2: String = "user-2"

private val CIPHER = CipherEntity(
    id = "cipher",
    userId = USER_1,
    cipherType = "1",
    cipherJson = "{}",
    organizationId = "org",
)

private val COLLECTION = CollectionEntity(
    id = "collection",
    userId = USER_1,
    organizationId = "org",
    shouldHidePasswords = false,
    name = "name",
    externalId = null,
    isReadOnly = false,
    canManage = null,
    defaultUserCollectionEmail = null,
    type = "0",
)

private val VERSION_10_SCHEMA: List<String> = listOf(
    "CREATE TABLE IF NOT EXISTS `ciphers` (`id` TEXT NOT NULL, `user_id` TEXT NOT" +
        " NULL, `cipher_type` TEXT NOT NULL, `cipher_json` TEXT NOT NULL," +
        " `organization_id` TEXT, PRIMARY KEY(`id`))",
    "CREATE INDEX IF NOT EXISTS `index_ciphers_user_id` ON `ciphers` (`user_id`)",
    "CREATE INDEX IF NOT EXISTS `index_ciphers_user_id_organization_id` ON `ciphers`" +
        " (`user_id`, `organization_id`)",
    "CREATE TABLE IF NOT EXISTS `collections` (`id` TEXT NOT NULL, `user_id` TEXT NOT" +
        " NULL, `organization_id` TEXT NOT NULL, `should_hide_passwords` INTEGER NOT" +
        " NULL, `name` TEXT NOT NULL, `external_id` TEXT, `read_only` INTEGER NOT NULL," +
        " `manage` INTEGER, `default_user_collection_email` TEXT, `type` TEXT NOT NULL" +
        " DEFAULT '0', PRIMARY KEY(`id`))",
    "CREATE INDEX IF NOT EXISTS `index_collections_user_id` ON `collections`" +
        " (`user_id`)",
    "CREATE TABLE IF NOT EXISTS `domains` (`user_id` TEXT NOT NULL, `domains_json`" +
        " TEXT, PRIMARY KEY(`user_id`))",
    "CREATE TABLE IF NOT EXISTS `folders` (`id` TEXT NOT NULL, `user_id` TEXT NOT" +
        " NULL, `name` TEXT, `revision_date` INTEGER NOT NULL, PRIMARY KEY(`id`))",
    "CREATE INDEX IF NOT EXISTS `index_folders_user_id` ON `folders` (`user_id`)",
    "CREATE TABLE IF NOT EXISTS `sends` (`id` TEXT NOT NULL, `user_id` TEXT NOT NULL," +
        " `send_type` TEXT NOT NULL, `send_json` TEXT NOT NULL, PRIMARY KEY(`id`))",
    "CREATE INDEX IF NOT EXISTS `index_sends_user_id` ON `sends` (`user_id`)",
    "CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY" +
        " KEY,identity_hash TEXT)",
    "INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42," +
        " '67e32a70f154b819751a225259e8222b')",
)
