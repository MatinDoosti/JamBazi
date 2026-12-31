package com.example.game.dastehjoor

import com.example.game.core.GameParticipantSnapshot
import com.example.game.core.GameSessionContext
import com.example.game.core.GameTransitionOutcome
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

class DastehJoorConfidentialityTest {

    @Test
    fun hpkeInitialHandAndTransfer_neverLeakPlaintextOrCrossOpen() {
        val roomId = RoomId("room-sec-dj")
        val sealer = HpkeHiddenStateSealerHook()
        val keyPairs = (0..2).associate { i ->
            PlayerId("p$i") to PrivatePayloadSealer.generateRecipientKeyPair()
        }
        val pubKeys = keyPairs.mapValues { (_, kp) -> kp.exportPublicKey() }
        val seatOrder = listOf(PlayerId("p0"), PlayerId("p1"), PlayerId("p2"))
        val participants = seatOrder.mapIndexed { idx, pid ->
            GameParticipantSnapshot(pid, "بازیکن $idx", (idx + 1).toLong(), ParticipantStatus.ACTIVE)
        }
        val seed = ByteArray(32) { 42 }
        val sm = DastehJoorStateMachine(DastehJoorConfig(bluffEnabled = true), participants, seed)
        var seq = 1L
        fun ctx(p: PlayerId, t: Long) = GameSessionContext(
            roomId = roomId,
            governanceMode = RoomGovernanceMode.PLAYER_HOST,
            humanHostPlayerId = PlayerId("p0"),
            participants = participants.associateBy { it.playerId },
            logIndex = seq,
            logTerm = 1L,
            proposerPlayerId = p,
            consensusLogicalMs = t
        )

        val generated = DastehJoorDealer.generateAndSealDeal(
            roomId = roomId,
            matchId = sm.state.matchId,
            config = DastehJoorConfig(bluffEnabled = true),
            matchSeed = seed,
            roundIndex = 1,
            deckEpoch = 1,
            seatOrder = seatOrder,
            dealerPlayerId = PlayerId("p0"),
            verifiedHpkeKeys = pubKeys,
            nowLogicalMs = 1_000L,
            sealerHook = sealer,
            random = CryptoSecureRandom()
        ).getOrThrow()

        val wireBytes = DastehJoorWireCodec.encodePayload(generated.command)
        val wireText = wireBytes.toString(Charsets.ISO_8859_1)
        for (entry in generated.dealerBundle.entries) {
            assertFalse("Wire payload leaked card code ${entry.cardCode}!", wireText.contains(entry.cardCode))
        }

        val outcome = sm.applyCommand(ctx(PlayerId("p0"), 1_000L), ActionId("dj-s-${seq++}"), generated.command)
        assertTrue(outcome is GameTransitionOutcome.Applied)

        val p1Hand = DastehJoorDealer.openLocalInitialHand(
            roomId, sm.state, PlayerId("p1"), keyPairs.getValue(PlayerId("p1")), sealer
        ).getOrThrow()
        assertEquals(4, p1Hand.size)
        val wrongOpen = DastehJoorDealer.openLocalInitialHand(
            roomId, sm.state.copy(
                sealedInitialHandsByPlayer = mapOf(PlayerId("p2") to sm.state.sealedInitialHandsByPlayer.getValue(PlayerId("p1")))
            ),
            PlayerId("p2"),
            keyPairs.getValue(PlayerId("p2")),
            sealer
        )
        assertTrue(wrongOpen.isFailure)

        val p0Hand = DastehJoorDealer.openLocalInitialHand(
            roomId, sm.state, PlayerId("p0"), keyPairs.getValue(PlayerId("p0")), sealer
        ).getOrThrow()
        val cardToPass = p0Hand.first()
        val ct = DastehJoorDealer.sealCardTransfer(
            roomId = roomId,
            matchId = sm.state.matchId,
            roundIndex = 1,
            passSeq = 1,
            recipientPlayerId = PlayerId("p1"),
            entry = cardToPass,
            recipientHpkeKey = pubKeys.getValue(PlayerId("p1")),
            sealerHook = sealer
        ).getOrThrow()
        assertFalse(ct.toString(Charsets.ISO_8859_1).contains(cardToPass.cardCode))
        val openedByP1 = DastehJoorDealer.openCardTransfer(
            roomId, sm.state.matchId, 1, 1, PlayerId("p1"), ct, keyPairs.getValue(PlayerId("p1")), sealer
        ).getOrThrow()
        assertEquals(cardToPass, openedByP1)
        val openedByP2 = DastehJoorDealer.openCardTransfer(
            roomId, sm.state.matchId, 1, 1, PlayerId("p2"), ct, keyPairs.getValue(PlayerId("p2")), sealer
        )
        assertTrue(openedByP2.isFailure)

        sm.applyCommand(
            ctx(PlayerId("p0"), 1_500L),
            ActionId("dj-s-${seq++}"),
            DastehJoorCommand.PassCard(PlayerId("p0"), 1, 0, cardToPass.slotRef, ct, 1_500L)
        )
        assertTrue(sm.state.redactedForViewer(PlayerId("p2")).lastTransferBySeq.isEmpty())
        assertEquals(1, sm.state.redactedForViewer(PlayerId("p1")).lastTransferBySeq.size)

        val tampered = p0Hand.mapIndexed { idx, e ->
            if (idx == 0) e.copy(salt = ByteArray(e.salt.size) { 0x00 }) else e
        }
        val badClaim = sm.applyCommand(
            ctx(PlayerId("p0"), 2_000L),
            ActionId("dj-s-${seq++}"),
            DastehJoorCommand.ClaimHand(PlayerId("p0"), 1, revealedEntries = tampered, isBluffDeclaration = true, nowLogicalMs = 2_000L)
        )
        assertTrue(badClaim is GameTransitionOutcome.Rejected)
    }
}
