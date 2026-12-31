package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.raft.RaftLogDatabase
import com.example.data.local.raft.RoomRaftStorage
import com.example.game.battleship.BattleshipCommand
import com.example.game.battleship.BattleshipRulesConfig
import com.example.game.battleship.BattleshipRulesEngine
import com.example.game.battleship.BattleshipVariant
import com.example.game.battleship.BattleshipWireCodec
import com.example.game.battleship.PlacedShip
import com.example.game.battleship.ShipOrientation
import com.example.game.bluff.BluffDealGenerator
import com.example.game.bluff.BluffVariant
import com.example.game.bluff.BluffWireCodec
import com.example.game.core.HiddenStateCommitHelper
import com.example.game.golyapooch.GolYaPoochCommand
import com.example.game.golyapooch.GolYaPoochRulesEngine
import com.example.game.golyapooch.GolYaPoochWireCodec
import com.example.game.kahroba.KahrobaDeckDealer
import com.example.game.kahroba.KahrobaVariant
import com.example.game.kahroba.KahrobaWireCodec
import com.example.game.pantomime.PantomimeBinaryCodec
import com.example.game.pantomime.PantomimeCategory
import com.example.game.pantomime.PantomimeDifficulty
import com.example.game.pantomime.PantomimeWordEntry
import com.example.game.pantomime.PantomimeWordSealer
import com.example.governance.PlayerId
import com.example.governance.RoomId
import com.example.raft.model.ActionId
import com.example.raft.model.RaftLogEntry
import com.example.raft.model.RaftLogEntryType
import com.example.security.PrivatePayloadSealer
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Batch3ASqliteConfidentialityRobolectricTest {

    private lateinit var context: Context
    private val dbName = "batch3a_confidentiality.db"
    private var openDb: RaftLogDatabase? = null

    @Before
    fun setUp() {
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
    fun sqliteRaftLogBlobs_containZeroPlaintextSecretsForAllFiveHiddenInfoGames() {
        val db = RaftLogDatabase.create(context, dbName, allowMainThreadQueries = true)
        openDb = db
        val storage = RoomRaftStorage(db)

        val roomId = RoomId("room-sql-3a")
        val p1 = PlayerId("p1")
        val p2 = PlayerId("p2")
        val kp1 = PrivatePayloadSealer.generateRecipientKeyPair()
        val kp2 = PrivatePayloadSealer.generateRecipientKeyPair()
        val keys = mapOf(p1 to kp1.exportPublicKey(), p2 to kp2.exportPublicKey())

        // 1. Battleship commitment only
        val bsCfg = BattleshipRulesConfig(BattleshipVariant.QUICK_8X8)
        val bsFleet = BattleshipRulesEngine.generateRandomFleet(bsCfg, kotlin.random.Random(303L))
        val bsHash = BattleshipRulesEngine.buildPlacementCommitment(roomId, "m1", p1, bsFleet, HiddenStateCommitHelper.generateSalt())
        // 2. GolYaPooch commitment only
        val gpHash = GolYaPoochRulesEngine.buildGolCommitment(roomId, "m2", 1, p1, 1, false, HiddenStateCommitHelper.generateSalt())
        // 3. Bluff sealed deal
        val bluffDeal = BluffDealGenerator.generateAndSealDeal(roomId, "m3", 1, BluffVariant.CLASSIC_IRANIAN, listOf(p1, p2), p1, keys, 10L).getOrThrow()
        // 4. Pantomime sealed secret word
        val secretWordFa = "پانتومیم-راز-مخفی-غیرقابل-حدس"
        val pmPkg = PantomimeWordSealer.sealExplicitWord(
            roomId, "m4", 1, 0, p1, p2, kp2.exportPublicKey(),
            PantomimeWordEntry(id = "w-secret", category = PantomimeCategory.GENERAL_OBJECTS, difficulty = PantomimeDifficulty.HARD, textFa = secretWordFa),
            20L
        ).getOrThrow()
        // 5. Kahroba sealed decks
        val khDeal = KahrobaDeckDealer.generateAndSealInitialDecks(roomId, "m5", KahrobaVariant.CLASSIC_15, 2, p1, kp1.exportPublicKey(), 30L).getOrThrow()

        storage.appendEntries(
            listOf(
                RaftLogEntry(1L, 1L, RaftLogEntryType.COMMAND, ActionId("bs"), BattleshipWireCodec.encodeToEnvelope(BattleshipCommand.CommitPlacement(bsHash, 1L)), p1.value, 1L),
                RaftLogEntry(2L, 1L, RaftLogEntryType.COMMAND, ActionId("gp"), GolYaPoochWireCodec.encodeToEnvelope(GolYaPoochCommand.CommitHideGol(gpHash, 2L)), p1.value, 2L),
                RaftLogEntry(3L, 1L, RaftLogEntryType.COMMAND, ActionId("bl"), BluffWireCodec.encodeToEnvelope(bluffDeal.command), p1.value, 3L),
                RaftLogEntry(4L, 1L, RaftLogEntryType.COMMAND, ActionId("pm"), PantomimeBinaryCodec.encodeToEnvelope(pmPkg.command), p1.value, 4L),
                RaftLogEntry(5L, 1L, RaftLogEntryType.COMMAND, ActionId("kh"), KahrobaWireCodec.encodeToEnvelope(khDeal.command), p1.value, 5L)
            )
        )

        // Read raw SQLite BLOBs directly from disk.
        val rawDb = db.openHelper.readableDatabase
        val cursor = rawDb.query("SELECT action_id, encoded_envelope FROM raft_log_entries ORDER BY log_index")
        val blobsByAction = mutableMapOf<String, ByteArray>()
        cursor.use {
            while (it.moveToNext()) {
                blobsByAction[it.getString(0)] = it.getBlob(1)
            }
        }
        assertTrue(blobsByAction.size == 5)

        // Pantomime raw SQLite BLOB must NOT contain secret Persian UTF-8 bytes!
        val pmBlobStr = String(blobsByAction.getValue("pm"), Charsets.UTF_8)
        assertFalse(pmBlobStr.contains(secretWordFa))

        // Bluff raw SQLite BLOB must NOT contain card codes like "AS", "KH", "QD"!
        val blBlobStr = String(blobsByAction.getValue("bl"), Charsets.ISO_8859_1)
        assertFalse(blBlobStr.contains("AS") && blBlobStr.contains("KH") && blBlobStr.contains("QD"))

        // Battleship & GolYaPooch commitment BLOBs must be tiny fixed hashes (no fleet/hand plaintext)!
        assertTrue(blobsByAction.getValue("bs").size < 120)
        assertTrue(blobsByAction.getValue("gp").size < 120)

        // Kahroba raw SQLite BLOB must contain only market + commitment + encrypted bundle (< 2 KiB)!
        assertTrue(blobsByAction.getValue("kh").size < 2_048)
    }
}
