package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.raft.RaftLogDatabase
import com.example.data.local.raft.RoomRaftStorage
import com.example.game.core.HiddenStateCommitHelper
import com.example.game.daberna.DabernaDeckDealer
import com.example.game.daberna.DabernaVariant
import com.example.game.daberna.DabernaWireCodec
import com.example.game.esmfamil.EsmFamilBinaryCodec
import com.example.game.esmfamil.EsmFamilCommand
import com.example.game.esmfamil.EsmFamilConstants
import com.example.game.esmfamil.EsmFamilStateMachine
import com.example.game.khafashi.KhafashiBinaryCodec
import com.example.game.khafashi.KhafashiConfig
import com.example.game.khafashi.KhafashiDeckDealer
import com.example.game.sheryadetnare.PersianPoetryBank
import com.example.game.sheryadetnare.SherYadetNareBinaryCodec
import com.example.game.sheryadetnare.SherYadetNareDealer
import com.example.game.sheryadetnare.SherYadetNarePrompt
import com.example.game.trivia.TriviaCategory
import com.example.game.trivia.TriviaDifficulty
import com.example.game.trivia.TriviaQuestion
import com.example.game.trivia.TriviaQuestionDealer
import com.example.game.trivia.TriviaWireCodec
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
class Batch3BSqliteConfidentialityRobolectricTest {

    private lateinit var context: Context
    private val dbName = "batch3b_confidentiality.db"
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
    fun sqliteRaftLogBlobs_containZeroPlaintextSecretsForAllFiveBatch3BGames() {
        val db = RaftLogDatabase.create(context, dbName, allowMainThreadQueries = true)
        openDb = db
        val storage = RoomRaftStorage(db)

        val roomId = RoomId("room-sql-3b")
        val p1 = PlayerId("p1")
        val kp1 = PrivatePayloadSealer.generateRecipientKeyPair()
        val pub1 = kp1.exportPublicKey()

        // 1. EsmFamil round answer commitment only
        val secretNameFa = "آرشام-راز-ساختگی"
        val secretCityFa = "آبادان-مخفی-کاملا"
        val efAnswers = mapOf("اسم" to secretNameFa, "شهر" to secretCityFa)
        val efPayload = EsmFamilStateMachine.encodeCanonicalAnswers(listOf("اسم", "شهر"), efAnswers)
        val efHash = HiddenStateCommitHelper.computeScopedCommitment(
            roomId = roomId,
            gameId = EsmFamilConstants.GAME_ID,
            matchId = "esm_famil",
            roundNumber = 1,
            playerId = p1,
            payload = efPayload,
            salt = HiddenStateCommitHelper.generateSalt()
        )
        val efCmd = EsmFamilCommand.CommitStopAnswers(p1, 1, efHash, 10L)

        // 2. Trivia sealed question (funFact & correctIndex must NEVER appear in SQLite BLOB)
        val secretFunFact = "نکته-فوق-محرمانه-پاسخ-صحیح-تست"
        val trQuestion = TriviaQuestion(
            id = "q-secret-3b",
            category = TriviaCategory.SCIENCE_TECH,
            difficulty = TriviaDifficulty.HARD,
            prompt = "سوال تست؟",
            options = listOf("الف", "ب", "ج", "د"),
            correctIndex = 2,
            funFact = secretFunFact
        )
        val trBundle = TriviaQuestionDealer.sealExplicitQuestion(
            roomId = roomId,
            matchId = "trivia-local",
            questionIndex = 0,
            dealerPlayerId = p1,
            dealerHpkeKey = pub1,
            question = trQuestion,
            timerDurationSeconds = 15,
            isDoublePoints = false,
            nowLogicalMs = 20L
        ).getOrThrow()

        // 3. SherYadetNare sealed prompt (missingPhraseFa & hintTextFa must NEVER appear in SQLite BLOB)
        val secretCouplet = PersianPoetryBank.allCouplets.first().copy(
            missingPhraseFa = "عبارت-مخفی-تست-بیت",
            firstHemistichFa = "مصرع اول عبارت-مخفی-تست-بیت",
            hintTextFa = "سرنخ-کاملا-محرمانه-ادبی"
        )
        val synFullPrompt = SherYadetNarePrompt(
            couplet = secretCouplet,
            maskedFirstHemistichFa = secretCouplet.maskedFirstHemistichFa,
            maskedSecondHemistichFa = secretCouplet.maskedSecondHemistichFa,
            optionsFa = listOf("الف", "ب", "ج", "د"),
            correctOptionIndex = 1
        )
        val synBundle = SherYadetNareDealer.sealExplicitPrompt(
            roomId = roomId,
            matchId = "syn-local",
            turnNumber = 1,
            dealerPlayerId = p1,
            dealerHpkeKey = pub1,
            fullPrompt = synFullPrompt,
            nowLogicalMs = 30L
        ).getOrThrow()

        // 4. Daberna sealed 90-ball draw pool
        val dbDeal = DabernaDeckDealer.generateAndSealPool(
            roomId = roomId,
            matchId = "daberna",
            variant = DabernaVariant.CLASSIC_90,
            dealerPlayerId = p1,
            dealerHpkeKey = pub1,
            nowLogicalMs = 40L
        ).getOrThrow()

        // 5. Khafashi sealed upcoming rule & mission deck
        val khDeal = KhafashiDeckDealer.generateAndSealRuleDeck(
            roomId = roomId,
            matchId = "khafashi",
            config = KhafashiConfig(),
            dealerPlayerId = p1,
            dealerHpkeKey = pub1,
            nowLogicalMs = 50L
        ).getOrThrow()

        storage.appendEntries(
            listOf(
                RaftLogEntry(1L, 1L, RaftLogEntryType.COMMAND, ActionId("ef"), EsmFamilBinaryCodec.encodeToEnvelope(efCmd), p1.value, 1L),
                RaftLogEntry(2L, 1L, RaftLogEntryType.COMMAND, ActionId("tr"), TriviaWireCodec.encodeToEnvelope(trBundle.command), p1.value, 2L),
                RaftLogEntry(3L, 1L, RaftLogEntryType.COMMAND, ActionId("syn"), SherYadetNareBinaryCodec.encodeToEnvelope(synBundle.command), p1.value, 3L),
                RaftLogEntry(4L, 1L, RaftLogEntryType.COMMAND, ActionId("db"), DabernaWireCodec.encodeToEnvelope(dbDeal.command), p1.value, 4L),
                RaftLogEntry(5L, 1L, RaftLogEntryType.COMMAND, ActionId("khf"), KhafashiBinaryCodec.encodeToEnvelope(khDeal.command), p1.value, 5L)
            )
        )

        val rawDb = db.openHelper.readableDatabase
        val cursor = rawDb.query("SELECT action_id, encoded_envelope FROM raft_log_entries ORDER BY log_index")
        val blobsByAction = mutableMapOf<String, ByteArray>()
        cursor.use {
            while (it.moveToNext()) {
                blobsByAction[it.getString(0)] = it.getBlob(1)
            }
        }
        assertTrue(blobsByAction.size == 5)

        // EsmFamil raw SQLite BLOB must contain NO plaintext Persian draft answers!
        val efBlobStr = String(blobsByAction.getValue("ef"), Charsets.UTF_8)
        assertFalse(efBlobStr.contains(secretNameFa))
        assertFalse(efBlobStr.contains(secretCityFa))
        assertTrue(blobsByAction.getValue("ef").size < 140)

        // Trivia raw SQLite BLOB must contain NO plaintext funFact!
        val trBlobStr = String(blobsByAction.getValue("tr"), Charsets.UTF_8)
        assertFalse(trBlobStr.contains(secretFunFact))

        // SherYadetNare raw SQLite BLOB must contain NO plaintext missingPhraseFa or hintTextFa!
        val synBlobStr = String(blobsByAction.getValue("syn"), Charsets.UTF_8)
        assertFalse(synBlobStr.contains(secretCouplet.missingPhraseFa))
        assertFalse(synBlobStr.contains(secretCouplet.hintTextFa))

        // Daberna & Khafashi raw SQLite BLOBs carry only commitment + fixed 1024B HPKE envelope (< 2 KiB)!
        assertTrue(blobsByAction.getValue("db").size < 2_048)
        assertTrue(blobsByAction.getValue("khf").size < 2_048)
    }
}
