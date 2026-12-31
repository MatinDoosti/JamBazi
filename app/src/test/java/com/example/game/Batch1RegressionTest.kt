package com.example.game

import com.example.core.gameapi.ConfigValidationResult
import com.example.core.gameapi.DefaultGameRegistry
import com.example.game.bluff.BluffCommand
import com.example.game.bluff.BluffStateMachine
import com.example.game.bluff.BluffVariant
import com.example.game.bot.BotPlayerCatalog
import com.example.game.carddeck.PlayingRank
import com.example.game.codenames.CodenamesConfig
import com.example.game.codenames.CodenamesStateMachine
import com.example.game.core.GameParticipantSnapshot
import com.example.game.core.GameSessionContext
import com.example.game.core.GameTransitionOutcome
import com.example.game.dotsandboxes.BoardEdge
import com.example.game.dotsandboxes.DotsAndBoxesCommand
import com.example.game.dotsandboxes.DotsAndBoxesConfig
import com.example.game.dotsandboxes.DotsAndBoxesStateMachine
import com.example.game.dotsandboxes.EdgeOrientation
import com.example.game.esmfamil.PersianWordNormalizer
import com.example.game.haftkhabis.HaftKhabisBinaryCodec
import com.example.game.hokm.HokmBinaryCodec
import com.example.game.kahroba.KahrobaArtMotif
import com.example.game.kahroba.KahrobaCard
import com.example.game.kahroba.KahrobaGem
import com.example.game.kahroba.KahrobaPlayerState
import com.example.game.kahroba.KahrobaRulesEngine
import com.example.game.mafia.MafiaDealGenerator
import com.example.game.mafia.MafiaRole
import com.example.game.sheryadetnare.audio.SongAudioPlaybackManager
import com.example.game.sheryadetnare.audio.SongSourceType
import com.example.game.spy.SpyCommand
import com.example.game.spy.SpyConfig
import com.example.game.spy.SpyConstants
import com.example.game.spy.SpyRevealPayloadCodec
import com.example.game.spy.SpyRoundPhase
import com.example.game.spy.SpyRoundRevealPayload
import com.example.game.spy.SpySecretRole
import com.example.game.spy.SpyStateMachine
import com.example.game.spy.SpyVariantMode
import com.example.game.core.HiddenDealContext
import com.example.game.core.HiddenStateCommitment
import com.example.game.trivia.TriviaCommand
import com.example.game.trivia.TriviaLifeline
import com.example.game.trivia.TriviaPlayMode
import com.example.game.trivia.TriviaRulesConfig
import com.example.game.trivia.TriviaStateMachine
import com.example.game.trivia.TriviaVariant
import com.example.governance.ParticipantStatus
import com.example.governance.PlayerId
import com.example.governance.RoomGovernanceMode
import com.example.governance.RoomId
import com.example.raft.model.ActionId
import com.example.transport.TransportKind
import com.example.transport.TransportMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Batch1RegressionTest {

    private fun makeParticipants(count: Int): List<GameParticipantSnapshot> =
        (1..count).map { i ->
            GameParticipantSnapshot(
                playerId = PlayerId("p$i"),
                displayName = "بازیکن $i",
                joinOrder = i.toLong(),
                status = ParticipantStatus.ACTIVE
            )
        }

    private fun makeContext(
        participants: List<GameParticipantSnapshot>,
        mode: RoomGovernanceMode = RoomGovernanceMode.PLAYER_HOST
    ): GameSessionContext = GameSessionContext(
        roomId = RoomId("JB-BATCH1"),
        governanceMode = mode,
        humanHostPlayerId = participants.first().playerId,
        participants = participants.associateBy { it.playerId },
        logIndex = 1L,
        logTerm = 1L
    )

    @Test
    fun bluetoothAndOnlineSongScraping_areRemoved() {
        assertEquals(listOf(TransportMode.AUTO, TransportMode.WIFI_HOTSPOT_LAN), TransportMode.entries)
        assertEquals(listOf(TransportKind.TCP_LAN, TransportKind.ONLINE_RELAY), TransportKind.entries)
        assertEquals(listOf(SongSourceType.LOCAL_DEVICE), SongSourceType.entries)
        assertFalse(SongAudioPlaybackManager.isAllowedDownloadUrl("http://music-fa.com/test.mp3"))
        assertTrue(SongAudioPlaybackManager.isAllowedDownloadUrl("https://example.com/song.mp3"))
    }

    @Test
    fun defaultGameRegistry_registersAllPluginsAndBotCatalogSupports12PlayerLobby() {
        val registry = DefaultGameRegistry.create()
        assertTrue(registry.allVerifiedPlugins().size >= 24)
        assertEquals(11, BotPlayerCatalog.catalog.size)
    }

    @Test
    fun haftKhabisMagic_doesNotCollideWithHokmMagic() {
        assertEquals(0x4A424B37, HaftKhabisBinaryCodec.MAGIC)
        assertNotEquals(HokmBinaryCodec.MAGIC, HaftKhabisBinaryCodec.MAGIC)
    }

    @Test
    fun spySheriffWrongShot_recordsTrueRoleAndRevealsWithoutMismatch() {
        val participants = makeParticipants(4)
        val ctx = makeContext(participants)
        val cfg = SpyConfig(
            variantMode = SpyVariantMode.BLACK_SPY,
            spyCount = 1,
            enableSheriff = true,
            enableJoker = false
        )
        val sm = SpyStateMachine(cfg, participants, ByteArray(32) { 21 })
        val p1 = PlayerId("p1")
        val p2 = PlayerId("p2")
        val p3 = PlayerId("p3")
        val p4 = PlayerId("p4")
        val revealPayload = SpyRoundRevealPayload(
            roundIndex = 1,
            locationId = "loc_cafe",
            locationNameFa = "کافه",
            locationCategoryFa = "عمومی",
            spyPlayerIds = listOf(p4),
            variantMode = SpyVariantMode.BLACK_SPY,
            sheriffPlayerId = p1,
            trueRoleByPlayerId = mapOf(
                p1 to SpySecretRole.SHERIFF,
                p2 to SpySecretRole.CITIZEN,
                p3 to SpySecretRole.CITIZEN,
                p4 to SpySecretRole.SPY
            )
        )
        val salt = ByteArray(16) { 5 }
        val dealCtx = HiddenDealContext(ctx.roomId, sm.state.matchId, 1, SpyConstants.GAME_ID)
        val commitHash = HiddenStateCommitment.computeCommitmentHash(
            dealCtx,
            SpyRevealPayloadCodec.encode(revealPayload),
            salt
        )
        val sealed = participants.associate { it.playerId to byteArrayOf(1, 2, 3) }
        assertTrue(
            sm.applyCommand(
                ctx,
                ActionId("sp-deal"),
                SpyCommand.CommitSealedRoundDeal(1, p1, p1, sealed, byteArrayOf(9), commitHash, 10L)
            ) is GameTransitionOutcome.Applied
        )
        participants.forEachIndexed { idx, p ->
            sm.applyCommand(ctx, ActionId("sp-ack-$idx"), SpyCommand.AcknowledgeRoleSeen(p.playerId, 1, 20L + idx))
        }
        assertTrue(
            sm.applyCommand(
                ctx,
                ActionId("sp-shot"),
                SpyCommand.SheriffShoot(p1, p2, 1, 50L)
            ) is GameTransitionOutcome.Applied
        )
        assertTrue(
            sm.applyCommand(
                ctx,
                ActionId("sp-res"),
                SpyCommand.ResolveSheriffShotElimination(
                    roundIndex = 1,
                    shooterPlayerId = p1,
                    eliminatedSpyPlayerId = p2,
                    nowLogicalMs = 60L,
                    eliminatedRole = SpySecretRole.CITIZEN
                )
            ) is GameTransitionOutcome.Applied
        )
        val revealOutcome = sm.applyCommand(
            ctx,
            ActionId("sp-rev"),
            SpyCommand.CommitRoundReveal(1, revealPayload, salt, 70L)
        )
        assertTrue("Expected Applied reveal, got: $revealOutcome", revealOutcome is GameTransitionOutcome.Applied)
        assertEquals(SpyRoundPhase.ROUND_REVEAL, sm.state.phase)
    }

    @Test
    fun spyMrWhiteDirectIndictment_enforcesMultiEliminationWhenUndercoverRemains() {
        val participants = makeParticipants(5)
        val ctx = makeContext(participants)
        val cfg = SpyConfig(
            variantMode = SpyVariantMode.MR_WHITE,
            enableUndercoverInMrWhite = true,
            spyCount = 1
        )
        val sm = SpyStateMachine(cfg, participants, ByteArray(32) { 29 })
        val p1 = PlayerId("p1")
        val p2 = PlayerId("p2")
        val p3 = PlayerId("p3")
        val p4 = PlayerId("p4")
        val p5 = PlayerId("p5")
        val revealPayload = SpyRoundRevealPayload(
            roundIndex = 1,
            locationId = "loc_word",
            locationNameFa = "قهوه",
            locationCategoryFa = "نوشیدنی",
            spyPlayerIds = listOf(p4, p5),
            variantMode = SpyVariantMode.MR_WHITE,
            mrWhitePlayerId = p4,
            citizenWordFa = "قهوه",
            spyWordFa = "چای",
            trueRoleByPlayerId = mapOf(
                p1 to SpySecretRole.CITIZEN,
                p2 to SpySecretRole.CITIZEN,
                p3 to SpySecretRole.CITIZEN,
                p4 to SpySecretRole.MR_WHITE,
                p5 to SpySecretRole.BLIND_SPY
            )
        )
        val salt = ByteArray(16) { 9 }
        val dealCtx = HiddenDealContext(ctx.roomId, sm.state.matchId, 1, SpyConstants.GAME_ID)
        val commitHash = HiddenStateCommitment.computeCommitmentHash(
            dealCtx,
            SpyRevealPayloadCodec.encode(revealPayload),
            salt
        )
        val sealed = participants.associate { it.playerId to byteArrayOf(1, 2, 3) }
        assertTrue(
            sm.applyCommand(
                ctx,
                ActionId("mw-deal"),
                SpyCommand.CommitSealedRoundDeal(1, p1, p1, sealed, byteArrayOf(9), commitHash, 10L)
            ) is GameTransitionOutcome.Applied
        )
        participants.forEachIndexed { idx, p ->
            sm.applyCommand(ctx, ActionId("mw-ack-$idx"), SpyCommand.AcknowledgeRoleSeen(p.playerId, 1, 20L + idx))
        }
        assertTrue(
            sm.applyCommand(
                ctx,
                ActionId("mw-acc"),
                SpyCommand.StartAccusationVote(p1, p4, 1, 50L)
            ) is GameTransitionOutcome.Applied
        )
        listOf(p1, p2, p3).forEachIndexed { idx, voter ->
            sm.applyCommand(ctx, ActionId("mw-vote-$idx"), SpyCommand.CastVote(voter, 1, 1, p4, 60L + idx))
        }
        val revealOutcome = sm.applyCommand(
            ctx,
            ActionId("mw-rev"),
            SpyCommand.CommitRoundReveal(1, revealPayload, salt, 80L)
        )
        assertEquals(
            GameTransitionOutcome.Rejected("MULTI_ELIMINATION_REQUIRED_SPIES_REMAIN"),
            revealOutcome
        )
    }

    @Test
    fun spyMrWhite_disallowsUndercoverBelowFivePlayers() {
        val cfg = SpyConfig(
            variantMode = SpyVariantMode.MR_WHITE,
            enableUndercoverInMrWhite = true,
            spyCount = 1
        )
        assertTrue(cfg.validate(4) is ConfigValidationResult.Invalid)
        assertEquals(0, cfg.effectiveSpyCount(4))
        assertTrue(cfg.validate(5) is ConfigValidationResult.Valid)
    }

    @Test
    fun kahrobaReservedTier3Card_appliesPermanentGemDiscounts() {
        val bonusCards = List(7) { idx ->
            KahrobaCard(
                id = 100 + idx,
                tier = 1,
                bonusGem = KahrobaGem.RUBY,
                prestigePoints = 0,
                cost = emptyMap(),
                artMotif = KahrobaArtMotif.MINE_VEIN
            )
        } + List(7) { idx ->
            KahrobaCard(
                id = 200 + idx,
                tier = 1,
                bonusGem = KahrobaGem.SAPPHIRE,
                prestigePoints = 0,
                cost = emptyMap(),
                artMotif = KahrobaArtMotif.MINE_QUARRY
            )
        }
        val player = KahrobaPlayerState(
            playerId = PlayerId("p1"),
            displayName = "علی",
            seatIndex = 0,
            tokens = emptyMap(),
            purchasedCards = bonusCards,
            reservedCards = emptyList(),
            visitedNobles = emptyList(),
            claimedCity = null
        )
        val tier3Card = KahrobaCard(
            id = 999,
            tier = 3,
            bonusGem = KahrobaGem.EMERALD,
            prestigePoints = 5,
            cost = mapOf(KahrobaGem.RUBY to 7, KahrobaGem.SAPPHIRE to 7),
            artMotif = KahrobaArtMotif.ROYAL_PALACE
        )
        val payment = KahrobaRulesEngine.computeReservedPayment(player, tier3Card)
        assertTrue("Reserved Tier 3 card must apply permanent card bonuses", payment.canAfford)
        assertEquals(0, payment.goldPaid)
    }

    @Test
    fun bluffFast32Deck_rejectsClaimedRankBelowSeven() {
        val participants = makeParticipants(3)
        val sm = BluffStateMachine(
            config = com.example.game.bluff.BluffRulesConfig(variant = BluffVariant.FAST_32_DECK),
            initialParticipants = participants,
            matchSeed = ByteArray(32) { 7 }
        )
        val active = sm.state.activePlayerId
        val card = sm.state.handOf(active).first()
        val res = sm.applyCommandForActor(
            active,
            BluffCommand.PlayClaim(listOf(card.toCode()), PlayingRank.THREE, 1000L)
        )
        assertTrue(res is GameTransitionOutcome.Rejected)
    }

    @Test
    fun mafia5PlayerRoleList_excludesLoneGodfather() {
        val roles = MafiaDealGenerator.buildBalancedRoleList(5, enableSniper = false)
        assertEquals(5, roles.size)
        assertFalse(MafiaRole.GODFATHER in roles)
        assertEquals(1, roles.count { it == MafiaRole.MAFIA })
        assertEquals(1, roles.count { it == MafiaRole.DETECTIVE })
        assertEquals(1, roles.count { it == MafiaRole.DOCTOR })

        val roles6 = MafiaDealGenerator.buildBalancedRoleList(6, enableSniper = false)
        assertTrue(MafiaRole.GODFATHER in roles6)
    }

    @Test
    fun codenamesClueValidation_allowsShortWordSubstringFalsePositives() {
        val participants = makeParticipants(4)
        val sm = CodenamesStateMachine(
            rawConfig = CodenamesConfig(),
            initialParticipants = participants,
            matchSeed = ByteArray(32) { 3 }
        )
        assertFalse(sm.isClueViolatingBoardWord("آب", "آبی"))
        assertFalse(sm.isClueViolatingBoardWord("در", "درخت"))
        assertFalse(sm.isClueViolatingBoardWord("در", "دریا"))
        assertTrue(sm.isClueViolatingBoardWord("آب", "آب"))
        assertTrue(sm.isClueViolatingBoardWord("کتابخانه", "کتاب"))
    }

    @Test
    fun persianWordNormalizer_stripsBidiSoftHyphenHamzaAndRejectsOneCharAnswers() {
        val raw = "\u200Eآ\u00A0ب\u00ADا\u0621\u200F"
        assertEquals("ا با", PersianWordNormalizer.normalize(raw))
        assertFalse(PersianWordNormalizer.matchesStartingLetter("ا", "ا"))
        assertTrue(PersianWordNormalizer.matchesStartingLetter("آب", "ا"))
    }

    @Test
    fun triviaSkipSwap_refundsOtherPlayersFiftyFiftyLifeline() {
        val participants = makeParticipants(2)
        val ctx = makeContext(participants)
        val sm = TriviaStateMachine(
            config = TriviaRulesConfig(
                variant = TriviaVariant.CLASSIC_10,
                playMode = TriviaPlayMode.SIMULTANEOUS
            ),
            initialParticipants = participants,
            matchSeed = ByteArray(32) { 11 }
        )
        val p1 = PlayerId("p1")
        val p2 = PlayerId("p2")
        val use50 = sm.applyCommand(
            ctx,
            ActionId("t1-actor:${p2.value}|"),
            TriviaCommand.UseLifeline(TriviaLifeline.FIFTY_FIFTY, 100L)
        )
        assertTrue(use50 is GameTransitionOutcome.Applied)
        assertTrue(TriviaLifeline.FIFTY_FIFTY in sm.state.playersById.getValue(p2).usedLifelines)

        val swap = sm.applyCommand(
            ctx,
            ActionId("t2-actor:${p1.value}|"),
            TriviaCommand.UseLifeline(TriviaLifeline.SKIP_SWAP, 200L)
        )
        assertTrue(swap is GameTransitionOutcome.Applied)
        assertFalse(
            "Other player's FIFTY_FIFTY should be refunded on SKIP_SWAP",
            TriviaLifeline.FIFTY_FIFTY in sm.state.playersById.getValue(p2).usedLifelines
        )
    }

    @Test
    fun appliedActionIds_deduplicatesReplayedCommands() {
        val participants = makeParticipants(2)
        val ctx = makeContext(participants)
        val sm = DotsAndBoxesStateMachine(
            config = DotsAndBoxesConfig(),
            initialParticipants = participants,
            matchSeed = ByteArray(32) { 1 }
        )
        val actionId = ActionId("dup-action-1")
        val current = requireNotNull(sm.state.currentTurnPlayerId)
        val cmd = DotsAndBoxesCommand.ClaimEdge(
            playerId = current,
            edge = BoardEdge(EdgeOrientation.HORIZONTAL, row = 0, col = 0),
            nowLogicalMs = 100L
        )
        val first = sm.applyCommand(ctx, actionId, cmd)
        val second = sm.applyCommand(ctx, actionId, cmd)
        assertTrue(first is GameTransitionOutcome.Applied)
        assertEquals("DUPLICATE_ACTION_ID_IGNORED", (second as GameTransitionOutcome.Applied).summary)
    }
}
