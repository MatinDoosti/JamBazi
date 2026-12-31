package com.example.game.dastehjoor

import com.example.game.carddeck.DeckSlotRef
import com.example.game.core.GameParticipantSnapshot
import com.example.game.core.GameSessionContext
import com.example.game.core.GameTransitionOutcome
import com.example.governance.ParticipantStatus
import com.example.governance.PlayerId
import com.example.governance.RoomGovernanceMode
import com.example.governance.RoomId
import com.example.raft.model.ActionId
import com.example.security.SecurityRandom
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DastehJoorStateMachineTest {

    private val roomId = RoomId("room-dj-test")
    private val seed = ByteArray(32) { (it + 7).toByte() }
    private var seq = 1L

    private fun players(count: Int): List<GameParticipantSnapshot> =
        (0 until count).map {
            GameParticipantSnapshot(
                playerId = PlayerId("p$it"),
                displayName = "بازیکن $it",
                joinOrder = (it + 1).toLong(),
                status = ParticipantStatus.ACTIVE
            )
        }

    private fun ctx(proposer: PlayerId, logicalMs: Long, parts: List<GameParticipantSnapshot>) =
        GameSessionContext(
            roomId = roomId,
            governanceMode = RoomGovernanceMode.PLAYER_HOST,
            humanHostPlayerId = parts.firstOrNull()?.playerId,
            participants = parts.associateBy { it.playerId },
            logIndex = seq,
            logTerm = 1L,
            proposerPlayerId = proposer,
            consensusLogicalMs = logicalMs
        )

    private fun apply(sm: DastehJoorStateMachine, proposer: PlayerId, logicalMs: Long, parts: List<GameParticipantSnapshot>, cmd: DastehJoorCommand) =
        sm.applyCommand(ctx(proposer, logicalMs, parts), ActionId("dj-t-${seq++}"), cmd)

    private fun cardInst(slotIdx: Int, cat: DastehJoorCategory, variant: Int = 0, seq: Int = 0) =
        DastehJoorCardInstance(
            slotRef = DeckSlotRef(1, slotIdx),
            card = DastehJoorCategoryCatalog.resolveCard("${cat.id}:$variant"),
            receivedAtPassSeq = seq
        )

    @Test
    fun officialScoring_matchesFormulaFor3_4_5_8Players() {
        assertEquals(listOf(3, 1, 0), (0..2).map { DastehJoorStateMachine.officialScoreForRank(3, it) })
        assertEquals(listOf(4, 2, 1, 0), (0..3).map { DastehJoorStateMachine.officialScoreForRank(4, it) })
        assertEquals(listOf(5, 3, 2, 1, 0), (0..4).map { DastehJoorStateMachine.officialScoreForRank(5, it) })
        assertEquals(listOf(8, 6, 5, 4, 3, 2, 1, 0), (0..7).map { DastehJoorStateMachine.officialScoreForRank(8, it) })
    }

    @Test
    fun redeal_neverProducesStartingFourOfAKind() {
        val parts = players(4)
        val cats = DastehJoorCategoryCatalog.builtInCategories.take(4)
        val raw = DastehJoorCategoryCatalog.buildDeckCodes(cats)
        val badRng = object : SecurityRandom {
            override fun nextBytes(size: Int): ByteArray = ByteArray(size) { 0 }
        }
        val (shuffled, attempts) = DastehJoorDealer.shuffleWithoutStartingFourOfAKind(
            seatOrder = parts.map { it.playerId },
            rawCodes = raw,
            random = badRng
        )
        assertTrue(attempts <= DastehJoorConstants.MAX_REDEAL_ATTEMPTS)
        val hands = parts.map { it.playerId }.associateWith { mutableListOf<String>() }
        shuffled.forEachIndexed { idx, code -> hands.getValue(parts[idx % 4].playerId).add(code) }
        assertFalse(DastehJoorDealer.hasAnyStartingFourOfAKind(hands))
    }

    @Test
    fun antiPingPong_rejectsPassingBackJustReceivedCard() {
        val parts = players(3)
        val cats = DastehJoorCategoryCatalog.builtInCategories.take(3)
        val sm = DastehJoorStateMachine(DastehJoorConfig(), parts, seed)
        val hands = mapOf(
            PlayerId("p0") to listOf(cardInst(0, cats[0], 0), cardInst(1, cats[0], 1), cardInst(2, cats[1], 0), cardInst(3, cats[2], 0)),
            PlayerId("p1") to listOf(cardInst(4, cats[1], 1), cardInst(5, cats[1], 2), cardInst(6, cats[0], 2), cardInst(7, cats[2], 1)),
            PlayerId("p2") to listOf(cardInst(8, cats[2], 2), cardInst(9, cats[2], 3), cardInst(10, cats[0], 3), cardInst(11, cats[1], 3))
        )
        assertTrue(apply(sm, PlayerId("p0"), 100L, parts, DastehJoorCommand.CommitLocalDeal(1, 1, 0, parts.map { it.playerId }, cats.map { it.id }, hands, 100L)) is GameTransitionOutcome.Applied)
        assertTrue(apply(sm, PlayerId("p0"), 200L, parts, DastehJoorCommand.PassCard(PlayerId("p0"), 1, 0, DeckSlotRef(1, 3), nowLogicalMs = 200L)) is GameTransitionOutcome.Applied)
        assertTrue(apply(sm, PlayerId("p1"), 300L, parts, DastehJoorCommand.PassCard(PlayerId("p1"), 1, 1, DeckSlotRef(1, 3), nowLogicalMs = 300L)) is GameTransitionOutcome.Rejected)
        assertTrue(apply(sm, PlayerId("p1"), 350L, parts, DastehJoorCommand.PassCard(PlayerId("p1"), 1, 1, DeckSlotRef(1, 4), nowLogicalMs = 350L)) is GameTransitionOutcome.Applied)
    }

    @Test
    fun timeoutAutoPass_passesOldestValidCard() {
        val parts = players(3)
        val cats = DastehJoorCategoryCatalog.builtInCategories.take(3)
        val sm = DastehJoorStateMachine(DastehJoorConfig(turnTimerSec = 10), parts, seed)
        val hands = mapOf(
            PlayerId("p0") to listOf(cardInst(0, cats[0], 0), cardInst(1, cats[1], 0), cardInst(2, cats[2], 0), cardInst(3, cats[0], 1)),
            PlayerId("p1") to listOf(cardInst(4, cats[1], 1), cardInst(5, cats[1], 2), cardInst(6, cats[0], 2), cardInst(7, cats[2], 1)),
            PlayerId("p2") to listOf(cardInst(8, cats[2], 2), cardInst(9, cats[2], 3), cardInst(10, cats[0], 3), cardInst(11, cats[1], 3))
        )
        apply(sm, PlayerId("p0"), 1_000L, parts, DastehJoorCommand.CommitLocalDeal(1, 1, 0, parts.map { it.playerId }, cats.map { it.id }, hands, 1_000L))
        assertTrue(apply(sm, PlayerId("p0"), 9_000L, parts, DastehJoorCommand.AutoPassOnTimeout(0, 9_000L)) is GameTransitionOutcome.Rejected)
        assertTrue(apply(sm, PlayerId("p0"), 11_000L, parts, DastehJoorCommand.AutoPassOnTimeout(0, 11_000L)) is GameTransitionOutcome.Applied)
        assertEquals(DeckSlotRef(1, 0), sm.state.lastReceivedSlotByPlayer[PlayerId("p1")])
    }

    @Test
    fun fastSimultaneousMode_rotatesAtomicallyWhenAllLock() {
        val parts = players(3)
        val cats = DastehJoorCategoryCatalog.builtInCategories.take(3)
        val sm = DastehJoorStateMachine(DastehJoorConfig(mode = DastehJoorMode.FAST_SIMULTANEOUS), parts, seed)
        val hands = mapOf(
            PlayerId("p0") to listOf(cardInst(0, cats[0], 0), cardInst(1, cats[1], 0), cardInst(2, cats[2], 0), cardInst(3, cats[0], 1)),
            PlayerId("p1") to listOf(cardInst(4, cats[1], 1), cardInst(5, cats[1], 2), cardInst(6, cats[0], 2), cardInst(7, cats[2], 1)),
            PlayerId("p2") to listOf(cardInst(8, cats[2], 2), cardInst(9, cats[2], 3), cardInst(10, cats[0], 3), cardInst(11, cats[1], 3))
        )
        apply(sm, PlayerId("p0"), 100L, parts, DastehJoorCommand.CommitLocalDeal(1, 1, 0, parts.map { it.playerId }, cats.map { it.id }, hands, 100L))
        apply(sm, PlayerId("p0"), 200L, parts, DastehJoorCommand.SubmitSimultaneousPass(PlayerId("p0"), 1, 0, DeckSlotRef(1, 0), nowLogicalMs = 200L))
        apply(sm, PlayerId("p1"), 250L, parts, DastehJoorCommand.SubmitSimultaneousPass(PlayerId("p1"), 1, 0, DeckSlotRef(1, 4), nowLogicalMs = 250L))
        assertEquals(0, sm.state.passSeq)
        apply(sm, PlayerId("p2"), 300L, parts, DastehJoorCommand.SubmitSimultaneousPass(PlayerId("p2"), 1, 0, DeckSlotRef(1, 8), nowLogicalMs = 300L))
        assertEquals(1, sm.state.passSeq)
        assertTrue(sm.state.pendingSimultaneousPasses.isEmpty())
        parts.forEach { assertEquals(4, sm.state.handSlotRefsByPlayer[it.playerId]?.size) }
        assertTrue(DeckSlotRef(1, 0) in sm.state.handSlotRefsByPlayer[PlayerId("p1")].orEmpty())
        assertTrue(DeckSlotRef(1, 4) in sm.state.handSlotRefsByPlayer[PlayerId("p2")].orEmpty())
        assertTrue(DeckSlotRef(1, 8) in sm.state.handSlotRefsByPlayer[PlayerId("p0")].orEmpty())
    }

    @Test
    fun antiCheatReactionBounds_flagsSuspiciousFastAndClampsDrift() {
        val parts = players(4)
        val cats = DastehJoorCategoryCatalog.builtInCategories.take(4)
        val sm = DastehJoorStateMachine(DastehJoorConfig(), parts, seed)
        val hands = mapOf(
            PlayerId("p0") to listOf(cardInst(0, cats[0], 0), cardInst(1, cats[0], 1), cardInst(2, cats[0], 2), cardInst(3, cats[0], 3)),
            PlayerId("p1") to listOf(cardInst(4, cats[1], 0), cardInst(5, cats[1], 1), cardInst(6, cats[2], 0), cardInst(7, cats[3], 0)),
            PlayerId("p2") to listOf(cardInst(8, cats[2], 1), cardInst(9, cats[2], 2), cardInst(10, cats[1], 2), cardInst(11, cats[3], 1)),
            PlayerId("p3") to listOf(cardInst(12, cats[3], 2), cardInst(13, cats[3], 3), cardInst(14, cats[1], 3), cardInst(15, cats[2], 3))
        )
        apply(sm, PlayerId("p0"), 1_000L, parts, DastehJoorCommand.CommitLocalDeal(1, 1, 0, parts.map { it.playerId }, cats.map { it.id }, hands, 1_000L))
        apply(sm, PlayerId("p0"), 2_000L, parts, DastehJoorCommand.ClaimHand(PlayerId("p0"), 1, nowLogicalMs = 2_000L))
        apply(sm, PlayerId("p1"), 2_050L, parts, DastehJoorCommand.SlapHand(PlayerId("p1"), 1, 40L, nowLogicalMs = 2_050L))
        apply(sm, PlayerId("p3"), 2_420L, parts, DastehJoorCommand.SlapHand(PlayerId("p3"), 1, 390L, nowLogicalMs = 2_420L))
        apply(sm, PlayerId("p2"), 6_000L, parts, DastehJoorCommand.SlapHand(PlayerId("p2"), 1, 81L, nowLogicalMs = 6_000L))

        val res = requireNotNull(sm.state.lastRoundResult)
        assertEquals(listOf(PlayerId("p0"), PlayerId("p3"), PlayerId("p2"), PlayerId("p1")), res.finishOrder)
        assertEquals(listOf(PlayerId("p1")), res.suspiciousPlayers)
        assertEquals(4, res.pointDeltasByPlayer[PlayerId("p0")])
        assertEquals(2, res.pointDeltasByPlayer[PlayerId("p3")])
        assertEquals(1, res.pointDeltasByPlayer[PlayerId("p2")])
        assertEquals(0, res.pointDeltasByPlayer[PlayerId("p1")])
    }

    @Test
    fun bluffMode_penalizesFooledPlayersAndSelfBurnsWhenZeroFooled() {
        val parts = players(3)
        val cats = DastehJoorCategoryCatalog.builtInCategories.take(3)
        val sm = DastehJoorStateMachine(DastehJoorConfig(bluffEnabled = true), parts, seed)
        val hands = mapOf(
            PlayerId("p0") to listOf(cardInst(0, cats[0], 0), cardInst(1, cats[1], 0), cardInst(2, cats[2], 0), cardInst(3, cats[0], 1)),
            PlayerId("p1") to listOf(cardInst(4, cats[1], 1), cardInst(5, cats[1], 2), cardInst(6, cats[0], 2), cardInst(7, cats[2], 1)),
            PlayerId("p2") to listOf(cardInst(8, cats[2], 2), cardInst(9, cats[2], 3), cardInst(10, cats[0], 3), cardInst(11, cats[1], 3))
        )
        apply(sm, PlayerId("p0"), 100L, parts, DastehJoorCommand.CommitLocalDeal(1, 1, 0, parts.map { it.playerId }, cats.map { it.id }, hands, 100L))
        apply(sm, PlayerId("p0"), 500L, parts, DastehJoorCommand.ClaimHand(PlayerId("p0"), 1, isBluffDeclaration = true, nowLogicalMs = 500L))
        apply(sm, PlayerId("p1"), 800L, parts, DastehJoorCommand.SlapHand(PlayerId("p1"), 1, 300L, nowLogicalMs = 800L))
        apply(sm, PlayerId("p0"), 4_100L, parts, DastehJoorCommand.ResolveSlapRace(1, nowLogicalMs = 4_100L))
        assertEquals(DastehJoorPhase.BLUFF_RESOLVE, sm.state.phase)
        assertEquals(0, sm.state.scoresByPlayer[PlayerId("p0")])
        assertEquals(-1, sm.state.scoresByPlayer[PlayerId("p1")])
        assertEquals(0, sm.state.scoresByPlayer[PlayerId("p2")])

        apply(sm, PlayerId("p0"), 4_500L, parts, DastehJoorCommand.ResumeAfterBluffReveal(1, nowLogicalMs = 4_500L))
        apply(sm, PlayerId("p0"), 5_000L, parts, DastehJoorCommand.ClaimHand(PlayerId("p0"), 1, isBluffDeclaration = true, nowLogicalMs = 5_000L))
        apply(sm, PlayerId("p0"), 9_000L, parts, DastehJoorCommand.ResolveSlapRace(2, nowLogicalMs = 9_000L))
        assertEquals(-1, sm.state.scoresByPlayer[PlayerId("p0")])
    }
}
