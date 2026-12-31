package com.example.game.takhtehgachi

import com.example.game.core.GameParticipantSnapshot
import com.example.game.core.GameSessionContext
import com.example.game.core.GameTransitionOutcome
import com.example.governance.ParticipantStatus
import com.example.governance.PlayerId
import com.example.governance.RoomGovernanceMode
import com.example.governance.RoomId
import com.example.raft.model.ActionId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TakhtehGachiStateMachineTest {

    private fun players(n: Int): List<GameParticipantSnapshot> = (1..n).map { i ->
        GameParticipantSnapshot(PlayerId("p$i"), "بازیکن $i", i.toLong(), ParticipantStatus.ACTIVE)
    }

    private fun ctx(
        list: List<GameParticipantSnapshot>,
        proposer: PlayerId? = null,
        nowMs: Long = 1_000L
    ): GameSessionContext = GameSessionContext(
        roomId = RoomId("room-tg"),
        governanceMode = RoomGovernanceMode.PLAYER_HOST,
        humanHostPlayerId = list.first().playerId,
        participants = list.associateBy { it.playerId },
        logIndex = 1L,
        logTerm = 1L,
        proposerPlayerId = proposer,
        consensusLogicalMs = nowMs
    )

    @Test
    fun wordBank_hasAtLeast420UniqueCuratedPersianWords() {
        val all = TakhtehGachiWordBank.allBuiltInWords
        assertTrue("Expected >= 420 words, got ${all.size}", all.size >= 420)
        assertEquals("Word IDs must be unique", all.size, all.map { it.id }.toSet().size)
        assertTrue(all.all { it.textFa.isNotBlank() })
        val custom = TakhtehGachiConfig.parseCustomWords("قهوه جوش\nقهوه‌جوش\nکشتی نوح\nا")
        assertEquals(2, custom.size)
    }

    @Test
    fun teamMode_scoringStealWindowAndSwapPenaltyWorkFaithfully() {
        val ps = players(4)
        val sm = TakhtehGachiStateMachine(
            config = TakhtehGachiConfig(mode = TakhtehGachiMode.TEAM_LIVE, drawDurationSec = 90, turnsPerPlayer = 2),
            initialParticipants = ps,
            matchSeed = byteArrayOf(1, 2, 3, 4)
        )
        assertEquals(8, sm.state.totalTurnsPlanned) // 4 players * 2 turns

        val choices = listOf(
            TakhtehGachiWord("w1", "گربه", TakhtehGachiCategory.ANIMALS, TakhtehGachiDifficulty.EASY, listOf("پیشی")),
            TakhtehGachiWord("w2", "تلسکوپ", TakhtehGachiCategory.OBJECTS, TakhtehGachiDifficulty.MEDIUM),
            TakhtehGachiWord("w3", "شتر دیدی ندیدی", TakhtehGachiCategory.PROVERBS, TakhtehGachiDifficulty.HARD)
        )
        assertTrue(sm.applyCommand(ctx(ps), ActionId("c1"), TakhtehGachiCommand.CommitLocalWordChoices(1, choices)) is GameTransitionOutcome.Applied)
        assertTrue(sm.applyCommand(ctx(ps, PlayerId("p1")), ActionId("s1"), TakhtehGachiCommand.SelectWord(PlayerId("p1"), 1, 2, TakhtehGachiDifficulty.HARD, TakhtehGachiCategory.PROVERBS)) is GameTransitionOutcome.Applied)

        // Swap once -> -10s penalty; 2nd swap rejected
        val swapWord = TakhtehGachiWord("w4", "آتشفشان", TakhtehGachiCategory.PLACES, TakhtehGachiDifficulty.HARD)
        assertTrue(sm.applyCommand(ctx(ps, PlayerId("p1")), ActionId("sw1"), TakhtehGachiCommand.SwapWord(PlayerId("p1"), 1, TakhtehGachiDifficulty.HARD, TakhtehGachiCategory.PLACES, localReplacementWord = swapWord)) is GameTransitionOutcome.Applied)
        assertEquals(80_000L, sm.state.drawDurationEffectiveMs)
        assertTrue(sm.applyCommand(ctx(ps, PlayerId("p1")), ActionId("sw2"), TakhtehGachiCommand.SwapWord(PlayerId("p1"), 1, TakhtehGachiDifficulty.HARD, TakhtehGachiCategory.PLACES, localReplacementWord = swapWord)) is GameTransitionOutcome.Rejected)

        // Drawing timeout -> enters 10s steal window for opposite team (Team B = 1)
        assertTrue(sm.applyCommand(ctx(ps), ActionId("to1"), TakhtehGachiCommand.TimeoutPhase(1, TakhtehGachiPhase.DRAWING.ordinal)) is GameTransitionOutcome.Applied)
        assertEquals(TakhtehGachiPhase.STEAL_WINDOW, sm.state.phase)
        assertEquals(1, sm.state.stealTeamIndex)

        // Team B steals Hard word (+3 pts)
        assertTrue(sm.applyCommand(ctx(ps, PlayerId("p2")), ActionId("st1"), TakhtehGachiCommand.TeamStealGuess(PlayerId("p2"), 1, true, "آتشفشان")) is GameTransitionOutcome.Applied)
        assertEquals(3, sm.state.teamScores[1])
        assertEquals(TakhtehGachiTurnEndReason.TEAM_STOLEN, sm.state.lastTurnResult?.endReason)
    }

    @Test
    fun individualMode_scores10_8_6_5PlusDrawerBonusAndPreventsSpoilerLeaks() {
        val ps = players(5) // 1 drawer + 4 guessers
        val sm = TakhtehGachiStateMachine(
            config = TakhtehGachiConfig(mode = TakhtehGachiMode.INDIVIDUAL_TYPING, turnsPerPlayer = 1),
            initialParticipants = ps,
            matchSeed = byteArrayOf(7, 8, 9, 10)
        )
        val choices = listOf(
            TakhtehGachiWord("w1", "هندوانه", TakhtehGachiCategory.FOOD, TakhtehGachiDifficulty.EASY, listOf("هندونه")),
            TakhtehGachiWord("w2", "تلسکوپ", TakhtehGachiCategory.OBJECTS, TakhtehGachiDifficulty.MEDIUM),
            TakhtehGachiWord("w3", "کاسه داغ‌تر از آش", TakhtehGachiCategory.PROVERBS, TakhtehGachiDifficulty.HARD)
        )
        sm.applyCommand(ctx(ps), ActionId("c1"), TakhtehGachiCommand.CommitLocalWordChoices(1, choices))
        sm.applyCommand(ctx(ps, PlayerId("p1")), ActionId("s1"), TakhtehGachiCommand.SelectWord(PlayerId("p1"), 1, 0, TakhtehGachiDifficulty.EASY, TakhtehGachiCategory.FOOD))

        // Close guess MUST NEVER appear in public feed
        val closeRes = sm.applyCommand(ctx(ps, PlayerId("p2")), ActionId("g_close"), TakhtehGachiCommand.SubmitGuess(PlayerId("p2"), 1, "هندوان"))
        assertTrue(closeRes is GameTransitionOutcome.Applied && closeRes.summary.startsWith("CLOSE_PRIVATE"))
        assertFalse(sm.state.feedEvents.any { it.textFa.contains("هندوان") })

        // Exact guesses including synonym -> 10 / 8 / 6 / 5 + drawer +2 each (+8 total)
        sm.applyCommand(ctx(ps, PlayerId("p2")), ActionId("g1"), TakhtehGachiCommand.SubmitGuess(PlayerId("p2"), 1, "هندوانه"))
        sm.applyCommand(ctx(ps, PlayerId("p3")), ActionId("g2"), TakhtehGachiCommand.SubmitGuess(PlayerId("p3"), 1, "هندونه"))
        sm.applyCommand(ctx(ps, PlayerId("p4")), ActionId("g3"), TakhtehGachiCommand.SubmitGuess(PlayerId("p4"), 1, "هندوانه"))
        sm.applyCommand(ctx(ps, PlayerId("p5")), ActionId("g4"), TakhtehGachiCommand.SubmitGuess(PlayerId("p5"), 1, "هندوانه"))

        // Public feed must never contain the secret word
        assertFalse(sm.state.feedEvents.any { it.textFa.contains("هندوانه") || it.textFa.contains("هندونه") })
        assertEquals(10, sm.state.scoresByPlayer[PlayerId("p2")])
        assertEquals(8, sm.state.scoresByPlayer[PlayerId("p3")])
        assertEquals(6, sm.state.scoresByPlayer[PlayerId("p4")])
        assertEquals(5, sm.state.scoresByPlayer[PlayerId("p5")])
        assertEquals(8, sm.state.scoresByPlayer[PlayerId("p1")])
        assertEquals(TakhtehGachiPhase.TURN_RESULTS, sm.state.phase)
    }

    @Test
    fun cheatVote_annulsTurnOnMajorityAndAppliesOptionalProPenalty() {
        val ps = players(4) // 3 non-drawers -> majority is 2
        val sm = TakhtehGachiStateMachine(
            config = TakhtehGachiConfig(mode = TakhtehGachiMode.INDIVIDUAL_TYPING, cheatPenaltyMinusOne = true),
            initialParticipants = ps,
            matchSeed = byteArrayOf(9, 9, 9)
        )
        val choices = listOf(
            TakhtehGachiWord("w1", "چتر", TakhtehGachiCategory.OBJECTS, TakhtehGachiDifficulty.EASY),
            TakhtehGachiWord("w2", "کتاب", TakhtehGachiCategory.OBJECTS, TakhtehGachiDifficulty.MEDIUM),
            TakhtehGachiWord("w3", "ساعت", TakhtehGachiCategory.OBJECTS, TakhtehGachiDifficulty.HARD)
        )
        sm.applyCommand(ctx(ps), ActionId("c1"), TakhtehGachiCommand.CommitLocalWordChoices(1, choices))
        sm.applyCommand(ctx(ps, PlayerId("p1")), ActionId("s1"), TakhtehGachiCommand.SelectWord(PlayerId("p1"), 1, 0, TakhtehGachiDifficulty.EASY, TakhtehGachiCategory.OBJECTS))

        sm.applyCommand(ctx(ps, PlayerId("p2")), ActionId("v1"), TakhtehGachiCommand.CastCheatVote(PlayerId("p2"), 1))
        assertEquals(TakhtehGachiPhase.DRAWING, sm.state.phase)

        sm.applyCommand(ctx(ps, PlayerId("p3")), ActionId("v2"), TakhtehGachiCommand.CastCheatVote(PlayerId("p3"), 1))
        assertEquals(TakhtehGachiPhase.TURN_RESULTS, sm.state.phase)
        assertEquals(TakhtehGachiTurnEndReason.CHEAT_ANNULLED, sm.state.lastTurnResult?.endReason)
        assertEquals(-1, sm.state.scoresByPlayer[PlayerId("p1")])
    }

    @Test
    fun drawerDisconnectHandoff_preservesPartialIndividualPoints() {
        val ps = players(4)
        val sm = TakhtehGachiStateMachine(
            config = TakhtehGachiConfig(mode = TakhtehGachiMode.INDIVIDUAL_TYPING),
            initialParticipants = ps,
            matchSeed = byteArrayOf(4, 5, 6)
        )
        val choices = listOf(
            TakhtehGachiWord("w1", "شیر", TakhtehGachiCategory.ANIMALS, TakhtehGachiDifficulty.EASY),
            TakhtehGachiWord("w2", "عقاب", TakhtehGachiCategory.ANIMALS, TakhtehGachiDifficulty.MEDIUM),
            TakhtehGachiWord("w3", "دارکوب", TakhtehGachiCategory.ANIMALS, TakhtehGachiDifficulty.HARD)
        )
        sm.applyCommand(ctx(ps), ActionId("c1"), TakhtehGachiCommand.CommitLocalWordChoices(1, choices))
        sm.applyCommand(ctx(ps, PlayerId("p1")), ActionId("s1"), TakhtehGachiCommand.SelectWord(PlayerId("p1"), 1, 0, TakhtehGachiDifficulty.EASY, TakhtehGachiCategory.ANIMALS))
        sm.applyCommand(ctx(ps, PlayerId("p2")), ActionId("g1"), TakhtehGachiCommand.SubmitGuess(PlayerId("p2"), 1, "شیر"))

        sm.onParticipantStatusChanged(ctx(ps, nowMs = 5_000L), PlayerId("p1"), ParticipantStatus.LEFT)
        assertEquals(5_000L, sm.state.drawerDisconnectedAtLogicalMs)

        sm.applyCommand(ctx(ps, nowMs = 16_000L), ActionId("dh"), TakhtehGachiCommand.DisconnectHandoff(1, PlayerId("p1"), "شیر", 16_000L))
        assertEquals(TakhtehGachiPhase.TURN_RESULTS, sm.state.phase)
        assertEquals(TakhtehGachiTurnEndReason.DRAWER_DISCONNECTED, sm.state.lastTurnResult?.endReason)
        assertEquals(10, sm.state.scoresByPlayer[PlayerId("p2")])
        assertEquals(2, sm.state.scoresByPlayer[PlayerId("p1")])
    }
}
