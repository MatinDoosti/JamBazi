package com.example.game.takhtehgachi

import com.example.governance.PlayerId
import com.example.raft.model.PayloadEnvelopeCodecException
import com.example.session.EncryptedSessionMessage
import com.example.session.EncryptedSessionMessageCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TakhtehGachiWireCodecAndJbsmTest {

    @Test
    fun jbtgCodec_roundtripsAllWireOpcodesAndStripsCorrectGuessLabels() {
        val commands = listOf(
            TakhtehGachiCommand.CommitWordChoices(
                dealerPlayerId = PlayerId("d1"),
                turnNumber = 1,
                summaries = listOf(
                    TakhtehGachiWordChoiceSummary(0, TakhtehGachiDifficulty.EASY, TakhtehGachiCategory.ANIMALS, ByteArray(32) { 1 }),
                    TakhtehGachiWordChoiceSummary(1, TakhtehGachiDifficulty.MEDIUM, TakhtehGachiCategory.FOOD, ByteArray(32) { 2 }),
                    TakhtehGachiWordChoiceSummary(2, TakhtehGachiDifficulty.HARD, TakhtehGachiCategory.PROVERBS, ByteArray(32) { 3 })
                ),
                sealedChoicesForDrawer = ByteArray(64) { 9 },
                nowLogicalMs = 100L
            ),
            TakhtehGachiCommand.SelectWord(
                drawerPlayerId = PlayerId("p1"),
                turnNumber = 1,
                choiceIndex = 1,
                difficulty = TakhtehGachiDifficulty.MEDIUM,
                category = TakhtehGachiCategory.FOOD,
                sealedActiveWordForDrawer = ByteArray(48) { 7 },
                activeWordCommitmentHash = ByteArray(32) { 4 },
                normalizedLength = 8,
                spaceIndices = listOf(3),
                wordCount = 2,
                nowLogicalMs = 200L
            ),
            TakhtehGachiCommand.CommitStrokeBatch(
                drawerPlayerId = PlayerId("p1"),
                turnNumber = 1,
                strokes = listOf(
                    ChalkStroke(1, 2, 1, false, listOf(ChalkPoint(10, 20), ChalkPoint(30, 40)))
                ),
                nowLogicalMs = 300L
            ),
            TakhtehGachiCommand.UndoStroke(PlayerId("p1"), 1, 1, 350L),
            TakhtehGachiCommand.ClearBoard(PlayerId("p1"), 1, 360L),
            TakhtehGachiCommand.RevealHintLetter(1, 0, 2, 'ت', false, 400L),
            TakhtehGachiCommand.TeamStealGuess(PlayerId("p2"), 1, true, "قورمه‌سبزی", 500L),
            TakhtehGachiCommand.CastCheatVote(PlayerId("p3"), 1, "", 550L),
            TakhtehGachiCommand.AdvanceTurn(1, 600L),
            TakhtehGachiCommand.DisconnectHandoff(1, PlayerId("p1"), "قورمه‌سبزی", 700L),
            TakhtehGachiCommand.CancelDealerUnavailable(1, 800L)
        )
        for (cmd in commands) {
            val encoded = TakhtehGachiWireCodec.encodePayload(cmd)
            val decoded = TakhtehGachiWireCodec.decodePayload(encoded)
            assertEquals(cmd.javaClass, decoded.javaClass)
        }

        // Verify anti-leak label stripping on CORRECT / CLOSE_PRIVATE
        val leakedAttempt = TakhtehGachiCommand.RecordGuessOutcome(
            dealerPlayerId = PlayerId("d1"),
            guesserPlayerId = PlayerId("p2"),
            turnNumber = 1,
            outcome = TakhtehGachiGuessOutcome.CLOSE_PRIVATE,
            publicWrongGuessLabel = "هندوان",
            nowLogicalMs = 420L
        )
        val roundtripped = TakhtehGachiWireCodec.decodePayload(
            TakhtehGachiWireCodec.encodePayload(leakedAttempt)
        ) as TakhtehGachiCommand.RecordGuessOutcome
        assertEquals("", roundtripped.publicWrongGuessLabel)
    }

    @Test(expected = PayloadEnvelopeCodecException::class)
    fun jbtgCodec_rejectsLocalOnlyCommitOnWire() {
        TakhtehGachiWireCodec.encodePayload(TakhtehGachiCommand.CommitLocalWordChoices(1, emptyList()))
    }

    @Test
    fun jbsm_roundtripsLiveCanvasDeltaAndPrivateGuessMessage() {
        val deltaBytes = TakhtehGachiStrokeCodec.encodeLiveDeltaPoints(
            colorIndex = 1,
            widthIndex = 2,
            isEraser = false,
            points = listOf(ChalkPoint(100, 100), ChalkPoint(150, 120)),
            isStrokeEnd = false
        )
        val liveMsg = EncryptedSessionMessage.LiveCanvasDelta(
            matchId = "tg-test",
            turnNumber = 2,
            senderPlayerId = PlayerId("p1"),
            payloadBytes = deltaBytes
        )
        val liveDecoded = EncryptedSessionMessageCodec.decode(EncryptedSessionMessageCodec.encode(liveMsg)).getOrThrow()
        assertEquals(liveMsg, liveDecoded)

        val privMsg = EncryptedSessionMessage.TakhtehGachiPrivateMessage(
            matchId = "tg-test",
            turnNumber = 2,
            senderPlayerId = PlayerId("d1"),
            subKind = EncryptedSessionMessage.TakhtehGachiPrivateMessage.SUBKIND_CLOSE_HINT,
            text = "نزدیک شدی!"
        )
        val privDecoded = EncryptedSessionMessageCodec.decode(EncryptedSessionMessageCodec.encode(privMsg)).getOrThrow()
        assertEquals(privMsg, privDecoded)
        assertTrue(privDecoded is EncryptedSessionMessage.TakhtehGachiPrivateMessage)
    }
}
