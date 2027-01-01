package com.example.ui.batchh

import com.example.core.gameapi.GamePresetTier
import com.example.game.codenames.CodenamesConfig
import com.example.game.codenames.CodenamesStateMachine
import com.example.game.core.GameParticipantSnapshot
import com.example.game.core.GameSessionContext
import com.example.game.core.GameTransitionOutcome
import com.example.game.daberna.DabernaRulesConfig
import com.example.game.esmfamil.EsmFamilCommand
import com.example.game.esmfamil.EsmFamilConfig
import com.example.game.esmfamil.EsmFamilConstants
import com.example.game.esmfamil.EsmFamilRoundPhase
import com.example.game.esmfamil.EsmFamilStateMachine
import com.example.game.pantomime.PantomimeRulesConfig
import com.example.game.sheryadetnare.PersianPoetryBank
import com.example.game.sheryadetnare.SherYadetNarePrompt
import com.example.game.sheryadetnare.SherYadetNareRulesConfig
import com.example.game.trivia.TriviaCategory
import com.example.game.trivia.TriviaCommand
import com.example.game.trivia.TriviaDifficulty
import com.example.game.trivia.TriviaPhase
import com.example.game.trivia.TriviaPlayMode
import com.example.game.trivia.TriviaRulesConfig
import com.example.game.trivia.TriviaStateMachine
import com.example.game.trivia.TriviaVariant
import com.example.governance.ParticipantStatus
import com.example.governance.PlayerId
import com.example.governance.RoomGovernanceMode
import com.example.governance.RoomId
import com.example.raft.model.ActionId
import com.example.ui.codenames.CODENAMES_BUILT_IN_PRESETS
import com.example.ui.codenames.matchingBuiltInTier
import com.example.ui.daberna.DABERNA_BUILT_IN_PRESETS
import com.example.ui.daberna.matchingBuiltInTier
import com.example.ui.esmfamil.ESM_FAMIL_BUILT_IN_PRESETS
import com.example.ui.esmfamil.matchingBuiltInTier
import com.example.ui.pantomime.PANTOMIME_BUILT_IN_PRESETS
import com.example.ui.pantomime.matchingBuiltInTier
import com.example.ui.sheryadetnare.SHER_YADET_NARE_BUILT_IN_PRESETS
import com.example.ui.sheryadetnare.matchingBuiltInTier
import com.example.ui.sheryadetnare.resolvePartyReciteJudgeAnswerFa
import com.example.ui.trivia.TRIVIA_BUILT_IN_PRESETS
import com.example.ui.trivia.matchingBuiltInTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests verifying Batch H Tier 4 built-in presets, Persian hint hygiene,
 * and every concrete blueprint bug fix across Codenames, Daberna, EsmFamil,
 * Pantomime, SherYadetNare, and Trivia.
 */
class BatchHPresetsAndBugsTest {

    private val expectedTiers = listOf(GamePresetTier.QUICK, GamePresetTier.CLASSIC, GamePresetTier.PRO)

    @Test
    fun allSixBatchHGamesExposeQuickClassicProPresetsAndRoundTrip() {
        assertEquals(expectedTiers, CODENAMES_BUILT_IN_PRESETS.map { it.tier })
        CODENAMES_BUILT_IN_PRESETS.forEach { preset ->
            assertTrue(preset.hintFa.isNotBlank())
            val parsed = CodenamesConfig.fromRawConfigMap(preset.configOverrides).getOrThrow()
            assertEquals(preset.tier, parsed.matchingBuiltInTier())
        }

        assertEquals(expectedTiers, DABERNA_BUILT_IN_PRESETS.map { it.tier })
        DABERNA_BUILT_IN_PRESETS.forEach { preset ->
            assertTrue(preset.hintFa.isNotBlank())
            val parsed = DabernaRulesConfig.fromRawConfigMap(preset.configOverrides).getOrThrow()
            assertEquals(preset.tier, parsed.matchingBuiltInTier())
        }

        assertEquals(expectedTiers, ESM_FAMIL_BUILT_IN_PRESETS.map { it.tier })
        ESM_FAMIL_BUILT_IN_PRESETS.forEach { preset ->
            assertTrue(preset.hintFa.isNotBlank())
            val parsed = EsmFamilConfig.fromRawConfigMap(preset.configOverrides).getOrThrow()
            assertEquals(preset.tier, parsed.matchingBuiltInTier())
        }

        assertEquals(expectedTiers, PANTOMIME_BUILT_IN_PRESETS.map { it.tier })
        PANTOMIME_BUILT_IN_PRESETS.forEach { preset ->
            assertTrue(preset.hintFa.isNotBlank())
            val parsed = PantomimeRulesConfig.fromRawConfigMap(preset.configOverrides).getOrThrow()
            assertEquals(preset.tier, parsed.matchingBuiltInTier())
        }

        assertEquals(expectedTiers, SHER_YADET_NARE_BUILT_IN_PRESETS.map { it.tier })
        SHER_YADET_NARE_BUILT_IN_PRESETS.forEach { preset ->
            assertTrue(preset.hintFa.isNotBlank())
            val parsed = SherYadetNareRulesConfig.fromRawConfigMap(preset.configOverrides).getOrThrow()
            assertEquals(preset.tier, parsed.matchingBuiltInTier())
        }

        assertEquals(expectedTiers, TRIVIA_BUILT_IN_PRESETS.map { it.tier })
        TRIVIA_BUILT_IN_PRESETS.forEach { preset ->
            assertTrue(preset.hintFa.isNotBlank())
            val parsed = TriviaRulesConfig.fromRawConfigMap(preset.configOverrides).getOrThrow()
            assertEquals(preset.tier, parsed.matchingBuiltInTier())
        }
    }

    @Test
    fun codenamesClueCheckAllowsShortSubstringsLikeAbVsAbi() {
        // False positive fixed for PnP & LAN parity
        assertFalse(CodenamesStateMachine.isClueViolatingBoardWord("اب", "ابی"))
        assertTrue(CodenamesStateMachine.isClueViolatingBoardWord("اب", "اب"))
        assertTrue(CodenamesStateMachine.isClueViolatingBoardWord("دریا", "دریاچه"))
        assertFalse(CodenamesStateMachine.isClueViolatingBoardWord("ساحل", "دریاچه"))
    }

    @Test
    fun sherYadetNareJudgeAnswerFallsBackToBankWhenSealedInLanPartyRecite() {
        val sample = PersianPoetryBank.allCouplets.first()
        val maskedPrompt = SherYadetNarePrompt(
            couplet = sample.copy(
                missingPhraseFa = "",
                distractorsFa = emptyList(),
                hintTextFa = ""
            ),
            maskedFirstHemistichFa = sample.maskedFirstHemistichFa,
            maskedSecondHemistichFa = sample.maskedSecondHemistichFa,
            optionsFa = emptyList(),
            correctOptionIndex = -1
        )
        assertEquals(sample.missingPhraseFa, resolvePartyReciteJudgeAnswerFa(maskedPrompt, viewerIsJudge = true))
        assertEquals("", resolvePartyReciteJudgeAnswerFa(maskedPrompt, viewerIsJudge = false))
    }

    @Test
    fun triviaSealedDisconnectDoesNotRevealNegativeOneAndHandoffIsCircular() {
        val p1 = PlayerId("p1")
        val p2 = PlayerId("p2")
        val p3 = PlayerId("p3")
        val participants = listOf(
            GameParticipantSnapshot(p1, "اول", 0L, ParticipantStatus.ACTIVE),
            GameParticipantSnapshot(p2, "دوم", 1L, ParticipantStatus.ACTIVE),
            GameParticipantSnapshot(p3, "سوم", 2L, ParticipantStatus.ACTIVE)
        )
        val ctx = GameSessionContext(
            roomId = RoomId("room-h"),
            governanceMode = RoomGovernanceMode.PLAYER_HOST,
            humanHostPlayerId = p1,
            participants = participants.associateBy { it.playerId },
            logIndex = 1L,
            logTerm = 1L,
            proposerPlayerId = p1,
            consensusLogicalMs = 1_000L
        )

        // 1. Sealed mode disconnect must NOT reveal correctIndex = -1
        val sealedSm = TriviaStateMachine(
            config = TriviaRulesConfig(variant = TriviaVariant.CLASSIC_10, playMode = TriviaPlayMode.SIMULTANEOUS),
            initialParticipants = participants,
            matchSeed = ByteArray(16) { it.toByte() },
            matchId = "sealed-h"
        )
        sealedSm.applyCommand(
            ctx,
            ActionId("commit-1"),
            TriviaCommand.CommitSealedQuestion(
                questionIndex = 0,
                questionId = "q_sealed_1",
                category = TriviaCategory.HISTORY_IRAN,
                difficulty = TriviaDifficulty.EASY,
                prompt = "تست مهروموم",
                options = listOf("الف", "ب", "ج", "د"),
                timerDurationSeconds = 15,
                isDoublePoints = false,
                answerCommitmentHash = ByteArray(32) { 1 },
                dealerSealedAnswerEnvelope = byteArrayOf(1, 2, 3),
                nowLogicalMs = 1_000L
            )
        )
        sealedSm.applyCommand(
            ctx.copy(proposerPlayerId = p1, logIndex = 2L),
            ActionId("ans-1"),
            TriviaCommand.SubmitAnswer(0, 1, 1_200L)
        )
        sealedSm.applyCommand(
            ctx.copy(proposerPlayerId = p2, logIndex = 3L),
            ActionId("ans-2"),
            TriviaCommand.SubmitAnswer(0, 2, 1_400L)
        )
        sealedSm.onParticipantStatusChanged(ctx.copy(logIndex = 4L), p3, ParticipantStatus.LEFT)
        assertEquals(TriviaPhase.QUESTION_ACTIVE, sealedSm.state.phase)

        // 2. Category selection handoff wraps circularly (4 players so 2 remain after 2 leaves)
        val p4 = PlayerId("p4")
        val fourParticipants = participants + GameParticipantSnapshot(p4, "چهارم", 3L, ParticipantStatus.ACTIVE)
        val catCtx = ctx.copy(participants = fourParticipants.associateBy { it.playerId })
        val catSm = TriviaStateMachine(
            config = TriviaRulesConfig(variant = TriviaVariant.CATEGORY_PICK, playMode = TriviaPlayMode.HOTSEAT_TURN_BASED),
            initialParticipants = fourParticipants,
            matchSeed = ByteArray(16) { 2 },
            matchId = "cat-h"
        )
        assertEquals(TriviaPhase.CATEGORY_SELECTION, catSm.state.phase)
        catSm.onParticipantStatusChanged(catCtx.copy(logIndex = 5L), p1, ParticipantStatus.LEFT)
        assertEquals(p2, catSm.state.categoryPickerPlayerId)
        catSm.onParticipantStatusChanged(catCtx.copy(logIndex = 6L), p2, ParticipantStatus.LEFT)
        assertEquals(p3, catSm.state.categoryPickerPlayerId)
    }

    @Test
    fun esmFamilHostFallbackAllowsActivePlayerToEditScoreWhenHostLeaves() {
        val p1 = PlayerId("host")
        val p2 = PlayerId("guest1")
        val p3 = PlayerId("guest2")
        val participants = listOf(
            GameParticipantSnapshot(p1, "میزبان", 0L, ParticipantStatus.ACTIVE),
            GameParticipantSnapshot(p2, "مهمان۱", 1L, ParticipantStatus.ACTIVE),
            GameParticipantSnapshot(p3, "مهمان۲", 2L, ParticipantStatus.ACTIVE)
        )
        val config = EsmFamilConfig(categories = listOf("اسم", "فامیل", "شهر"), totalRounds = 1, stopThreshold = 1)
        val sm = EsmFamilStateMachine(config, participants, ByteArray(16) { 7 }, "ef-h")
        val ctx = GameSessionContext(
            roomId = RoomId("room-ef"),
            governanceMode = RoomGovernanceMode.PLAYER_HOST,
            humanHostPlayerId = p1,
            participants = participants.associateBy { it.playerId },
            logIndex = 1L,
            logTerm = 1L,
            proposerPlayerId = p1,
            consensusLogicalMs = 1_000L
        )
        sm.applyCommand(
            ctx,
            ActionId("start_r1"),
            EsmFamilCommand.StartRound(1, 500L)
        )
        val emptyAnswers = mapOf("اسم" to "", "فامیل" to "", "شهر" to "")
        sm.applyCommand(
            ctx.copy(proposerPlayerId = null, logIndex = 2L),
            ActionId("stop"),
            EsmFamilCommand.PressStop(p1, 1, emptyAnswers, 1_000L)
        )
        val round = sm.state.currentRound!!
        var idx = 3L
        for (p in listOf(p2, p3)) {
            sm.applyCommand(
                ctx.copy(proposerPlayerId = null, logIndex = idx++, consensusLogicalMs = 1_200L),
                ActionId("flush_${p.value}"),
                EsmFamilCommand.SubmitLockFlushAnswers(
                    playerId = p,
                    roundIndex = round.roundIndex,
                    answersSnapshot = emptyAnswers,
                    nowLogicalMs = 1_200L
                )
            )
        }
        if (sm.state.phase != EsmFamilRoundPhase.REVIEW_AND_SCORING) {
            sm.applyCommand(
                ctx.copy(logIndex = idx++, consensusLogicalMs = 20_000L),
                ActionId("expire_flush"),
                EsmFamilCommand.ExpireLockFlushGrace(round.roundIndex, 20_000L)
            )
        }
        assertEquals(EsmFamilRoundPhase.REVIEW_AND_SCORING, sm.state.phase)

        // While host is active, non-host is rejected
        val rejected = sm.applyCommand(
            ctx.copy(proposerPlayerId = p2, logIndex = idx++),
            ActionId("edit_guest_blocked"),
            EsmFamilCommand.SetWordScore(p2, round.roundIndex, p2, "اسم", EsmFamilConstants.SCORE_INVALID)
        )
        assertTrue(rejected is GameTransitionOutcome.Rejected)

        // Once host leaves, remaining active player can edit scores (fallback)
        val afterHostLeft = participants.map {
            if (it.playerId == p1) it.copy(status = ParticipantStatus.LEFT) else it
        }.associateBy { it.playerId }
        sm.onParticipantStatusChanged(ctx.copy(participants = afterHostLeft, logIndex = idx++), p1, ParticipantStatus.LEFT)
        val allowed = sm.applyCommand(
            ctx.copy(participants = afterHostLeft, proposerPlayerId = p2, logIndex = idx++),
            ActionId("edit_guest_fallback"),
            EsmFamilCommand.SetWordScore(p2, round.roundIndex, p2, "اسم", EsmFamilConstants.SCORE_INVALID)
        )
        assertTrue(allowed is GameTransitionOutcome.Applied)
    }
}
