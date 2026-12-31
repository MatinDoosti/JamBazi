package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabaseCorruptException
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.example.data.local.database.DurableWalSQLiteOpenHelperFactory
import com.example.data.local.raft.RaftLogDatabase
import com.example.data.local.raft.RoomRaftStorage
import com.example.data.security.EncryptedFilePeerTrustStore
import com.example.data.security.MasterKeyAeadProvider
import com.example.data.security.PeerTrustStoreCorruptException
import com.example.governance.RoomId
import com.example.raft.model.ActionId
import com.example.raft.model.RaftLogEntry
import com.example.raft.model.RaftLogEntryType
import com.example.raft.model.VersionedPayloadEnvelope
import com.example.security.IdentityKeyAlgorithm
import com.example.security.InMemoryIdentityStore
import com.example.security.PeerVerificationStatus
import com.example.security.SasCode
import com.example.session.JamBaziSessionManager
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.subtle.AesGcmJce
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Batch2PersistenceRobolectricTest {

    @get:Rule
    val migrationHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        RaftLogDatabase::class.java
    )

    private lateinit var context: Context
    private val dbName = "batch2_raft_mig.db"
    private var openDb: RaftLogDatabase? = null

    @Before
    fun setUp() {
        AeadConfig.register()
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(dbName)
    }

    @After
    fun tearDown() {
        openDb?.close()
        openDb = null
        context.deleteDatabase(dbName)
    }

    @Test
    fun migration2To3_preservesRowsAndAddsOriginAndConsensusColumns_andIndexedActionLookup() {
        migrationHelper.createDatabase(dbName, 2).apply {
            execSQL(
                "INSERT INTO `raft_log_entries` (`log_index`, `term`, `entry_type`, `action_id`, `encoded_envelope`) VALUES (1, 1, 'COMMAND', 'act-legacy', X'0102')"
            )
            close()
        }
        val migratedDb = migrationHelper.runMigrationsAndValidate(dbName, 3, true, RaftLogDatabase.MIGRATION_2_3)
        migratedDb.close()

        val roomDb = RaftLogDatabase.create(context, dbName, allowMainThreadQueries = true)
        openDb = roomDb
        val storage = RoomRaftStorage(roomDb)
        storage.appendEntries(
            listOf(
                RaftLogEntry(
                    index = 2L,
                    term = 2L,
                    type = RaftLogEntryType.COMMAND,
                    actionId = ActionId("act-v3"),
                    envelope = VersionedPayloadEnvelope.utf8Command("سلام"),
                    originPeerId = "peer-v3",
                    consensusLogicalMs = 99_500L
                )
            )
        )
        val loaded = storage.loadEntry(2L)!!
        assertEquals("peer-v3", loaded.originPeerId)
        assertEquals(99_500L, loaded.consensusLogicalMs)
        assertEquals(1L, storage.findFirstLogIndexByActionId(ActionId("act-legacy")))
        assertEquals(2L, storage.findFirstLogIndexByActionId(ActionId("act-v3")))
        assertEquals(2L, storage.findFirstIndexOfTerm(2L, 1L))
        assertEquals(2L, storage.findLastIndexOfTerm(2L, 1L))
    }

    @Test
    fun encryptedFilePeerTrustStore_persistsAcrossInstancesAndFailsClosedOnTamper() {
        val keyBytes = ByteArray(32) { (it + 11).toByte() }
        val aeadProvider = MasterKeyAeadProvider { AesGcmJce(keyBytes) }
        val file = File(context.noBackupFilesDir, "test_b2_trust_store.bin")
        file.delete()

        val idStore = InMemoryIdentityStore()
        val peer = idStore.getOrCreateIdentity("peer-1", IdentityKeyAlgorithm.ED25519).publicIdentity

        val store1 = EncryptedFilePeerTrustStore(file, masterAeadProvider = aeadProvider)
        store1.evaluateAndObservePeer(peer, participantKey = "player-1")
        store1.markSasVerified(peer.peerId, SasCode("654321", "deadbeef"), nowLogicalMs = 5_000L, participantKey = "player-1")

        // Reopen from disk — VERIFIED pin must survive restart!
        val store2 = EncryptedFilePeerTrustStore(file, masterAeadProvider = aeadProvider)
        assertTrue(store2.isVerified(peer.peerId))
        assertEquals(PeerVerificationStatus.VERIFIED, store2.getRecord(peer.peerId)?.status)

        // Flip a ciphertext byte -> must fail closed with PeerTrustStoreCorruptException.
        val bytes = file.readBytes()
        bytes[bytes.lastIndex] = (bytes[bytes.lastIndex].toInt() xor 0xFF).toByte()
        file.writeBytes(bytes)
        val store3 = EncryptedFilePeerTrustStore(file, masterAeadProvider = aeadProvider)
        try {
            store3.isVerified(peer.peerId)
            fail("Expected PeerTrustStoreCorruptException on tampered trust store file")
        } catch (_: PeerTrustStoreCorruptException) {
            // Expected
        } finally {
            file.delete()
        }
    }

    @Test
    fun roomDatabaseNameFor_hashesRoomIdToPrevent32CharPrefixCollision() {
        val sharedPrefix = "A".repeat(40)
        val name1 = JamBaziSessionManager.roomDatabaseNameFor(RoomId("${sharedPrefix}_1"))
        val name2 = JamBaziSessionManager.roomDatabaseNameFor(RoomId("${sharedPrefix}_2"))
        assertNotEquals(name1, name2)
    }

    @Test
    fun durableWalFactory_failClosedOnCorruption_throwsInsteadOfDeleting() {
        var capturedCallback: androidx.sqlite.db.SupportSQLiteOpenHelper.Callback? = null
        val stubFactory = androidx.sqlite.db.SupportSQLiteOpenHelper.Factory { config ->
            capturedCallback = config.callback
            error("Stop after capturing callback")
        }
        val factory = DurableWalSQLiteOpenHelperFactory(
            delegateFactory = stubFactory,
            failClosedOnCorruption = true
        )
        val dummyConfig = androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
            .name("dummy.db")
            .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) = Unit
                override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                override fun onCorruption(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                    fail("Delegate destructive onCorruption must NOT be called when failClosedOnCorruption=true")
                }
            })
            .build()
        runCatching { factory.create(dummyConfig) }
        val cb = capturedCallback!!
        val proxyDb = java.lang.reflect.Proxy.newProxyInstance(
            androidx.sqlite.db.SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(androidx.sqlite.db.SupportSQLiteDatabase::class.java)
        ) { _, method, _ ->
            if (method.name == "getPath") "dummy.db" else null
        } as androidx.sqlite.db.SupportSQLiteDatabase

        try {
            cb.onCorruption(proxyDb)
            fail("Expected SQLiteDatabaseCorruptException")
        } catch (_: SQLiteDatabaseCorruptException) {
            // Expected fail-closed behavior
        }
    }

    @Test
    fun productionKeyStoreLoaders_failClosedWithoutAndroidKeyStore() {
        try {
            JamBaziSessionManager.loadOrCreateProductionIdentity(context)
            fail("Expected KeyStoreUnavailableException in Robolectric without AndroidKeyStore")
        } catch (_: JamBaziSessionManager.KeyStoreUnavailableException) {
            // Expected
        }
        try {
            JamBaziSessionManager.loadOrCreateProductionHpkeKeyPair(context)
            fail("Expected KeyStoreUnavailableException in Robolectric without AndroidKeyStore")
        } catch (_: JamBaziSessionManager.KeyStoreUnavailableException) {
            // Expected
        }
    }
}
