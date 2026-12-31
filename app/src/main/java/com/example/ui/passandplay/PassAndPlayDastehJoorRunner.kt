package com.example.ui.passandplay

import com.example.domain.model.BotDifficulty
import com.example.game.carddeck.DeckSlotRef
import com.example.game.core.GameParticipantSnapshot
import com.example.game.core.GameSessionContext
import com.example.game.core.GameTransitionOutcome
import com.example.governance.PlayerId
import com.example.governance.RoomGovernanceMode
import com.example.governance.RoomId
import com.example.raft.model.ActionId
import com.example.game.dastehjoor.DastehJoorBotAi
import com.example.game.dastehjoor.DastehJoorCardInstance
import com.example.game.dastehjoor.DastehJoorCommand
import com.example.game.dastehjoor.DastehJoorConfig
import com.example.game.dastehjoor.DastehJoorConstants
import com.example.game.dastehjoor.DastehJoorDealer
import com.example.game.dastehjoor.DastehJoorMode
import com.example.game.dastehjoor.DastehJoorPhase
import com.example.game.dastehjoor.DastehJoorState
import com.example.game.dastehjoor.DastehJoorStateMachine
import com.example.security.CryptoSecureRandom
import java.security.MessageDigest

/**
 * اجرای آفلاین بازی «دسته‌جور» در ۲ حالت:
 * ۱) تک‌نفره با ۲ تا ۷ ربات هوشمند (`Solo-AI`) با زمان واکنش انسانی
 * ۲) چندنفره روی یک گوشی (`Pass-and-Play`) با پرده حریم خصوصی و صفحه اسلپ چندلمسی شعاعی
 */
internal class PassAndPlayDastehJoorRunner(
    private val participantsList: List<GameParticipantSnapshot>,
    private val matchSeed: ByteArray,
    val orderedPlayerIds: List<PlayerId>,
    val rulesConfig: DastehJoorConfig = DastehJoorConfig(),
    val botPlayerIds: Set<PlayerId> = emptySet(),
    val botDifficulty: BotDifficulty = BotDifficulty.MEDIUM,
    private val onOutcome: (GameTransitionOutcome) -> Unit
) {
    private val sm = DastehJoorStateMachine(
        config = rulesConfig,
        initialParticipants = participantsList,
        matchSeed = matchSeed,
        matchId = if (botPlayerIds.isNotEmpty()) "solo-dasteh-joor" else "pnp-dasteh-joor"
    )
    private val rng = CryptoSecureRandom()
    private val roomId = RoomId("local-dasteh-joor")
    private var logicalClockMs = 1_000L
    private var actionSeq = 1L
    private var raceOpenedUptimeMs = 0L
    private val pnpSlapOrder = mutableListOf<Int>()

    init {
        dealNextRound()
    }

    val state: DastehJoorState
        get() = sm.state

    val isSoloMode: Boolean
        get() = botPlayerIds.isNotEmpty()

    val humanPlayerId: PlayerId?
        get() = if (isSoloMode) orderedPlayerIds.firstOrNull { it !in botPlayerIds } else null

    val multiTouchSlappedOrder: List<Int>
        get() = pnpSlapOrder.toList()

    fun localHandFor(playerId: PlayerId): List<DastehJoorCardInstance> =
        sm.state.unsealedHandsByPlayer[playerId].orEmpty()

    fun redactedStateFor(viewerId: PlayerId?): DastehJoorState =
        sm.state.redactedForViewer(viewerId)

    fun dealNextRound(): Boolean {
        val roundSeed = MessageDigest.getInstance("SHA-256")
            .digest(matchSeed + byteArrayOf(sm.state.roundIndex.toByte()))
        val generated = DastehJoorDealer.generateLocalDeal(
            config = rulesConfig,
            seatOrder = orderedPlayerIds,
            matchSeed = roundSeed,
            roundIndex = sm.state.roundIndex,
            deckEpoch = sm.state.deckEpoch,
            random = rng
        )
        pnpSlapOrder.clear()
        return dispatch(orderedPlayerIds.first(), generated.command)
    }

    fun passCard(actorPlayerId: PlayerId, outgoingSlotRef: DeckSlotRef): Boolean {
        val st = sm.state
        val cmd: DastehJoorCommand = if (st.config.mode == DastehJoorMode.FAST_SIMULTANEOUS) {
            DastehJoorCommand.SubmitSimultaneousPass(
                actorPlayerId = actorPlayerId,
                roundIndex = st.roundIndex,
                expectedPassSeq = st.passSeq,
                outgoingSlotRef = outgoingSlotRef,
                nowLogicalMs = nextLogicalMs()
            )
        } else {
            DastehJoorCommand.PassCard(
                actorPlayerId = actorPlayerId,
                roundIndex = st.roundIndex,
                expectedPassSeq = st.passSeq,
                outgoingSlotRef = outgoingSlotRef,
                nowLogicalMs = nextLogicalMs()
            )
        }
        return dispatch(actorPlayerId, cmd)
    }

    fun claimHand(claimantPlayerId: PlayerId, isBluffDeclaration: Boolean): Boolean {
        val st = sm.state
        val ok = dispatch(
            claimantPlayerId,
            DastehJoorCommand.ClaimHand(
                claimantPlayerId = claimantPlayerId,
                roundIndex = st.roundIndex,
                isBluffDeclaration = isBluffDeclaration,
                nowLogicalMs = nextLogicalMs()
            )
        )
        if (ok) {
            pnpSlapOrder.clear()
            raceOpenedUptimeMs = androidSafeUptimeMs()
        }
        return ok
    }

    fun slapHand(playerId: PlayerId, localReactionMs: Long, clientClaimedAtMs: Long = 0L): Boolean {
        val st = sm.state
        val idx = orderedPlayerIds.indexOf(playerId)
        val ok = dispatch(
            playerId,
            DastehJoorCommand.SlapHand(
                playerId = playerId,
                raceEpoch = st.raceEpoch,
                localReactionMs = localReactionMs.coerceAtLeast(0L),
                clientClaimedAtMs = clientClaimedAtMs,
                nowLogicalMs = maxOf(st.raceStartedLogicalMs + localReactionMs.coerceAtLeast(0L), nextLogicalMs())
            )
        )
        if (ok && idx >= 0 && idx !in pnpSlapOrder) {
            pnpSlapOrder += idx
        }
        return ok
    }

    fun handleMultiTouchSlap(playerIndex: Int, eventUptimeMs: Long): Boolean {
        val pid = orderedPlayerIds.getOrNull(playerIndex) ?: return false
        val base = if (raceOpenedUptimeMs > 0L) raceOpenedUptimeMs else eventUptimeMs
        val reactionMs = (eventUptimeMs - base).coerceAtLeast(DastehJoorConstants.MIN_VALID_REACTION_MS)
        return slapHand(pid, reactionMs, eventUptimeMs)
    }

    fun advanceNextRound(): Boolean {
        val st = sm.state
        val ok = dispatch(
            orderedPlayerIds.first(),
            DastehJoorCommand.AdvanceNextRound(
                completedRoundIndex = st.roundIndex,
                nowLogicalMs = nextLogicalMs()
            )
        )
        if (ok && sm.state.phase == DastehJoorPhase.DEALING_PENDING) {
            dealNextRound()
        }
        return ok
    }

    fun resumeAfterBluff(): Boolean {
        val st = sm.state
        return dispatch(
            orderedPlayerIds.first(),
            DastehJoorCommand.ResumeAfterBluffReveal(
                raceEpoch = st.raceEpoch,
                nowLogicalMs = nextLogicalMs()
            )
        )
    }

    /**
     * گام ربات‌ها در حالت تک‌نفره (پاس، ادعای «دست!» و اسلپ با زمان واکنش انسانی).
     */
    fun stepSoloBotsIfReady(): Boolean {
        if (!isSoloMode) return false
        val st = sm.state
        when (st.phase) {
            DastehJoorPhase.PASSING_TURN, DastehJoorPhase.PASSING_SIMULTANEOUS -> {
                // اول بررسی ۴تایی شدن دست ربات‌ها
                val topScore = st.scoresByPlayer.values.maxOrNull() ?: 0
                for (botId in botPlayerIds) {
                    val hand = localHandFor(botId)
                    if (hand.size != DastehJoorConstants.CARDS_PER_CATEGORY) continue
                    val rngDet = DastehJoorBotAi.deterministicRng(st.matchId, st.roundIndex, st.passSeq, botId)
                    val decision = DastehJoorBotAi.shouldClaimHand(
                        hand = hand,
                        bluffEnabled = rulesConfig.bluffEnabled,
                        difficulty = botDifficulty,
                        isLeadingOrTied = (st.scoresByPlayer[botId] ?: 0) >= topScore,
                        rng = rngDet
                    )
                    if (decision.shouldClaim) {
                        return claimHand(botId, decision.isBluff)
                    }
                }
                // سپس پاس ربات
                val botToMove = when (st.phase) {
                    DastehJoorPhase.PASSING_TURN -> st.activePlayerId?.takeIf { it in botPlayerIds }
                    DastehJoorPhase.PASSING_SIMULTANEOUS -> botPlayerIds.firstOrNull { it !in st.pendingSimultaneousPasses }
                } ?: return false
                val hand = localHandFor(botToMove)
                if (hand.isEmpty()) return false
                val chosen = DastehJoorBotAi.chooseCardToPass(
                    hand = hand,
                    forbiddenSlotRef = st.lastReceivedSlotByPlayer[botToMove],
                    difficulty = botDifficulty,
                    rng = DastehJoorBotAi.deterministicRng(st.matchId, st.roundIndex, st.passSeq + 5, botToMove)
                )
                return passCard(botToMove, chosen.slotRef)
            }

            DastehJoorPhase.HAND_SLAP_RACE -> {
                val human = humanPlayerId
                // منتظر می‌مانیم تا بازیکن انسانی ضربه بزند یا فقط ربات باقی مانده باشد
                if (human != null && human !in st.raceSlapsByPlayer) return false
                val pendingBot = botPlayerIds.firstOrNull { it !in st.raceSlapsByPlayer } ?: return false
                val detRng = DastehJoorBotAi.deterministicRng(st.matchId, st.roundIndex, st.raceEpoch, pendingBot)
                val reaction = if (st.raceIsBluff && !DastehJoorBotAi.shouldSlapDuringBluff(botDifficulty, detRng)) {
                    DastehJoorConstants.MAX_VALID_REACTION_MS + 1L
                } else {
                    DastehJoorBotAi.sampleReactionTimeMs(botDifficulty, detRng)
                }
                return slapHand(pendingBot, reaction)
            }

            else -> return false
        }
    }

    fun computeRouting(): PassAndPlayRunnerRouting {
        val st = sm.state
        val active = when {
            isSoloMode -> humanPlayerId ?: orderedPlayerIds.first()
            st.phase == DastehJoorPhase.PASSING_TURN -> st.activePlayerId ?: orderedPlayerIds.first()
            st.phase == DastehJoorPhase.PASSING_SIMULTANEOUS ->
                orderedPlayerIds.firstOrNull { it !in st.simultaneousReadyPlayers } ?: orderedPlayerIds.first()
            else -> orderedPlayerIds.first()
        }
        val needsPrivacy = !isSoloMode &&
            (st.phase == DastehJoorPhase.PASSING_TURN || st.phase == DastehJoorPhase.PASSING_SIMULTANEOUS)
        return PassAndPlayRunnerRouting(
            activePlayerId = active,
            pendingPrivacyPlayerId = if (needsPrivacy) active else null,
            secretContextKey = if (needsPrivacy) "dj:${st.roundIndex}:${st.passSeq}:${active.value}" else null,
            modeLabelFa = "دسته‌جور",
            isMatchFinished = st.phase == DastehJoorPhase.MATCH_FINISHED
        )
    }

    private fun dispatch(proposer: PlayerId, command: DastehJoorCommand): Boolean {
        val outcome = sm.applyCommand(
            context = GameSessionContext(
                roomId = roomId,
                governanceMode = RoomGovernanceMode.PLAYER_HOST,
                humanHostPlayerId = orderedPlayerIds.firstOrNull(),
                participants = participantsList.associateBy { it.playerId },
                logIndex = actionSeq,
                logTerm = 1L,
                proposerPlayerId = proposer,
                consensusLogicalMs = nextLogicalMs()
            ),
            actionId = ActionId("dj-local-${actionSeq++}"),
            command = command
        )
        onOutcome(outcome)
        return outcome is GameTransitionOutcome.Applied
    }

    private fun nextLogicalMs(): Long {
        logicalClockMs += 50L
        return logicalClockMs
    }

    private fun androidSafeUptimeMs(): Long = runCatching {
        android.os.SystemClock.elapsedRealtime()
    }.getOrDefault(System.nanoTime() / 1_000_000L)
}
