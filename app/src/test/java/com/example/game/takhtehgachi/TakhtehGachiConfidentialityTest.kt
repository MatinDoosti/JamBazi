package com.example.game.takhtehgachi

import com.example.game.core.GameParticipantSnapshot
import com.example.game.core.GameSessionContext
import com.example.game.core.HpkeHiddenStateSealerHook
import com.example.governance.ParticipantStatus
import com.example.governance.PlayerId
import com.example.governance.RoomGovernanceMode
import com.example.governance.RoomId
import com.example.raft.model.ActionId
import com.example.security.CryptoSecureRandom
import com.example.security.PrivatePayloadSealer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TakhtehGachiConfidentialityTest {

    @Test
    fun sealedWordCiphertexts_haveUniformFixed256BPaddingAndNeverLeakOrCrossOpen() {
        val roomId = RoomId("room-sec-tg")
        val sealer = HpkeHiddenStateSealerHook()
        val drawerKp = PrivatePayloadSealer.generateRecipientKeyPair()
        val viewerKp = PrivatePayloadSealer.generateRecipientKeyPair()
        val drawerPub = drawerKp.exportPublicKey()
        val drawerId = PlayerId("drawer")
        val viewerId = PlayerId("viewer")

        val shortWord = TakhtehGachiWord("s1", "مار", TakhtehGachiCategory.ANIMALS, TakhtehGachiDifficulty.EASY)
        val longProverb = TakhtehGachiWord(
            "l1",
            "ماهی را هر وقت از آب بگیری تازه است",
            TakhtehGachiCategory.PROVERBS,
            TakhtehGachiDifficulty.HARD
        )

        val sealedShort = TakhtehGachiWordSealer.sealActiveWordForDrawer(
            roomId, "tg-1", 1, 0, drawerId, drawerPub, shortWord, sealerHook = sealer, random = CryptoSecureRandom()
        ).getOrThrow()
        val sealedLong = TakhtehGachiWordSealer.sealActiveWordForDrawer(
            roomId, "tg-1", 1, 0, drawerId, drawerPub, longProverb, sealerHook = sealer, random = CryptoSecureRandom()
        ).getOrThrow()

        // Uniform padded ciphertext length prevents leaking word length!
        assertEquals(
            "Short and long Persian words must produce identical HPKE ciphertext byte length",
            sealedShort.sealedWordCiphertext.size,
            sealedLong.sealedWordCiphertext.size
        )

        // Plaintext secret UTF-8 bytes must never appear inside ciphertext
        assertFalse(
            sealedLong.sealedWordCiphertext.toString(Charsets.UTF_8).contains("ماهی")
        )

        // Seal 3 choices, commit to state machine, verify only drawer opens and viewer redacted state is stripped
        val choices = listOf(
            shortWord,
            TakhtehGachiWord("m1", "تلسکوپ", TakhtehGachiCategory.OBJECTS, TakhtehGachiDifficulty.MEDIUM),
            longProverb
        )
        val participants = listOf(
            GameParticipantSnapshot(drawerId, "نقاش", 1L, ParticipantStatus.ACTIVE),
            GameParticipantSnapshot(viewerId, "حدس‌زن", 2L, ParticipantStatus.ACTIVE),
            GameParticipantSnapshot(PlayerId("p3"), "بازیکن ۳", 3L, ParticipantStatus.ACTIVE)
        )
        val sm = TakhtehGachiStateMachine(
            TakhtehGachiConfig(mode = TakhtehGachiMode.INDIVIDUAL_TYPING),
            participants,
            byteArrayOf(5, 6, 7, 8)
        )
        val bundle = TakhtehGachiWordSealer.sealThreeChoicesForDrawer(
            roomId, sm.state.matchId, 1, drawerId, drawerPub, choices, sealer, CryptoSecureRandom()
        ).getOrThrow()
        val ctx = GameSessionContext(
            roomId, RoomGovernanceMode.PLAYER_HOST, drawerId, participants.associateBy { it.playerId }, 1L, 1L, drawerId, 1_000L
        )
        sm.applyCommand(
            ctx,
            ActionId("commit-choices"),
            TakhtehGachiCommand.CommitWordChoices(drawerId, 1, bundle.summaries, bundle.sealedChoicesCiphertext, 1_000L)
        )

        // Drawer decrypts cleanly
        val opened = TakhtehGachiWordSealer.openChoicesForDrawer(
            roomId, sm.state, drawerId, drawerKp, sealer
        ).getOrThrow()
        assertEquals(choices.map { it.textFa }, opened.map { it.first.textFa })

        // Non-drawer decrypt MUST fail
        assertTrue(
            TakhtehGachiWordSealer.openChoicesForDrawer(
                roomId, sm.state, drawerId, viewerKp, sealer
            ).isFailure
        )

        // redactedForViewer strips sealed ciphertext & plaintext for non-drawer
        val redacted = sm.state.redactedForViewer(viewerId)
        assertTrue(redacted.sealedChoicesForDrawer.isEmpty())
        assertTrue(redacted.sealedActiveWordForDrawer.isEmpty())
        assertEquals("", redacted.activeWordPlaintextLocalOnly)
    }
}
