package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.data.local.database.JamBaziDatabase
import com.example.data.local.raft.RaftLogDatabase
import com.example.data.security.AndroidKeyStoreIdentityStore
import com.example.data.security.EncryptedFilePeerTrustStore
import com.example.governance.RoomId
import com.example.security.IdentityKeyAlgorithm
import com.example.security.PeerId
import com.example.security.PrivatePayloadSealer
import com.example.security.SasCode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Real Android instrumented smoke tests verifying:
 * 1. Application context (`com.jambazi.app`) and `MainActivity` launch cleanly.
 * 2. Real Android SQLite `RaftLogDatabase` `MIGRATION_2_3` + `JamBaziDatabase` WAL durability.
 * 3. Real `AndroidKeyStore` + Tink HPKE + `EncryptedFilePeerTrustStore` round-trip persistence.
 */
@RunWith(AndroidJUnit4::class)
class JamBaziInstrumentedSmokeTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun appContext_andMainActivity_launchCleanly() {
        val appContext = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("com.jambazi.app", appContext.packageName)
        composeRule.waitForIdle()
        assertNotNull(composeRule.activity)
    }

    @Test
    fun roomDatabases_durabilityAndRaftMigration2To3() = runBlocking {
        val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
        val raftDbName = "smoke_raft_mig_2_3.db"
        val appDbName = "smoke_jambazi_local.db"
        context.deleteDatabase(raftDbName)
        context.deleteDatabase(appDbName)

        try {
            // Seed a real SQLite v2 RaftLogDatabase schema on device
            val dbFile = context.getDatabasePath(raftDbName)
            dbFile.parentFile?.mkdirs()
            SQLiteDatabase.openOrCreateDatabase(dbFile, null).use { raw ->
                raw.version = 2
                raw.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `raft_log_entries` (
                        `log_index` INTEGER NOT NULL,
                        `term` INTEGER NOT NULL,
                        `entry_type` TEXT NOT NULL,
                        `action_id` TEXT,
                        `encoded_envelope` BLOB,
                        PRIMARY KEY(`log_index`)
                    )
                    """.trimIndent()
                )
                raw.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `raft_applied_actions` (
                        `action_id` TEXT NOT NULL,
                        `log_index` INTEGER NOT NULL,
                        PRIMARY KEY(`action_id`)
                    )
                    """.trimIndent()
                )
            }

            // Run MIGRATION_2_3 directly through Android Framework SQLite helper
            val config = SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(raftDbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(3) {
                    override fun onCreate(db: SupportSQLiteDatabase) = Unit
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                        if (oldVersion == 2 && newVersion == 3) {
                            RaftLogDatabase.MIGRATION_2_3.migrate(db)
                        }
                    }
                })
                .build()
            FrameworkSQLiteOpenHelperFactory().create(config).use { helper ->
                val db = helper.writableDatabase
                val columns = HashSet<String>()
                db.query("PRAGMA table_info(`raft_log_entries`)").use { cursor ->
                    val nameIdx = cursor.getColumnIndexOrThrow("name")
                    while (cursor.moveToNext()) {
                        columns.add(cursor.getString(nameIdx))
                    }
                }
                assertTrue("origin_peer_id column missing after MIGRATION_2_3", "origin_peer_id" in columns)
                assertTrue("consensus_logical_ms column missing after MIGRATION_2_3", "consensus_logical_ms" in columns)
            }

            // Verify JamBaziDatabase opens cleanly with WAL durability
            val jamDb = JamBaziDatabase.create(context, databaseName = appDbName)
            try {
                val durability = jamDb.readDurabilityStatus()
                assertTrue("WAL mode should be active", durability.journalMode.equals("wal", ignoreCase = true))
            } finally {
                jamDb.close()
            }
        } finally {
            context.deleteDatabase(raftDbName)
            context.deleteDatabase(appDbName)
        }
    }

    @Test
    fun androidKeyStore_hpkeAndEncryptedTrustStore_roundTrip() {
        val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
        val prefsName = "smoke_identity_prefs"
        val idAlias = "smoke_id_ed25519"
        val hpkeAlias = "smoke_hpke_key"
        val trustFileName = "smoke_trust_store.bin"
        val trustFile = File(context.noBackupFilesDir, trustFileName)
        if (trustFile.exists()) trustFile.delete()

        val idStore = AndroidKeyStoreIdentityStore(
            context = context,
            prefsName = prefsName
        )
        try {
            val handle = idStore.getOrCreateIdentity(idAlias, IdentityKeyAlgorithm.ED25519)
            val peerIdentity = handle.publicIdentity
            val hpkePair = idStore.getOrCreateHpkeKeyPair(hpkeAlias)

            val secret = "jambazi-smoke-secret-payload".encodeToByteArray()
            val roomId = RoomId("smoke-room-01")
            val sealed = PrivatePayloadSealer.sealForRecipient(
                recipientPublicKeysetBytes = hpkePair.exportPublicKeysetBytes(),
                plaintext = secret,
                roomId = roomId,
                purpose = "smoke_test",
                recipientPeerId = peerIdentity.peerId
            ).getOrThrow()
            val opened = hpkePair.open(
                ciphertext = sealed,
                roomId = roomId,
                purpose = "smoke_test",
                recipientPeerId = peerIdentity.peerId
            ).getOrThrow()
            assertArrayEquals(secret, opened)

            val store1 = EncryptedFilePeerTrustStore(context = context, fileName = trustFileName)
            store1.evaluateAndObservePeer(peerIdentity, participantKey = "p1")
            store1.markSasVerified(
                peerId = PeerId(peerIdentity.peerId.value),
                sasCode = SasCode("123456", "01234567"),
                nowLogicalMs = 1_000L,
                participantKey = "p1"
            )

            // Reload from disk and verify AEAD-encrypted pin survived restart
            val store2 = EncryptedFilePeerTrustStore(context = context, fileName = trustFileName)
            assertTrue(store2.isVerifiedForIdentity(peerIdentity))
        } finally {
            runCatching { idStore.deleteIdentity(idAlias) }
            runCatching { idStore.deleteHpkeKeyPair(hpkeAlias) }
            context.deleteSharedPreferences(prefsName)
            if (trustFile.exists()) trustFile.delete()
        }
    }
}
