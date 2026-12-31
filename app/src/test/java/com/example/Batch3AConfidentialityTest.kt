package com.example

import com.example.game.battleship.BattleshipCommand
import com.example.game.battleship.BattleshipGamePlugin
import com.example.game.battleship.BattleshipPhase
import com.example.game.battleship.BattleshipRulesConfig
import com.example.game.battleship.BattleshipRulesEngine
import com.example.game.battleship.BattleshipShipType
import com.example.game.battleship.BattleshipShotOutcome
import com.example.game.battleship.BattleshipStateMachine
import com.example.game.battleship.BattleshipVariant
import com.example.game.battleship.BattleshipWireCodec
import com.example.game.battleship.GridCell
import com.example.game.battleship.PlacedShip
import com.example.game.battleship.ShipOrientation
import com.example.game.battleship.ShotOutcomeEntry
import com.example.game.bluff.BluffCommand
import com.example.game.bluff.BluffDealGenerator
import com.example.game.bluff.BluffGamePlugin
import com.example.game.bluff.BluffPhase
import com.example.game.bluff.BluffRulesConfig
import com.example.game.bluff.BluffStateMachine
import com.example.game.bluff.BluffVariant
import com.example.game.bluff.BluffWireCodec
import com.example.game.carddeck.PlayingRank
import com.example.game.carddeck.SecretCardSlotEntry
import com.example.game.core.GameParticipantSnapshot
import com.example.game.core.GameSessionContext
import com.example.game.core.GameTransitionOutcome
import com.example.game.core.HiddenStateCommitHelper
import com.example.game.golyapooch.GolYaPoochCommand
import com.example.game.golyapooch.GolYaPoochGamePlugin
import com.example.game.golyapooch.GolYaPoochPhase
import com.example.game.golyapooch.GolYaPoochRulesConfig
import com.example.game.golyapooch.GolYaPoochRulesEngine
import com.example.game.golyapooch.GolYaPoochStateMachine
import com.example.game.golyapooch.GolYaPoochVariant
import com.example.game.golyapooch.GolYaPoochWireCodec
import com.example.game.kahroba.KahrobaCommand
import com.example.game.kahroba.KahrobaDeckDealer
import com.example.game.kahroba.KahrobaGamePlugin
import com.example.game.kahroba.KahrobaStateMachine
import com.example.game.kahroba.KahrobaVariant
import com.example.game.kahroba.KahrobaWireCodec
import com.example.game.pantomime.PantomimeBinaryCodec
import com.example.game.pantomime.PantomimeCategory
import com.example.game.pantomime.PantomimeCommand
import com.example.game.pantomime.PantomimeDifficulty
import com.example.game.pantomime.PantomimeGamePlugin
import com.example.game.pantomime.PantomimePhase
import com.example.game.pantomime.PantomimeRulesConfig
import com.example.game.pantomime.PantomimeStateMachine
import com.example.game.pantomime.PantomimeWordEntry
import com.example.game.pantomime.PantomimeWordSealer
import com.example.governance.ParticipantStatus
import com.example.governance.PlayerId
import com.example.governance.RoomGovernanceMode
import com.example.governance.RoomId
import com.example.raft.model.ActionId
import com.example.security.PrivatePayloadSealer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Batch3AConfidentialityTest {

    private fun p(id: String, name: String, order: Long) = GameParticipantSnapshot(
        playerId = PlayerId(id),
        displayName = name,
        joinOrder = order,
        status = ParticipantStatus.ACTIVE
    )

    private fun netCtx(roomId: String, host: PlayerId, parts: List<GameParticipantSnapshot>, proposer: PlayerId, idx: Long) =
        GameSessionContext(
            roomId = RoomId(roomId),
            governanceMode = RoomGovernanceMode.PLAYER_HOST,
            humanHostPlayerId = host,
            participants = parts.associateBy { it.playerId },
            logIndex = idx,
            logTerm = 1L,
            proposerPlayerId = proposer,
            consensusLogicalMs = idx * 1_000L
        )

    @Test
    fun allFiveHiddenInfoPlugins_declareRequiresPrivateSealingWithHpkeHook() {
        val plugins = listOf(
            BattleshipGamePlugin(),
            GolYaPoochGamePlugin(),
            BluffGamePlugin(),
            PantomimeGamePlugin(),
            KahrobaGamePlugin()
        )
        for (plugin in plugins) {
            assertTrue("${plugin.metadata.id} must declare requiresPrivateSealing=true", plugin.descriptor.requiresPrivateSealing)
            assertTrue("${plugin.metadata.id} must enable HPKE sealer hook", plugin.hiddenStateSealerHook.isSealingEnabled)
        }
    }

    @Test
    fun battleship_commitRevealPreventsWireLeak_rejectsPlaintextNetworkPlacement_andDetectsLyingDefender() {
        val p1 = p("p1", "الف", 1L)
        val p2 = p("p2", "ب", 2L)
        val roomId = RoomId("room-bs-3a")
        val cfg = BattleshipRulesConfig(variant = BattleshipVariant.QUICK_8X8, noAdjacentShips = true)
        val sm = BattleshipStateMachine(cfg, listOf(p1, p2), matchSeed = byteArrayOf(1, 2, 3, 4), matchId = "bs-3a")

        val fleet1 = BattleshipRulesEngine.generateRandomFleet(cfg, kotlin.random.Random(101L))
        val fleet2 = BattleshipRulesEngine.generateRandomFleet(cfg, kotlin.random.Random(202L))
        val salt1 = HiddenStateCommitHelper.generateSalt()
        val salt2 = HiddenStateCommitHelper.generateSalt()

        // Networked plaintext SubmitPlacement MUST be rejected!
        val plainReject = sm.applyCommand(
            netCtx(roomId.value, p1.playerId, listOf(p1, p2), p1.playerId, 1L),
            ActionId("bs-plain"),
            BattleshipCommand.SubmitPlacement(fleet1, 100L)
        )
        assertEquals(GameTransitionOutcome.Rejected("COMMIT_PLACEMENT_REQUIRED_ON_NETWORK"), plainReject)

        val commit1 = BattleshipRulesEngine.buildPlacementCommitment(roomId, "bs-3a", p1.playerId, fleet1, salt1)
        val commit2 = BattleshipRulesEngine.buildPlacementCommitment(roomId, "bs-3a", p2.playerId, fleet2, salt2)
        val wire1 = BattleshipWireCodec.encodePayload(BattleshipCommand.CommitPlacement(commit1, 100L))
        assertEquals(BattleshipCommand.CommitPlacement(commit1, 100L), BattleshipWireCodec.decodePayload(wire1))

        assertTrue(sm.applyCommand(netCtx(roomId.value, p1.playerId, listOf(p1, p2), p1.playerId, 2L), ActionId("bs-c1"), BattleshipCommand.CommitPlacement(commit1, 100L)) is GameTransitionOutcome.Applied)
        assertTrue(sm.applyCommand(netCtx(roomId.value, p1.playerId, listOf(p1, p2), p2.playerId, 3L), ActionId("bs-c2"), BattleshipCommand.CommitPlacement(commit2, 200L)) is GameTransitionOutcome.Applied)
        assertEquals(BattleshipPhase.BATTLE, sm.state.phase)
        assertTrue(sm.state.boardOf(p1.playerId).ships.isEmpty())
        assertTrue(sm.state.boardOf(p2.playerId).ships.isEmpty())

        // Attacker fires at a cell occupied by defender's first ship; defender LIES and claims MISS!
        val attacker = sm.state.activePlayerId
        val defender = sm.state.opponentOf(attacker)!!
        val defFleet = if (defender == p1.playerId) fleet1 else fleet2
        val defSalt = if (defender == p1.playerId) salt1 else salt2
        val targetCell = defFleet.first().cells().first()

        assertTrue(sm.applyCommand(netCtx(roomId.value, p1.playerId, listOf(p1, p2), attacker, 4L), ActionId("bs-fire"), BattleshipCommand.FireShot(targetCell.row, targetCell.col, 300L)) is GameTransitionOutcome.Applied)
        assertTrue(sm.applyCommand(netCtx(roomId.value, p1.playerId, listOf(p1, p2), defender, 5L), ActionId("bs-lie"), BattleshipCommand.RespondShot(listOf(ShotOutcomeEntry(targetCell, BattleshipShotOutcome.MISS)), nowLogicalMs = 400L)) is GameTransitionOutcome.Applied)

        // End match via resignation, then verify RevealFleet catches the lied MISS and awards win to attacker!
        assertTrue(sm.applyCommand(netCtx(roomId.value, p1.playerId, listOf(p1, p2), attacker, 6L), ActionId("bs-res"), BattleshipCommand.Resign(500L)) is GameTransitionOutcome.Applied)
        val cheatRes = sm.applyCommand(
            netCtx(roomId.value, p1.playerId, listOf(p1, p2), defender, 7L),
            ActionId("bs-rev-bad"),
            BattleshipCommand.RevealFleet(defFleet, defSalt, 600L)
        )
        assertTrue(cheatRes is GameTransitionOutcome.Rejected)
        assertTrue((cheatRes as GameTransitionOutcome.Rejected).reason.contains("SHOT_HISTORY_MISMATCH"))
        assertTrue(sm.state.boardOf(defender).cheatingDetected)
        assertEquals(attacker, sm.state.winnerPlayerId)
    }

    @Test
    fun golYaPooch_commitRevealHidesGol_blocksPlaintextHide_andDetectsTamperedReveal() {
        val p1 = p("p1", "الف", 1L)
        val p2 = p("p2", "ب", 2L)
        val roomId = RoomId("room-gp-3a")
        val sm = GolYaPoochStateMachine(GolYaPoochRulesConfig(GolYaPoochVariant.CLASSIC_DUEL_4), listOf(p1, p2), ByteArray(8), matchId = "gp-3a")
        val hider = sm.state.hiderPlayerId
        val guesser = sm.state.guesserPlayerId

        // Plaintext HideGol rejected on network.
        val plainReject = sm.applyCommand(
            netCtx(roomId.value, p1.playerId, listOf(p1, p2), hider, 1L),
            ActionId("gp-plain"),
            GolYaPoochCommand.HideGol(0, 100L)
        )
        assertEquals(GameTransitionOutcome.Rejected("COMMIT_HIDE_REQUIRED_ON_NETWORK"), plainReject)

        val salt = HiddenStateCommitHelper.generateSalt()
        val commit = GolYaPoochRulesEngine.buildGolCommitment(roomId, "gp-3a", 1, hider, handIndex = 1, isShahGol = false, salt = salt)
        val wire = GolYaPoochWireCodec.encodePayload(GolYaPoochCommand.CommitHideGol(commit, 100L))
        assertEquals(GolYaPoochCommand.CommitHideGol(commit, 100L), GolYaPoochWireCodec.decodePayload(wire))

        assertTrue(sm.applyCommand(netCtx(roomId.value, p1.playerId, listOf(p1, p2), hider, 2L), ActionId("gp-c"), GolYaPoochCommand.CommitHideGol(commit, 100L)) is GameTransitionOutcome.Applied)
        assertNull("hiddenGolHandIndex must stay null in Raft before reveal!", sm.state.hiddenGolHandIndex)

        assertTrue(sm.applyCommand(netCtx(roomId.value, p1.playerId, listOf(p1, p2), guesser, 3L), ActionId("gp-g"), GolYaPoochCommand.GuessGol(0, false, 200L)) is GameTransitionOutcome.Applied)
        assertEquals(GolYaPoochPhase.AWAITING_REVEAL, sm.state.phase)

        // Tampered reveal (claiming hand 0 instead of committed hand 1) -> caught & guessing team wins!
        val cheat = sm.applyCommand(
            netCtx(roomId.value, p1.playerId, listOf(p1, p2), hider, 4L),
            ActionId("gp-rev-bad"),
            GolYaPoochCommand.RevealGol(handIndex = 0, isShahGol = false, salt = salt, nowLogicalMs = 300L)
        )
        assertTrue(cheat is GameTransitionOutcome.Rejected)
        assertEquals(GolYaPoochPhase.MATCH_FINISHED, sm.state.phase)
        assertEquals(hider, sm.state.cheatDetectedPlayerId)
        assertEquals(sm.state.guessingTeam, sm.state.winnerTeam)
    }

    @Test
    fun bluff_hpkeSealedDealUniformCiphertext_noPlaintextCards_andTamperedBatchRejected() {
        val p1 = p("p1", "الف", 1L)
        val p2 = p("p2", "ب", 2L)
        val roomId = RoomId("room-bluff-3a")
        val kp1 = PrivatePayloadSealer.generateRecipientKeyPair()
        val kp2 = PrivatePayloadSealer.generateRecipientKeyPair()
        val keys = mapOf(p1.playerId to kp1.exportPublicKey(), p2.playerId to kp2.exportPublicKey())

        val deal = BluffDealGenerator.generateAndSealDeal(
            roomId = roomId,
            matchId = "bluff-3a",
            variant = BluffVariant.FAST_32_DECK,
            seatOrder = listOf(p1.playerId, p2.playerId),
            dealerPlayerId = p1.playerId,
            verifiedHpkeKeys = keys,
            nowLogicalMs = 100L
        ).getOrThrow()

        // Fixed-length block padding -> identical ciphertext length for both players!
        val ct1 = deal.command.sealedInitialHandsByPlayer.getValue(p1.playerId)
        val ct2 = deal.command.sealedInitialHandsByPlayer.getValue(p2.playerId)
        assertEquals("Bluff HPKE ciphertexts must have uniform length", ct1.size, ct2.size)

        val encodedDeal = BluffWireCodec.encodePayload(deal.command)
        val decodedDeal = BluffWireCodec.decodePayload(encodedDeal) as BluffCommand.CommitSealedDeal
        assertEquals(deal.command.slotCommitments.size, decodedDeal.slotCommitments.size)

        val sm = BluffStateMachine(BluffRulesConfig(BluffVariant.FAST_32_DECK), listOf(p1, p2), ByteArray(8), matchId = "bluff-3a")
        assertTrue(sm.applyCommand(netCtx(roomId.value, p1.playerId, listOf(p1, p2), p1.playerId, 1L), ActionId("bl-deal"), decodedDeal) is GameTransitionOutcome.Applied)
        assertTrue(sm.state.hands.values.all { it.isEmpty() })

        val active = sm.state.activePlayerId
        val activeKp = if (active == p1.playerId) kp1 else kp2
        val localEntries = BluffDealGenerator.openLocalInitialHand(roomId, sm.state, active, activeKp).getOrThrow()
        assertEquals(16, localEntries.size)

        // Plaintext PlayClaim must be rejected in sealed mode!
        assertTrue(sm.applyCommand(netCtx(roomId.value, p1.playerId, listOf(p1, p2), active, 2L), ActionId("bl-plain"), BluffCommand.PlayClaim(listOf(localEntries.first().cardCode), PlayingRank.ACE, 200L)) is GameTransitionOutcome.Rejected)

        val playedEntry = localEntries.first()
        val batchHash = BluffDealGenerator.computeBatchCommitment(roomId, "bluff-3a", 1, active, listOf(playedEntry.slotRef), sm.state.slotCommitments)
        assertTrue(sm.applyCommand(netCtx(roomId.value, p1.playerId, listOf(p1, p2), active, 3L), ActionId("bl-play"), BluffCommand.PlaySealedClaim(listOf(playedEntry.slotRef), PlayingRank.ACE, batchHash, 300L)) is GameTransitionOutcome.Applied)
        assertTrue(sm.state.centerPile.isEmpty())
        assertEquals(1, sm.state.centerPileCount)

        val challenger = sm.state.activePlayerId
        assertTrue(sm.applyCommand(netCtx(roomId.value, p1.playerId, listOf(p1, p2), challenger, 4L), ActionId("bl-call"), BluffCommand.CallBluff(400L)) is GameTransitionOutcome.Applied)
        assertEquals(BluffPhase.CHALLENGE_REVEAL_PENDING, sm.state.phase)

        // Forged reveal card rejected!
        val forged = SecretCardSlotEntry(playedEntry.deckEpoch, playedEntry.slotIndex, if (playedEntry.cardCode == "AS") "KS" else "AS", playedEntry.salt)
        val badRev = sm.applyCommand(netCtx(roomId.value, p1.playerId, listOf(p1, p2), active, 5L), ActionId("bl-rev-bad"), BluffCommand.RevealChallengedBatch(listOf(forged), 500L))
        assertTrue(badRev is GameTransitionOutcome.Rejected)
        assertTrue((badRev as GameTransitionOutcome.Rejected).reason.contains("COMMITMENT_MISMATCH"))

        // Authentic reveal passes and moves to CHALLENGE_REVEAL!
        val goodRev = sm.applyCommand(netCtx(roomId.value, p1.playerId, listOf(p1, p2), active, 6L), ActionId("bl-rev-ok"), BluffCommand.RevealChallengedBatch(listOf(playedEntry), 600L))
        assertTrue(goodRev is GameTransitionOutcome.Applied)
        assertEquals(BluffPhase.CHALLENGE_REVEAL, sm.state.phase)
    }

    @Test
    fun pantomime_fixedLengthWordSealing_noPlaintextLeak_andCommitmentVerified() {
        val parts = listOf(p("p1", "الف", 1L), p("p2", "ب", 2L), p("p3", "ج", 3L), p("p4", "د", 4L))
        val roomId = RoomId("room-pm-3a")
        val kpShort = PrivatePayloadSealer.generateRecipientKeyPair()
        val shortWord = PantomimeWordEntry(id = "w1", category = PantomimeCategory.GENERAL_OBJECTS, difficulty = PantomimeDifficulty.EASY, textFa = "آب")
        val longWord = PantomimeWordEntry(id = "w2", category = PantomimeCategory.GENERAL_OBJECTS, difficulty = PantomimeDifficulty.HARD, textFa = "آب در کوزه و ما تشنه‌لبان می‌گردیم")

        val pkgShort = PantomimeWordSealer.sealExplicitWord(roomId, "pm-3a", 1, 0, parts[0].playerId, parts[0].playerId, kpShort.exportPublicKey(), shortWord, 100L).getOrThrow()
        val pkgLong = PantomimeWordSealer.sealExplicitWord(roomId, "pm-3a", 1, 0, parts[0].playerId, parts[0].playerId, kpShort.exportPublicKey(), longWord, 100L).getOrThrow()
        assertEquals("Pantomime HPKE ciphertext must be uniform fixed-length!", pkgShort.sealedWordCiphertext.size, pkgLong.sealedWordCiphertext.size)

        val sm = PantomimeStateMachine(PantomimeRulesConfig(roundsPerTeam = 2, teamCount = 2), parts, byteArrayOf(5, 6, 7, 8))
        assertTrue(sm.applyCommand(netCtx(roomId.value, parts[0].playerId, parts, parts[0].playerId, 1L), ActionId("pm-start"), PantomimeCommand.StartMatch(parts[0].playerId, 10L)) is GameTransitionOutcome.Applied)

        val actor = sm.state.activeActorPlayerId!!
        val actorKp = PrivatePayloadSealer.generateRecipientKeyPair()
        val pkg = PantomimeWordSealer.sealExplicitWord(roomId, sm.state.matchId, sm.state.turnNumber, 0, parts[0].playerId, actor, actorKp.exportPublicKey(), longWord, 20L).getOrThrow()

        val wireBytes = PantomimeBinaryCodec.encodePayload(pkg.command)
        assertFalse("Wire bytes must NOT contain plaintext Persian word!", String(wireBytes, Charsets.UTF_8).contains(longWord.textFa))

        // Plaintext word draw must be rejected on network!
        val plainRej = sm.applyCommand(netCtx(roomId.value, parts[0].playerId, parts, actor, 2L), ActionId("pm-plain"), PantomimeCommand.SelectCategoryAndDifficulty(actor, PantomimeCategory.GENERAL_OBJECTS, PantomimeDifficulty.HARD, 20L))
        assertEquals(GameTransitionOutcome.Rejected("SEALED_WORD_REQUIRED_ON_NETWORK"), plainRej)

        assertTrue(sm.applyCommand(netCtx(roomId.value, parts[0].playerId, parts, parts[0].playerId, 3L), ActionId("pm-seal"), pkg.command) is GameTransitionOutcome.Applied)
        assertNull("Public state must keep currentWord=null!", sm.state.currentWord)

        // Only the actor can decrypt the word!
        val opened = PantomimeWordSealer.openWordForActor(roomId, sm.state, actor, actorKp).getOrThrow()
        assertEquals(longWord.textFa, opened.first.textFa)

        assertTrue(sm.applyCommand(netCtx(roomId.value, parts[0].playerId, parts, actor, 4L), ActionId("pm-go"), PantomimeCommand.StartActingTimer(actor, 30L)) is GameTransitionOutcome.Applied)
        val oppJudge = parts.first { sm.state.seats[it.playerId]?.teamId != sm.state.activeTeam?.teamId }.playerId
        assertTrue(sm.applyCommand(netCtx(roomId.value, parts[0].playerId, parts, oppJudge, 5L), ActionId("pm-ok"), PantomimeCommand.MarkWordGuessed(oppJudge, 40L)) is GameTransitionOutcome.Applied)
        assertEquals(PantomimePhase.TURN_SUMMARY, sm.state.phase)

        val badRev = sm.applyCommand(netCtx(roomId.value, parts[0].playerId, parts, actor, 6L), ActionId("pm-rev-bad"), PantomimeCommand.RevealTurnWord(actor, "w2", "تقلب", pkg.salt, 50L))
        assertEquals(GameTransitionOutcome.Rejected("WORD_COMMITMENT_MISMATCH"), badRev)

        val goodRev = sm.applyCommand(netCtx(roomId.value, parts[0].playerId, parts, actor, 7L), ActionId("pm-rev-ok"), PantomimeCommand.RevealTurnWord(actor, pkg.word.id, pkg.word.textFa, pkg.salt, 60L))
        assertTrue(goodRev is GameTransitionOutcome.Applied)
        assertEquals(true, sm.state.revealedWordVerified)
    }

    @Test
    fun kahroba_committedDecksHideOrder_blindReserveUniformHpke_andTamperDetected() {
        val p1 = p("p1", "الف", 1L)
        val p2 = p("p2", "ب", 2L)
        val roomId = RoomId("room-kh-3a")
        val kp1 = PrivatePayloadSealer.generateRecipientKeyPair()
        val kp2 = PrivatePayloadSealer.generateRecipientKeyPair()

        val deal = KahrobaDeckDealer.generateAndSealInitialDecks(
            roomId = roomId,
            matchId = "kh-3a",
            variant = KahrobaVariant.CLASSIC_15,
            playerCount = 2,
            dealerPlayerId = p1.playerId,
            dealerHpkeKey = kp1.exportPublicKey(),
            nowLogicalMs = 100L
        ).getOrThrow()

        val wireBytes = KahrobaWireCodec.encodePayload(deal.command)
        assertNotNull(KahrobaWireCodec.decodePayload(wireBytes))

        val sm = KahrobaStateMachine(KahrobaRulesConfigSafe(), listOf(p1, p2), ByteArray(8), matchId = "kh-3a")
        assertTrue(sm.applyCommand(netCtx(roomId.value, p1.playerId, listOf(p1, p2), p1.playerId, 1L), ActionId("kh-deal"), deal.command) is GameTransitionOutcome.Applied)
        assertTrue("Unseen tier decks MUST be empty in public Raft state!", (1..3).all { sm.state.decksByTier[it].orEmpty().isEmpty() })
        assertTrue("Remaining counts must reflect hidden deck sizes", sm.state.deckCount(1) > 0)

        // Uniform blind-reserve HPKE ciphertext length across card IDs 1 vs 90!
        val ctLow = KahrobaDeckDealer.sealBlindReserveCard(roomId, "kh-3a", 1, 1L, 1, p2.playerId, kp2.exportPublicKey()).getOrThrow()
        val ctHigh = KahrobaDeckDealer.sealBlindReserveCard(roomId, "kh-3a", 3, 1L, 90, p2.playerId, kp2.exportPublicKey()).getOrThrow()
        assertEquals("Blind reserve HPKE ciphertexts must be uniform size", ctLow.size, ctHigh.size)

        val opened = KahrobaDeckDealer.openBlindReserveCard(roomId, "kh-3a", 1, 1L, p2.playerId, ctLow, kp2).getOrThrow()
        assertEquals(1, opened)

        // Tampered deck reveal MUST be rejected!
        val badVerify = sm.applyCommand(
            netCtx(roomId.value, p1.playerId, listOf(p1, p2), p1.playerId, 2L),
            ActionId("kh-ver-bad"),
            KahrobaCommand.VerifyFullDeckReveal(deal.tier1Order.reversed(), deal.tier2Order, deal.tier3Order, deal.salt, 200L)
        )
        assertTrue(badVerify is GameTransitionOutcome.Rejected)
        assertEquals(false, sm.state.deckIntegrityVerified)

        // Authentic full deck reveal verifies cleanly!
        val goodVerify = sm.applyCommand(
            netCtx(roomId.value, p1.playerId, listOf(p1, p2), p1.playerId, 3L),
            ActionId("kh-ver-ok"),
            KahrobaCommand.VerifyFullDeckReveal(deal.tier1Order, deal.tier2Order, deal.tier3Order, deal.salt, 300L)
        )
        assertTrue(goodVerify is GameTransitionOutcome.Applied)
        assertEquals(true, sm.state.deckIntegrityVerified)
    }

    private fun KahrobaRulesConfigSafe() = com.example.game.kahroba.KahrobaRulesConfig(KahrobaVariant.CLASSIC_15)
}
