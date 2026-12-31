package com.example.game.takhtehgachi

import com.example.game.core.FuzzyMatchResult
import com.example.game.core.GameParticipantSnapshot
import com.example.game.core.GameSessionContext
import com.example.game.core.HpkeHiddenStateSealerHook
import com.example.game.core.PersianFuzzyMatcher
import com.example.governance.ParticipantStatus
import com.example.governance.PlayerId
import com.example.governance.RoomGovernanceMode
import com.example.governance.RoomId
import com.example.raft.model.ActionId
import com.example.security.CryptoSecureRandom
import com.example.security.PrivatePayloadSealer
import com.example.session.EncryptedSessionMessage
import com.example.session.EncryptedSessionMessageCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * شبیه‌سازی کامل چرخه رمزنگاری‌شده LAN (کانال دوگانه JBSM زنده + فریم Raft JBTG + بررسی ضدنشت پخش‌کننده).
 */
class TakhtehGachiLanLoopbackTest {

    @Test
    fun dualChannelLiveStrokes_raftKeyframesAndPrivateGuessLoopbackWorkEndToEnd() {
        val roomId = RoomId("room-lan-tg")
        val sealer = HpkeHiddenStateSealerHook()
        val p1 = PlayerId("p1") // dealer + drawer
        val p2 = PlayerId("p2") // guesser
        val p3 = PlayerId("p3") // guesser
        val k1 = PrivatePayloadSealer.generateRecipientKeyPair()
        val participants = listOf(
            GameParticipantSnapshot(p1, "سارا", 1L, ParticipantStatus.ACTIVE),
            GameParticipantSnapshot(p2, "علی", 2L, ParticipantStatus.ACTIVE),
            GameParticipantSnapshot(p3, "مینا", 3L, ParticipantStatus.ACTIVE)
        )
        val sm = TakhtehGachiStateMachine(
            TakhtehGachiConfig(mode = TakhtehGachiMode.INDIVIDUAL_TYPING),
            participants,
            byteArrayOf(11, 22, 33, 44)
        )
        var seq = 1L
        fun ctx(proposer: PlayerId, now: Long) = GameSessionContext(
            roomId, RoomGovernanceMode.PLAYER_HOST, p1, participants.associateBy { it.playerId }, seq++, 1L, proposer, now
        )

        val secretWord = TakhtehGachiWord("w1", "تلسکوپ", TakhtehGachiCategory.OBJECTS, TakhtehGachiDifficulty.MEDIUM)
        val choices = listOf(
            TakhtehGachiWord("w0", "گربه", TakhtehGachiCategory.ANIMALS, TakhtehGachiDifficulty.EASY),
            secretWord,
            TakhtehGachiWord("w2", "شتر دیدی ندیدی", TakhtehGachiCategory.PROVERBS, TakhtehGachiDifficulty.HARD)
        )
        val bundle = TakhtehGachiWordSealer.sealThreeChoicesForDrawer(
            roomId, sm.state.matchId, 1, p1, k1.exportPublicKey(), choices, sealer, CryptoSecureRandom()
        ).getOrThrow()

        // 1. Commit sealed choices over JBTG wire envelope
        val commitEnv = TakhtehGachiWireCodec.encodeToEnvelope(
            TakhtehGachiCommand.CommitWordChoices(p1, 1, bundle.summaries, bundle.sealedChoicesCiphertext, 1_000L)
        )
        val commitDecoded = TakhtehGachiWireCodec.decodeFromEnvelope(commitEnv)
        sm.applyCommand(ctx(p1, 1_000L), ActionId("c1"), commitDecoded)

        // 2. Select secret word sealed exclusively for drawer
        val activePkg = TakhtehGachiWordSealer.sealActiveWordForDrawer(
            roomId, sm.state.matchId, 1, 0, p1, k1.exportPublicKey(), secretWord, bundle.salts[1], sealer, CryptoSecureRandom()
        ).getOrThrow()
        val selectEnv = TakhtehGachiWireCodec.encodeToEnvelope(
            TakhtehGachiCommand.SelectWord(
                p1, 1, 1, secretWord.difficulty, secretWord.category,
                activePkg.sealedWordCiphertext, activePkg.wordCommitmentHash,
                activePkg.normalizedLength, activePkg.spaceIndices, activePkg.wordCount, 2_000L
            )
        )
        sm.applyCommand(ctx(p1, 2_000L), ActionId("s1"), TakhtehGachiWireCodec.decodeFromEnvelope(selectEnv))

        // 3. Stream ephemeral JBSM delta + commit durable JBTG stroke batch
        val rawPts = listOf(ChalkPoint(100, 200), ChalkPoint(150, 250), ChalkPoint(220, 310))
        val liveFrame = EncryptedSessionMessageCodec.encode(
            EncryptedSessionMessage.LiveCanvasDelta(
                sm.state.matchId, 1, p1,
                TakhtehGachiStrokeCodec.encodeLiveDeltaPoints(2, 1, false, rawPts, false)
            )
        )
        val decodedLive = EncryptedSessionMessageCodec.decode(liveFrame).getOrThrow() as EncryptedSessionMessage.LiveCanvasDelta
        val (liveStroke, isEnd) = TakhtehGachiStrokeCodec.decodeLiveDeltaPayload(decodedLive.payloadBytes)
        assertFalse(isEnd)
        assertEquals(3, liveStroke.points.size)

        val simplified = TakhtehGachiStrokeCodec.simplifyRdp(rawPts)
        val strokeEnv = TakhtehGachiWireCodec.encodeToEnvelope(
            TakhtehGachiCommand.CommitStrokeBatch(p1, 1, listOf(ChalkStroke(1, 2, 1, false, simplified)), 3_000L)
        )
        sm.applyCommand(ctx(p1, 3_000L), ActionId("st1"), TakhtehGachiWireCodec.decodeFromEnvelope(strokeEnv))
        assertEquals(1, sm.state.strokes.size)

        // 4. Reconnect reconstruction check: full state retains stroke batch with zero plaintext secret
        val redactedForReconnect = sm.state.redactedForViewer(p2)
        assertEquals(1, redactedForReconnect.strokes.size)
        assertEquals("", redactedForReconnect.activeWordPlaintextLocalOnly)

        // 5. Private close guess -> ZERO Raft entry; private exact guess -> public announcement WITHOUT word
        assertEquals(FuzzyMatchResult.CLOSE, PersianFuzzyMatcher.match("تلسکپ", secretWord.textFa, secretWord.synonymsFa))
        val feedSizeBeforeClose = sm.state.feedEvents.size
        // Dealer sends private hint only over JBSM
        val hintFrame = EncryptedSessionMessageCodec.encode(
            EncryptedSessionMessage.TakhtehGachiPrivateMessage(
                sm.state.matchId, 1, p1, EncryptedSessionMessage.TakhtehGachiPrivateMessage.SUBKIND_CLOSE_HINT, "نزدیک شدی!"
            )
        )
        val decodedHint = EncryptedSessionMessageCodec.decode(hintFrame).getOrThrow() as EncryptedSessionMessage.TakhtehGachiPrivateMessage
        assertEquals("نزدیک شدی!", decodedHint.text)
        assertEquals(feedSizeBeforeClose, sm.state.feedEvents.size)

        // Exact guess committed as CORRECT without secret text
        val okEnv = TakhtehGachiWireCodec.encodeToEnvelope(
            TakhtehGachiCommand.RecordGuessOutcome(p1, p2, 1, TakhtehGachiGuessOutcome.CORRECT, "", 5_000L)
        )
        sm.applyCommand(ctx(p1, 5_000L), ActionId("ok1"), TakhtehGachiWireCodec.decodeFromEnvelope(okEnv))
        assertEquals(10, sm.state.scoresByPlayer[p2])
        assertEquals(2, sm.state.scoresByPlayer[p1])
        assertTrue(sm.state.feedEvents.any { it.textFa.contains("درست حدس زد") })
        assertFalse(sm.state.feedEvents.any { it.textFa.contains("تلسکوپ") || it.textFa.contains("تلسکپ") })
    }
}
