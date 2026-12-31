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
import org.junit.Assert.assertTrue
import org.junit.Test

class DastehJoorLanLoopbackTest {

    @Test
    fun threePeerSealedLoopback_completesDealPassAndStaysConsistent() {
        val roomId = RoomId("lan-dj-loop")
        val sealer = HpkeHiddenStateSealerHook()
        val pids = listOf(PlayerId("p0"), PlayerId("p1"), PlayerId("p2"))
        val parts = pids.mapIndexed { idx, pid ->
            GameParticipantSnapshot(pid, "همتا $idx", (idx + 1).toLong(), ParticipantStatus.ACTIVE)
        }
        val kps = pids.associateWith { PrivatePayloadSealer.generateRecipientKeyPair() }
        val pubs = kps.mapValues { it.value.exportPublicKey() }
        val seed = ByteArray(32) { 99 }
        val config = DastehJoorConfig(totalRounds = 3, bluffEnabled = true)
        val nodes = pids.associateWith { DastehJoorStateMachine(config, parts, seed) }
        var seq = 1L

        fun broadcast(proposer: PlayerId, cmd: DastehJoorCommand, logicalMs: Long) {
            val env = DastehJoorWireCodec.encodeToEnvelope(cmd)
            val decoded = DastehJoorWireCodec.decodeFromEnvelope(env)
            val ctx = GameSessionContext(
                roomId = roomId,
                governanceMode = RoomGovernanceMode.PLAYER_HOST,
                humanHostPlayerId = pids[0],
                participants = parts.associateBy { it.playerId },
                logIndex = seq,
                logTerm = 1L,
                proposerPlayerId = proposer,
                consensusLogicalMs = logicalMs
            )
            val actId = ActionId("dj-lan-${seq++}")
            nodes.values.forEach { node ->
                val out = node.applyCommand(ctx, actId, decoded)
                assertTrue("Node rejected $decoded: $out", out is GameTransitionOutcome.Applied)
            }
        }

        val deal = DastehJoorDealer.generateAndSealDeal(
            roomId = roomId,
            matchId = nodes.getValue(pids[0]).state.matchId,
            config = config,
            matchSeed = seed,
            roundIndex = 1,
            deckEpoch = 1,
            seatOrder = pids,
            dealerPlayerId = pids[0],
            verifiedHpkeKeys = pubs,
            nowLogicalMs = 1_000L,
            sealerHook = sealer,
            random = CryptoSecureRandom()
        ).getOrThrow()
        broadcast(pids[0], deal.command, 1_000L)

        val p0Hand = DastehJoorDealer.openLocalInitialHand(
            roomId, nodes.getValue(pids[0]).state, pids[0], kps.getValue(pids[0]), sealer
        ).getOrThrow()
        val outgoing = p0Hand.first()
        val sealedTransfer = DastehJoorDealer.sealCardTransfer(
            roomId, nodes.getValue(pids[0]).state.matchId, 1, 1, pids[1], outgoing, pubs.getValue(pids[1]), sealer
        ).getOrThrow()
        broadcast(pids[0], DastehJoorCommand.PassCard(pids[0], 1, 0, outgoing.slotRef, sealedTransfer, 1_500L), 1_500L)

        val received = DastehJoorDealer.openCardTransfer(
            roomId, nodes.getValue(pids[1]).state.matchId, 1, 1, pids[1], sealedTransfer, kps.getValue(pids[1]), sealer
        ).getOrThrow()
        assertEquals(outgoing.cardCode, received.cardCode)
        assertEquals(nodes.getValue(pids[0]).state.sequenceNumber, nodes.getValue(pids[2]).state.sequenceNumber)
        assertEquals(1, nodes.getValue(pids[2]).state.passSeq)
    }
}
