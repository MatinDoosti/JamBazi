package com.example

import com.example.core.gameapi.DefaultGameRegistry
import com.example.game.battleship.BattleshipConstants
import com.example.game.battleship.BattleshipPhase
import com.example.game.battleship.BattleshipRulesConfig
import com.example.game.battleship.BattleshipRulesEngine
import com.example.game.battleship.BattleshipVariant
import com.example.game.bluff.BluffConstants
import com.example.game.bluff.BluffPhase
import com.example.game.bluff.BluffRulesConfig
import com.example.game.bluff.BluffVariant
import com.example.game.carddeck.PlayingRank
import com.example.game.core.GameParticipantSnapshot
import com.example.game.core.GameSessionContext
import com.example.game.core.GameTransitionOutcome
import com.example.game.core.HiddenStateCommitHelper
import com.example.game.daberna.DabernaCommand
import com.example.game.daberna.DabernaDeckDealer
import com.example.game.daberna.DabernaStateMachine
import com.example.game.daberna.DabernaVariant
import com.example.game.daberna.DabernaRulesConfig
import com.example.game.esmfamil.EsmFamilCommand
import com.example.game.esmfamil.EsmFamilConfig
import com.example.game.esmfamil.EsmFamilConstants
import com.example.game.esmfamil.EsmFamilRoundPhase
import com.example.game.esmfamil.EsmFamilStateMachine
import com.example.game.golyapooch.GolYaPoochConstants
import com.example.game.golyapooch.GolYaPoochPhase
import com.example.game.golyapooch.GolYaPoochRulesConfig
import com.example.game.golyapooch.GolYaPoochVariant
import com.example.game.kahroba.KahrobaConstants
import com.example.game.kahroba.KahrobaRulesConfig
import com.example.game.kahroba.KahrobaVariant
import com.example.game.khafashi.KhafashiCommand
import com.example.game.khafashi.KhafashiConfig
import com.example.game.khafashi.KhafashiDeckDealer
import com.example.game.khafashi.KhafashiPhase
import com.example.game.khafashi.KhafashiStateMachine
import com.example.game.sheryadetnare.PersianPoetryBank
import com.example.game.sheryadetnare.SherYadetNareCommand
import com.example.game.sheryadetnare.SherYadetNareDealer
import com.example.game.sheryadetnare.SherYadetNareMode
import com.example.game.sheryadetnare.SherYadetNarePrompt
import com.example.game.sheryadetnare.SherYadetNareRulesConfig
import com.example.game.sheryadetnare.SherYadetNareStateMachine
import com.example.game.trivia.TriviaCategory
import com.example.game.trivia.TriviaCommand
import com.example.game.trivia.TriviaDifficulty
import com.example.game.trivia.TriviaPhase
import com.example.game.trivia.TriviaQuestion
import com.example.game.trivia.TriviaQuestionDealer
import com.example.game.trivia.TriviaRulesConfig
import com.example.game.trivia.TriviaStateMachine
import com.example.game.trivia.TriviaVariant
import com.example.game.core.EngineBackedGamePlugin
import com.example.governance.LobbySettings
import com.example.governance.ParticipantStatus
import com.example.governance.PlayerId
import com.example.governance.RoomGovernanceMode
import com.example.governance.RoomId
import com.example.governance.RoomPhase
import com.example.raft.core.RaftTimingConfig
import com.example.raft.model.ActionId
import com.example.security.IdentityKeyAlgorithm
import com.example.security.InMemoryIdentityStore
import com.example.security.PrivatePayloadSealer
import com.example.session.LiveSessionRuntimeController
import com.example.transport.TcpLocalPeerTransport
import com.example.transport.TcpTransportConfig
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class Batch3BConfidentialityAndLiveLanTest {

    private val fastTiming = RaftTimingConfig(
        heartbeatIntervalMs = 45L,
        minElectionTimeoutMs = 150L,
        maxElectionTimeoutMs = 280L,
        leadershipTransferTimeoutMs = 1_500L
    )

    private fun createLiveNode(alias: String): LiveSessionRuntimeController {
        val keyStore = InMemoryIdentityStore()
        val identityHandle = keyStore.getOrCreateIdentity(alias, IdentityKeyAlgorithm.ED25519)
        val transport = TcpLocalPeerTransport(
            TcpTransportConfig(
                bindHost = "127.0.0.1",
                preferredPort = 0,
                advertisedHostOverride = "127.0.0.1",
                connectTimeoutMs = 3_000,
                readTimeoutMs = 10_000
            )
        )
        return LiveSessionRuntimeController(
            transport = transport,
            gameRegistry = DefaultGameRegistry.create(),
            localIdentityHandle = identityHandle,
            timingConfig = fastTiming,
            tickIntervalMs = 20L
        )
    }

    private suspend fun awaitCondition(
        timeoutMs: Long = 10_000L,
        pollMs: Long = 20L,
        description: String,
        predicate: () -> Boolean
    ) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (predicate()) return
            delay(pollMs)
        }
        throw AssertionError("Timed out after ${timeoutMs}ms waiting for: $description")
    }

    private suspend fun establishTwoNodeMatch(
        roomId: String,
        gameId: String,
        customOptions: Map<String, String>
    ): Pair<LiveSessionRuntimeController, LiveSessionRuntimeController> {
        val n1 = createLiveNode("$gameId-n1-${System.nanoTime()}")
        val n2 = createLiveNode("$gameId-n2-${System.nanoTime()}")
        n1.createRoom(
            roomId = RoomId(roomId),
            displayName = "آرش",
            mode = RoomGovernanceMode.HOSTLESS_READY_LOCK,
            settings = LobbySettings(selectedGameId = gameId, customOptions = customOptions)
        ).getOrThrow()
        awaitCondition(description = "n1 lobby leader") {
            n1.uiState.value.roomState.phase == RoomPhase.LOBBY && n1.uiState.value.technicalRaftLeaderId == n1.localNodeId
        }
        n2.joinByAddressOrCode(n1.uiState.value.compactJoinCode!!, "سارا").getOrThrow()
        awaitCondition(description = "pending SAS both") {
            n1.uiState.value.pendingSasVerifications.any { it.peerId == n2.localPeerId } &&
                n2.uiState.value.pendingSasVerifications.any { it.peerId == n1.localPeerId }
        }
        val sas1 = n1.uiState.value.pendingSasVerifications.first { it.peerId == n2.localPeerId }.sasCode
        val sas2 = n2.uiState.value.pendingSasVerifications.first { it.peerId == n1.localPeerId }.sasCode
        assertEquals(sas1, sas2)
        n1.confirmPeerSas(n2.localPeerId).getOrThrow()
        n2.confirmPeerSas(n1.localPeerId).getOrThrow()
        awaitCondition(description = "2 verified participants") {
            listOf(n1, n2).all {
                it.uiState.value.roomState.participants.size == 2 && it.uiState.value.verifiedPeers.size == 1
            }
        }
        n1.setReady(true).getOrThrow()
        n2.setReady(true).getOrThrow()
        awaitCondition(description = "both ready") {
            listOf(n1, n2).all { it.uiState.value.roomState.participants.values.all { p -> p.isReady } }
        }
        n2.startGame().getOrThrow()
        awaitCondition(description = "match entered IN_MATCH for $gameId") {
            listOf(n1, n2).all { it.uiState.value.roomState.phase == RoomPhase.IN_MATCH && it.uiState.value.activeGameId == gameId }
        }
        return n1 to n2
    }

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
    fun registry_allSeventeenHiddenInfoPluginsDeclareRequiresPrivateSealing() {
        val registry = DefaultGameRegistry.create()
        val expectedSealed = setOf(
            // Original 7
            "chahar_barg", "codenames", "haft_khabis", "hokm", "mafia", "spy", "uno",
            // Batch 3A 5
            "battleship", "bluff", "gol_ya_pooch", "kahroba", "pantomime",
            // Batch 3B 5
            "daberna", "esm_famil", "khafashi", "sher_yadet_nare", "trivia",
            // v1.1 Batch C (Game #25) & Batch D (Game #26)
            "dasteh_joor", "takhteh_gachi"
        )
        val sealedIds = registry.allVerifiedPlugins()
            .filterIsInstance<EngineBackedGamePlugin<*, *>>()
            .filter { it.descriptor.requiresPrivateSealing && it.hiddenStateSealerHook.isSealingEnabled }
            .map { it.metadata.id }
            .toSet()
        assertEquals(expectedSealed, sealedIds)
        assertEquals(19, sealedIds.size)
    }

    @Test
    fun esmFamil_commitRevealHidesAnswersAndRejectsTamperedReveal() {
        val p1 = PlayerId("p1")
        val p2 = PlayerId("p2")
        val parts = listOf(p("p1", "آرش", 1), p("p2", "سارا", 2))
        val cfg = EsmFamilConfig(categories = listOf("اسم", "شهر"), totalRounds = 1, stopThreshold = 1)
        val sm = EsmFamilStateMachine(cfg, parts, ByteArray(32) { 7 }, matchId = "ef-m1")

        sm.applyCommand(netCtx("room-ef", p1, parts, p1, 1), ActionId("s1"), EsmFamilCommand.StartRound(1, 100L))
        // Plaintext PressStop rejected on network!
        val plainReject = sm.applyCommand(
            netCtx("room-ef", p1, parts, p1, 2),
            ActionId("plain-stop"),
            EsmFamilCommand.PressStop(p1, 1, mapOf("اسم" to "آرش", "شهر" to "آباده"), 200L)
        )
        assertTrue(plainReject is GameTransitionOutcome.Rejected)

        val a1 = mapOf("اسم" to "آرش", "شهر" to "آبادان")
        val s1 = HiddenStateCommitHelper.generateSalt()
        val h1 = HiddenStateCommitHelper.computeScopedCommitment(
            RoomId("room-ef"), EsmFamilConstants.GAME_ID, "ef-m1", 1, p1,
            EsmFamilStateMachine.encodeCanonicalAnswers(cfg.categories, a1), s1
        )
        assertTrue(
            sm.applyCommand(netCtx("room-ef", p1, parts, p1, 3), ActionId("c1"), EsmFamilCommand.CommitStopAnswers(p1, 1, h1, 200L))
                is GameTransitionOutcome.Applied
        )
        assertEquals(EsmFamilRoundPhase.LOCKED_COLLECTING, sm.state.phase)
        assertTrue(sm.state.currentRound!!.answersByPlayer.isEmpty())

        val a2 = mapOf("اسم" to "آزاده", "شهر" to "آستارا")
        val s2 = HiddenStateCommitHelper.generateSalt()
        val h2 = HiddenStateCommitHelper.computeScopedCommitment(
            RoomId("room-ef"), EsmFamilConstants.GAME_ID, "ef-m1", 1, p2,
            EsmFamilStateMachine.encodeCanonicalAnswers(cfg.categories, a2), s2
        )
        assertTrue(
            sm.applyCommand(netCtx("room-ef", p1, parts, p2, 4), ActionId("c2"), EsmFamilCommand.CommitFlushAnswers(p2, 1, h2, 300L))
                is GameTransitionOutcome.Applied
        )
        assertEquals(EsmFamilRoundPhase.REVEALING_ANSWERS, sm.state.phase)
        assertTrue(sm.state.currentRound!!.answersByPlayer.isEmpty())

        // Tampered reveal for p1 MUST be rejected and flagged in cheatingPlayers.
        val cheatRes = sm.applyCommand(
            netCtx("room-ef", p1, parts, p1, 5),
            ActionId("r1-bad"),
            EsmFamilCommand.RevealAnswers(p1, 1, mapOf("اسم" to "آرشام", "شهر" to "آبادان"), s1, 400L)
        )
        assertTrue(cheatRes is GameTransitionOutcome.Rejected)
        assertTrue(p1 in sm.state.currentRound!!.cheatingPlayers)

        // Valid reveal for p2 completes round into REVIEW_AND_SCORING.
        assertTrue(
            sm.applyCommand(netCtx("room-ef", p1, parts, p2, 6), ActionId("r2"), EsmFamilCommand.RevealAnswers(p2, 1, a2, s2, 500L))
                is GameTransitionOutcome.Applied
        )
        assertEquals(EsmFamilRoundPhase.REVIEW_AND_SCORING, sm.state.phase)
        assertEquals("آزاده", sm.state.currentRound!!.answersByPlayer[p2]?.get("اسم"))
    }

    @Test
    fun trivia_sealedQuestionHidesCorrectIndexAndRejectsTamperedReveal() {
        val p1 = PlayerId("p1")
        val p2 = PlayerId("p2")
        val parts = listOf(p("p1", "آرش", 1), p("p2", "سارا", 2))
        val kp1 = PrivatePayloadSealer.generateRecipientKeyPair()
        val sm = TriviaStateMachine(TriviaRulesConfig(TriviaVariant.CLASSIC_10), parts, ByteArray(32) { 3 })

        val q = TriviaQuestion("q1", TriviaCategory.HISTORY_IRAN, TriviaDifficulty.EASY, "پایتخت؟", listOf("ا", "ب", "تهران", "د"), 2, "نکته مخفی")
        val bundle = TriviaQuestionDealer.sealExplicitQuestion(RoomId("room-tr"), sm.state.matchId, 0, p1, kp1.exportPublicKey(), q, 15, false, 100L).getOrThrow()
        assertTrue(sm.applyCommand(netCtx("room-tr", p1, parts, p1, 1), ActionId("tr-s-actor:p1|"), bundle.command) is GameTransitionOutcome.Applied)
        assertEquals(-1, sm.state.currentQuestion!!.correctIndex)
        assertEquals("", sm.state.currentQuestion!!.funFact)

        assertTrue(sm.applyCommand(netCtx("room-tr", p1, parts, p1, 2), ActionId("tr-a1-actor:p1|"), TriviaCommand.SubmitAnswer(0, 2, 1_000L, 1_100L)) is GameTransitionOutcome.Applied)
        assertTrue(sm.applyCommand(netCtx("room-tr", p1, parts, p2, 3), ActionId("tr-a2-actor:p2|"), TriviaCommand.SubmitAnswer(0, 0, 1_500L, 1_600L)) is GameTransitionOutcome.Applied)
        assertTrue(sm.state.pendingRevealAfterAnswers)

        // Tampered correctIndex rejected!
        val badRev = sm.applyCommand(netCtx("room-tr", p1, parts, p1, 4), ActionId("tr-rb-actor:p1|"), TriviaCommand.RevealQuestionAnswer(0, 0, "نکته مخفی", bundle.salt, 2_000L))
        assertTrue(badRev is GameTransitionOutcome.Rejected)
        assertTrue(sm.state.cheatingDetected)

        // Authentic reveal scores properly!
        val okRev = sm.applyCommand(netCtx("room-tr", p1, parts, p1, 5), ActionId("tr-ro-actor:p1|"), TriviaCommand.RevealQuestionAnswer(0, 2, "نکته مخفی", bundle.salt, 2_100L))
        assertTrue(okRev is GameTransitionOutcome.Applied)
        assertEquals(TriviaPhase.ANSWER_REVEAL, sm.state.phase)
        assertTrue(sm.state.playersById.getValue(p1).score > 0)
        assertEquals(0, sm.state.playersById.getValue(p2).score)
    }

    @Test
    fun sherYadetNare_daberna_khafashi_rejectTamperedReveals() {
        val p1 = PlayerId("p1")
        val p2 = PlayerId("p2")
        val parts = listOf(p("p1", "آرش", 1), p("p2", "سارا", 2))
        val kp1 = PrivatePayloadSealer.generateRecipientKeyPair()
        val pub1 = kp1.exportPublicKey()

        // 1. SherYadetNare
        val synSm = SherYadetNareStateMachine(SherYadetNareRulesConfig(mode = SherYadetNareMode.MISSING_WORD_CHOICE, roundsPerPlayer = 2), parts, ByteArray(32) { 5 })
        val c = PersianPoetryBank.allCouplets.first()
        val fullP = SherYadetNarePrompt(c, c.maskedFirstHemistichFa, c.maskedSecondHemistichFa, listOf(c.missingPhraseFa) + c.distractorsFa, 0)
        val synPkg = SherYadetNareDealer.sealExplicitPrompt(RoomId("room-syn"), synSm.state.matchId, 1, p1, pub1, fullP, 100L).getOrThrow()
        assertTrue(synSm.applyCommand(netCtx("room-syn", p1, parts, p1, 1), ActionId("syn-1"), synPkg.command) is GameTransitionOutcome.Applied)
        assertEquals(-1, synSm.state.currentPrompt!!.correctOptionIndex)
        assertEquals("", synSm.state.currentPrompt!!.couplet.missingPhraseFa)
        val actor = synSm.state.activePlayerId!!
        assertTrue(synSm.applyCommand(netCtx("room-syn", p1, parts, actor, 2), ActionId("syn-2"), SherYadetNareCommand.SubmitChoice(actor, 0, 200L)) is GameTransitionOutcome.Applied)
        val badSyn = synSm.applyCommand(netCtx("room-syn", p1, parts, p1, 3), ActionId("syn-3b"), SherYadetNareCommand.RevealTurnAnswer(1, c.id, "تقلب", 1, c.hintTextFa, synPkg.salt, 300L))
        assertTrue(badSyn is GameTransitionOutcome.Rejected)
        assertTrue(synSm.state.cheatingDetected)
        val okSyn = synSm.applyCommand(netCtx("room-syn", p1, parts, p1, 4), ActionId("syn-3o"), SherYadetNareCommand.RevealTurnAnswer(1, c.id, c.missingPhraseFa, 0, c.hintTextFa, synPkg.salt, 400L))
        assertTrue(okSyn is GameTransitionOutcome.Applied)

        // 2. Daberna
        val dbSm = DabernaStateMachine(DabernaRulesConfig(variant = DabernaVariant.CLASSIC_90), parts, ByteArray(32) { 9 })
        val dbDeal = DabernaDeckDealer.generateAndSealPool(RoomId("room-db"), dbSm.state.matchId, DabernaVariant.CLASSIC_90, p1, pub1, 100L).getOrThrow()
        assertTrue(dbSm.applyCommand(netCtx("room-db", p1, parts, p1, 1), ActionId("db-s-actor:p1|"), dbDeal.command) is GameTransitionOutcome.Applied)
        assertTrue(dbSm.state.drawPool.isEmpty())
        assertTrue(dbSm.applyCommand(netCtx("room-db", p1, parts, p1, 2), ActionId("db-d-actor:p1|"), DabernaCommand.DrawRevealedTile(0, dbDeal.fullDrawOrder[0], 200L)) is GameTransitionOutcome.Applied)
        val badDb = dbDeal.fullDrawOrder.toMutableList().apply { val t = this[0]; this[0] = this[1]; this[1] = t }
        assertTrue(dbSm.applyCommand(netCtx("room-db", p1, parts, p1, 3), ActionId("db-vb-actor:p1|"), DabernaCommand.VerifyDrawPoolReveal(badDb, dbDeal.salt, 300L)) is GameTransitionOutcome.Rejected)
        assertTrue(dbSm.state.cheatingDetected)
        assertTrue(dbSm.applyCommand(netCtx("room-db", p1, parts, p1, 4), ActionId("db-vo-actor:p1|"), DabernaCommand.VerifyDrawPoolReveal(dbDeal.fullDrawOrder, dbDeal.salt, 400L)) is GameTransitionOutcome.Applied)
        assertEquals(true, dbSm.state.poolIntegrityVerified)

        // 3. Khafashi
        val khSm = KhafashiStateMachine(KhafashiConfig(), parts, ByteArray(32) { 11 })
        val khDeal = KhafashiDeckDealer.generateAndSealRuleDeck(RoomId("room-khf"), khSm.state.matchId, KhafashiConfig(), p1, pub1, 100L).getOrThrow()
        assertTrue(khSm.applyCommand(netCtx("room-khf", p1, parts, p1, 1), ActionId("kh-s"), khDeal.command) is GameTransitionOutcome.Applied)
        assertTrue(khSm.state.remainingNumberPool.isEmpty())
        assertTrue(khSm.state.remainingMissionPool.isEmpty())
        val missionIds = khDeal.missionOrder.map { it.id }
        val badNums = khDeal.numberOrder.toMutableList().apply { val t = this[2]; this[2] = this[3]; this[3] = t }
        assertTrue(khSm.applyCommand(netCtx("room-khf", p1, parts, p1, 2), ActionId("kh-vb"), KhafashiCommand.VerifyRuleDeckReveal(badNums, missionIds, khDeal.salt, 200L)) is GameTransitionOutcome.Rejected)
        assertTrue(khSm.state.cheatingDetected)
        assertTrue(khSm.applyCommand(netCtx("room-khf", p1, parts, p1, 3), ActionId("kh-vo"), KhafashiCommand.VerifyRuleDeckReveal(khDeal.numberOrder, missionIds, khDeal.salt, 300L)) is GameTransitionOutcome.Applied)
        assertEquals(true, khSm.state.deckIntegrityVerified)
    }

    @Test
    fun liveLoopbackTcp_humanOrchestration_battleship_golYaPooch_bluff_kahroba() = runBlocking {
        // 1. Battleship live commit-reveal + auto shot response
        run {
            val cfg = BattleshipRulesConfig(BattleshipVariant.QUICK_8X8)
            val (n1, n2) = establishTwoNodeMatch("room-b3b-bs", BattleshipConstants.GAME_ID, cfg.toRawConfigMap())
            try {
                val f1 = BattleshipRulesEngine.generateRandomFleet(cfg, Random(11))
                val f2 = BattleshipRulesEngine.generateRandomFleet(cfg, Random(22))
                n1.submitBattleshipPlacement(f1).getOrThrow()
                n2.submitBattleshipPlacement(f2).getOrThrow()
                awaitCondition(description = "Battleship enters BATTLE via CommitPlacement") {
                    listOf(n1, n2).all { it.uiState.value.activeBattleshipState?.phase == BattleshipPhase.BATTLE }
                }
                // Own ships visible locally, enemy ships strictly hidden!
                assertEquals(f1.size, n1.uiState.value.activeBattleshipState!!.boardOf(n1.localPlayerId).ships.size)
                assertTrue(n1.uiState.value.activeBattleshipState!!.boardOf(n2.localPlayerId).ships.isEmpty())
                // First shot auto-resolved by defender's runtime controller!
                val shooter = if (n1.uiState.value.activeBattleshipState!!.activePlayerId == n1.localPlayerId) n1 else n2
                shooter.fireBattleshipShot(0, 0).getOrThrow()
                awaitCondition(description = "Defender auto-responds to shot") {
                    listOf(n1, n2).all {
                        val bs = it.uiState.value.activeBattleshipState
                        bs != null && bs.pendingDefenderPlayerId == null && bs.shotHistoryByDefender.values.sumOf { h -> h.size } >= 1
                    }
                }
            } finally {
                runCatching { n1.shutdown() }
                runCatching { n2.shutdown() }
            }
        }

        // 2. Gol Ya Pooch live commit-reveal + auto reveal
        run {
            val cfg = GolYaPoochRulesConfig(GolYaPoochVariant.PRO_DUEL_7)
            val (n1, n2) = establishTwoNodeMatch("room-b3b-gp", GolYaPoochConstants.GAME_ID, cfg.toRawConfigMap())
            try {
                awaitCondition(description = "GolYaPooch enters HIDING") {
                    listOf(n1, n2).all { it.uiState.value.activeGolYaPoochState?.phase == GolYaPoochPhase.HIDING }
                }
                val hider = if (n1.uiState.value.activeGolYaPoochState!!.hiderPlayerId == n1.localPlayerId) n1 else n2
                val guesser = if (hider === n1) n2 else n1
                hider.hideGolYaPooch(1).getOrThrow()
                awaitCondition(description = "GolYaPooch enters GUESSING with secret hidden from guesser") {
                    val gSt = guesser.uiState.value.activeGolYaPoochState
                    val hSt = hider.uiState.value.activeGolYaPoochState
                    gSt?.phase == GolYaPoochPhase.GUESSING && gSt.hiddenGolHandIndex == null && hSt?.hiddenGolHandIndex == 1
                }
                guesser.guessGolYaPooch(1, useTakZarb = false).getOrThrow()
                awaitCondition(description = "Hider auto-reveals into REVEAL or MATCH_FINISHED") {
                    listOf(n1, n2).all {
                        val p = it.uiState.value.activeGolYaPoochState?.phase
                        p == GolYaPoochPhase.REVEAL || p == GolYaPoochPhase.MATCH_FINISHED
                    }
                }
            } finally {
                runCatching { n1.shutdown() }
                runCatching { n2.shutdown() }
            }
        }

        // 3. Bluff live dealer HPKE sealed deal + human sealed claim + auto challenge reveal
        run {
            val cfg = BluffRulesConfig(BluffVariant.FAST_32_DECK)
            val (n1, n2) = establishTwoNodeMatch("room-b3b-bl", BluffConstants.GAME_ID, cfg.toRawConfigMap())
            try {
                awaitCondition(description = "Bluff dealer auto-commits HPKE sealed deal and both open local hands") {
                    listOf(n1, n2).all {
                        val bl = it.uiState.value.activeBluffState
                        bl != null && bl.isSealedMode && bl.handOf(it.localPlayerId).isNotEmpty()
                    }
                }
                val b1 = n1.uiState.value.activeBluffState!!
                // Opponent's hand must be strictly empty in viewer snapshot!
                assertTrue(b1.handOf(n2.localPlayerId).isEmpty())
                val actor = if (b1.activePlayerId == n1.localPlayerId) n1 else n2
                val other = if (actor === n1) n2 else n1
                val cardCode = actor.uiState.value.activeBluffState!!.handOf(actor.localPlayerId).first().toCode()
                actor.playBluffClaim(listOf(cardCode), PlayingRank.ACE).getOrThrow()
                awaitCondition(description = "Sealed claim replicated") {
                    listOf(n1, n2).all { it.uiState.value.activeBluffState?.centerPileCount == 1 }
                }
                other.callBluff().getOrThrow()
                try {
                    awaitCondition(description = "Challenged batch auto-revealed into CHALLENGE_REVEAL") {
                        listOf(n1, n2).all {
                            it.uiState.value.activeBluffState?.phase == BluffPhase.CHALLENGE_REVEAL
                        }
                    }
                } catch (e: AssertionError) {
                    val b1End = n1.uiState.value.activeBluffState
                    val b2End = n2.uiState.value.activeBluffState
                    val roundTripOk = try {
                        val sample = com.example.game.carddeck.SecretCardSlotEntry(1, 0, "AS", ByteArray(32) { 1 })
                        val cmd = com.example.game.bluff.BluffCommand.RevealChallengedBatch(listOf(sample), 100L)
                        val env = com.example.game.bluff.BluffWireCodec.encodeToEnvelope(cmd)
                        val dec = com.example.game.bluff.BluffWireCodec.decodeFromEnvelope(env)
                        "OK:$dec"
                    } catch (t: Throwable) {
                        "ERR:${t.javaClass.simpleName}:${t.message}"
                    }
                    throw AssertionError(
                        "${e.message} | codec=$roundTripOk | n1Role=${n1.uiState.value.localRaftRoleName} n2Role=${n2.uiState.value.localRaftRoleName} | AFTER: n1=(phase=${b1End?.phase}, seq=${b1End?.sequenceNumber}, slots=${b1End?.lastBatchSlotRefs}, dealRound=${b1End?.dealRoundIndex}, dealer=${b1End?.dealerPlayerId?.value}, cheat=${b1End?.cheatDetectedPlayerId?.value}, err=${n1.uiState.value.lastErrorFa}, secRej=${n1.uiState.value.securityRejectionsCount}, ev=${b1End?.lastEventTextEn}) | n2=(phase=${b2End?.phase}, seq=${b2End?.sequenceNumber}, err=${n2.uiState.value.lastErrorFa}, secRej=${n2.uiState.value.securityRejectionsCount}, ev=${b2End?.lastEventTextEn})",
                        e
                    )
                }
            } finally {
                runCatching { n1.shutdown() }
                runCatching { n2.shutdown() }
            }
        }

        // 4. Kahroba live dealer HPKE sealed decks + blind reserve sealing + owner-only decrypt
        run {
            val cfg = KahrobaRulesConfig(KahrobaVariant.CLASSIC_15)
            val (n1, n2) = establishTwoNodeMatch("room-b3b-kh", KahrobaConstants.GAME_ID, cfg.toRawConfigMap())
            try {
                awaitCondition(description = "Kahroba dealer auto-commits sealed decks") {
                    listOf(n1, n2).all {
                        val kh = it.uiState.value.activeKahrobaState
                        kh != null && kh.isSealedDeckMode && kh.decksByTier.values.all { d -> d.isEmpty() }
                    }
                }
                val activeNode = if (n1.uiState.value.activeKahrobaState!!.activePlayerId == n1.localPlayerId) n1 else n2
                val opponentNode = if (activeNode === n1) n2 else n1
                activeNode.reserveKahrobaDeckTop(1).getOrThrow()
                awaitCondition(description = "Dealer auto-seals blind reserve and owner decrypts real card") {
                    val ownCard = activeNode.uiState.value.activeKahrobaState
                        ?.playerState(activeNode.localPlayerId)?.reservedCards?.firstOrNull()?.card
                    val oppSeenCard = opponentNode.uiState.value.activeKahrobaState
                        ?.playerState(activeNode.localPlayerId)?.reservedCards?.firstOrNull()?.card
                    ownCard != null && ownCard.id > 0 && oppSeenCard != null && oppSeenCard.id < 0
                }
            } finally {
                runCatching { n1.shutdown() }
                runCatching { n2.shutdown() }
            }
        }
    }
}
