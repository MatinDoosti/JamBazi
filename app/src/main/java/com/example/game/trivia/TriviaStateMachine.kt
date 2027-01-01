package com.example.game.trivia

import com.example.game.core.GameParticipantSnapshot
import com.example.game.core.GameSessionContext
import com.example.game.core.GameSessionStateMachine
import com.example.game.core.GameTransitionOutcome
import com.example.game.core.PlayerMatchStanding
import com.example.governance.ParticipantStatus
import com.example.governance.PlayerId
import com.example.governance.RoomGovernanceMode
import com.example.governance.RoomId
import com.example.raft.model.ActionId
import java.nio.ByteBuffer

/**
 * ماشین وضعیت قطعی و چندنفره بازی #۲۱: «اطلاعات عمومی».
 * پشتیبانی از ۱ تا ۶ بازیکن، ۴ گونه بازی، ۳ راهنمای کلاسیک و دو الگوی:
 * - `SIMULTANEOUS` (LAN و تک‌نفره با ربات): همه بازیکنان هم‌زمان به یک سوال پاسخ می‌دهند.
 * - `HOTSEAT_TURN_BASED` (Pass-and-Play): هر بازیکن در نوبت خودش یک سوال اختصاصی می‌گیرد (بدون پرده حریم خصوصی).
 */
class TriviaStateMachine(
    config: TriviaRulesConfig = TriviaRulesConfig(),
    initialParticipants: List<GameParticipantSnapshot>,
    matchSeed: ByteArray,
    private val matchId: String = "trivia-local"
) : GameSessionStateMachine<TriviaMatchState, TriviaCommand> {

    override val gameId: String = TriviaConstants.GAME_ID

    private val seedLong: Long = deriveSeed(matchSeed)
    private var internalState: TriviaMatchState
    private var plannedDeck: List<TriviaQuestion> = emptyList()
    private val appliedActionIds = LinkedHashSet<ActionId>()
    private var questionStartedAtLogicalMs: Long? = null

    init {
        val orderedParticipants = initialParticipants
            .sortedWith(compareBy<GameParticipantSnapshot> { it.joinOrder }.thenBy { it.playerId.value })
        val seats = orderedParticipants.map { it.playerId }.ifEmpty {
            listOf(PlayerId("p1"))
        }
        val playersMap = orderedParticipants.mapIndexed { idx, p ->
            p.playerId to TriviaPlayerState(
                playerId = p.playerId,
                displayName = p.displayName,
                seatIndex = idx
            )
        }.toMap().ifEmpty {
            mapOf(seats[0] to TriviaPlayerState(seats[0], "شما", 0))
        }
        internalState = buildInitialState(config, orderedParticipants, seats, playersMap)
    }

    private fun buildInitialState(
        config: TriviaRulesConfig,
        orderedParticipants: List<GameParticipantSnapshot>,
        seats: List<PlayerId>,
        playersMap: Map<PlayerId, TriviaPlayerState>
    ): TriviaMatchState {
        val totalPlanned = when (config.playMode) {
            TriviaPlayMode.SIMULTANEOUS -> config.variant.totalQuestions
            TriviaPlayMode.HOTSEAT_TURN_BASED -> {
                val perPlayerRounds = when (config.variant) {
                    TriviaVariant.CLASSIC_10 -> 5
                    TriviaVariant.SPEED_BLITZ -> 6
                    TriviaVariant.SURVIVAL_3_LIVES -> 10
                    TriviaVariant.CATEGORY_PICK -> 5
                }
                perPlayerRounds * seats.size
            }
        }
        val totalRounds = if (config.playMode == TriviaPlayMode.HOTSEAT_TURN_BASED) {
            (totalPlanned / seats.size.coerceAtLeast(1)).coerceAtLeast(1)
        } else {
            totalPlanned
        }

        val seedHex = seedLong.toULong().toString(16)
        val firstPlayer = seats.first()

        if (config.variant == TriviaVariant.CATEGORY_PICK) {
            plannedDeck = emptyList()
            val offered = TriviaQuestionBank.offerThreeCategories(
                focusCategories = config.focusCategories,
                excludeIds = emptySet(),
                seed = seedLong xor 0x3A5BL
            )
            return TriviaMatchState(
                matchId = matchId,
                config = config,
                participants = orderedParticipants,
                seatOrder = seats,
                phase = TriviaPhase.CATEGORY_SELECTION,
                playersById = playersMap,
                currentQuestionIndex = 0,
                totalPlannedQuestions = totalPlanned,
                currentQuestion = null,
                timerDurationSeconds = config.variant.baseTimerSeconds,
                isDoublePointsQuestion = false,
                activePlayerId = firstPlayer,
                categoryPickerPlayerId = firstPlayer,
                offeredCategories = offered,
                roundNumber = 1,
                totalRounds = totalRounds,
                standings = TriviaRulesEngine.computeStandings(playersMap.values, config.variant),
                matchSeedHex = seedHex
            )
        }

        plannedDeck = TriviaQuestionBank.buildBalancedDeck(
            count = totalPlanned,
            seed = seedLong,
            focusCategories = config.focusCategories
        )
        val firstQuestion = plannedDeck.firstOrNull()
        val used = firstQuestion?.let { setOf(it.id) } ?: emptySet()
        return TriviaMatchState(
            matchId = matchId,
            config = config,
            participants = orderedParticipants,
            seatOrder = seats,
            phase = TriviaPhase.QUESTION_ACTIVE,
            playersById = playersMap,
            currentQuestionIndex = 0,
            totalPlannedQuestions = totalPlanned,
            currentQuestion = firstQuestion,
            timerDurationSeconds = config.variant.baseTimerSeconds,
            isDoublePointsQuestion = TriviaRulesEngine.isDoublePointsQuestion(config.variant, 0, totalPlanned),
            activePlayerId = firstPlayer,
            categoryPickerPlayerId = firstPlayer,
            usedQuestionIds = used,
            roundNumber = 1,
            totalRounds = totalRounds,
            standings = TriviaRulesEngine.computeStandings(playersMap.values, config.variant),
            matchSeedHex = seedHex
        )
    }

    override val state: TriviaMatchState
        get() = internalState

    override val isMatchFinished: Boolean
        get() = internalState.phase == TriviaPhase.MATCH_FINISHED

    override val finalStandings: List<PlayerMatchStanding>
        get() = TriviaRulesEngine.toPlayerMatchStandings(internalState.standings)

    fun applyCommandForActor(
        actorPlayerId: PlayerId,
        command: TriviaCommand,
        seqOverride: Long? = null
    ): GameTransitionOutcome {
        val seq = seqOverride ?: (internalState.sequenceNumber + 1L)
        val context = GameSessionContext(
            roomId = RoomId(matchId),
            governanceMode = RoomGovernanceMode.PLAYER_HOST,
            humanHostPlayerId = internalState.alivePlayerIds.firstOrNull() ?: internalState.seatOrder.first(),
            participants = internalState.participants.associateBy { it.playerId },
            logIndex = seq,
            logTerm = 1L
        )
        return applyCommandInternal(context, ActionId("trivia-$matchId-$seq-actor:${actorPlayerId.value}|"), command, actorPlayerId)
    }

    override fun applyCommand(
        context: GameSessionContext,
        actionId: ActionId,
        command: TriviaCommand
    ): GameTransitionOutcome {
        if (actionId in appliedActionIds) {
            return GameTransitionOutcome.Rejected("فرمان تکراری رد شد.")
        }
        val actor = resolveActorFromActionId(actionId, context)
            ?: return GameTransitionOutcome.Rejected("فرستنده فرمان مشخص نیست.")
        appliedActionIds.add(actionId)
        val outcome = applyCommandInternal(context, actionId, command, actor)
        if (outcome is GameTransitionOutcome.Rejected) {
            appliedActionIds.remove(actionId)
        }
        return outcome
    }

    private fun applyCommandInternal(
        context: GameSessionContext,
        actionId: ActionId,
        command: TriviaCommand,
        actor: PlayerId
    ): GameTransitionOutcome {
        val st = internalState
        if (actor !in st.playersById) {
            return GameTransitionOutcome.Rejected("شما عضو این مسابقه نیستید.")
        }
        return when (command) {
            is TriviaCommand.CommitSealedQuestion -> handleCommitSealedQuestion(st, actor, command)
            is TriviaCommand.RevealQuestionAnswer -> handleRevealQuestionAnswer(context, st, actor, command)
            is TriviaCommand.RevealFiftyFifty -> handleRevealFiftyFifty(st, actor, command)
            is TriviaCommand.SelectVariant -> handleSelectVariant(context, st, actor, command)
            is TriviaCommand.PickCategory -> handlePickCategory(st, actor, command)
            is TriviaCommand.UseLifeline -> handleUseLifeline(context, st, actor, command)
            is TriviaCommand.SubmitAnswer -> handleSubmitAnswer(context, st, actor, command)
            is TriviaCommand.TimeoutRound -> handleTimeoutRound(context, st, actor, command)
            is TriviaCommand.AdvanceRound -> handleAdvanceRound(context, st, actor, command)
        }
    }

    private fun handleSelectVariant(
        context: GameSessionContext,
        st: TriviaMatchState,
        actor: PlayerId,
        command: TriviaCommand.SelectVariant
    ): GameTransitionOutcome {
        if (st.phase == TriviaPhase.MATCH_FINISHED) {
            return GameTransitionOutcome.Rejected("مسابقه به پایان رسیده است.")
        }
        val hostId = context.humanHostPlayerId ?: st.seatOrder.firstOrNull()
        if (hostId != null && actor != hostId) {
            return GameTransitionOutcome.Rejected("فقط میزبان می‌تواند گونه بازی را تغییر دهد.")
        }
        if (
            st.currentQuestionIndex > 0 ||
            st.currentAnswers.isNotEmpty() ||
            st.playersById.values.any { it.usedLifelines.isNotEmpty() }
        ) {
            return GameTransitionOutcome.Rejected("تغییر گونه فقط در ابتدای مسابقه مجاز است.")
        }
        val resetPlayers = st.playersById.mapValues { (_, p) ->
            TriviaPlayerState(playerId = p.playerId, displayName = p.displayName, seatIndex = p.seatIndex)
        }
        val updated = buildInitialState(
            config = st.config.copy(variant = command.variant),
            orderedParticipants = st.participants,
            seats = st.seatOrder,
            playersMap = resetPlayers
        ).copy(
            sequenceNumber = st.sequenceNumber + 1L,
            lastEventLogicalMs = maxOf(st.lastEventLogicalMs, command.nowLogicalMs)
        )
        questionStartedAtLogicalMs = if (command.nowLogicalMs > 0L) command.nowLogicalMs else null
        internalState = updated
        return GameTransitionOutcome.Applied("trivia_variant_selected")
    }

    private fun handlePickCategory(
        st: TriviaMatchState,
        actor: PlayerId,
        command: TriviaCommand.PickCategory
    ): GameTransitionOutcome {
        if (st.phase != TriviaPhase.CATEGORY_SELECTION) {
            return GameTransitionOutcome.Rejected("الان زمان انتخاب موضوع نیست.")
        }
        if (actor != st.categoryPickerPlayerId) {
            return GameTransitionOutcome.Rejected("نوبت انتخاب موضوع با بازیکن دیگری است.")
        }
        if (st.offeredCategories.isNotEmpty() && command.category !in st.offeredCategories) {
            return GameTransitionOutcome.Rejected("این دسته در گزینه‌های پیشنهادی نیست.")
        }
        if (st.isSealedMode) {
            internalState = st.copy(
                pendingCategoryForDealer = command.category,
                currentQuestion = null,
                currentAnswerCommitmentHash = null,
                dealerSealedAnswerEnvelope = ByteArray(0),
                eliminatedOptionIndicesByPlayer = emptyMap(),
                pendingFiftyFiftyPlayers = emptySet(),
                currentAnswers = emptyMap(),
                submittedPlayerIds = emptySet(),
                pendingRevealAfterAnswers = false,
                sequenceNumber = st.sequenceNumber + 1L,
                lastEventLogicalMs = maxOf(st.lastEventLogicalMs, command.nowLogicalMs)
            )
            return GameTransitionOutcome.Applied("trivia_category_picked_awaiting_seal")
        }
        val nextQuestion = TriviaQuestionBank.pickFreshQuestion(
            category = command.category,
            excludeIds = st.usedQuestionIds,
            seed = seedLong xor (st.currentQuestionIndex * 997L) xor command.category.ordinal.toLong()
        ) ?: return GameTransitionOutcome.Rejected("سوال تازه‌ای برای این دسته یافت نشد.")

        val updated = st.copy(
            phase = TriviaPhase.QUESTION_ACTIVE,
            currentQuestion = nextQuestion,
            timerDurationSeconds = st.config.variant.baseTimerSeconds,
            isDoublePointsQuestion = TriviaRulesEngine.isDoublePointsQuestion(
                st.config.variant,
                st.currentQuestionIndex,
                st.totalPlannedQuestions
            ),
            eliminatedOptionIndicesByPlayer = emptyMap(),
            currentAnswers = emptyMap(),
            submittedPlayerIds = emptySet(),
            usedQuestionIds = st.usedQuestionIds + nextQuestion.id,
            sequenceNumber = st.sequenceNumber + 1L,
            lastEventLogicalMs = maxOf(st.lastEventLogicalMs, command.nowLogicalMs)
        )
        questionStartedAtLogicalMs = if (command.nowLogicalMs > 0L) command.nowLogicalMs else null
        internalState = updated
        return GameTransitionOutcome.Applied("trivia_category_picked")
    }

    private fun handleUseLifeline(
        context: GameSessionContext,
        st: TriviaMatchState,
        actor: PlayerId,
        command: TriviaCommand.UseLifeline
    ): GameTransitionOutcome {
        if (context.proposerPlayerId != null && !st.isSealedMode) {
            return GameTransitionOutcome.Rejected("SEALED_QUESTION_REQUIRED_ON_NETWORK")
        }
        if (st.phase != TriviaPhase.QUESTION_ACTIVE || st.currentQuestion == null) {
            return GameTransitionOutcome.Rejected("راهنما فقط در حین پاسخگویی به سوال قابل استفاده است.")
        }
        if (st.pendingRevealAfterAnswers) {
            return GameTransitionOutcome.Rejected("در انتظار افشای پاسخ صحیح هستیم.")
        }
        if (st.config.playMode == TriviaPlayMode.HOTSEAT_TURN_BASED && actor != st.activePlayerId) {
            return GameTransitionOutcome.Rejected("الان نوبت شما نیست.")
        }
        val player = st.playersById[actor] ?: return GameTransitionOutcome.Rejected("بازیکن یافت نشد.")
        if (player.isEliminated) {
            return GameTransitionOutcome.Rejected("شما از مسابقه حذف شده‌اید.")
        }
        if (actor in st.currentAnswers) {
            return GameTransitionOutcome.Rejected("پس از ثبت پاسخ نمی‌توانید از راهنما استفاده کنید.")
        }
        if (!player.hasLifeline(command.lifeline)) {
            return GameTransitionOutcome.Rejected("این راهنما قبلاً استفاده شده است.")
        }

        val updatedPlayer = player.copy(
            usedLifelines = player.usedLifelines + command.lifeline,
            extraTimeGrantedOnQuestionIndex = if (command.lifeline == TriviaLifeline.EXTRA_TIME) {
                st.currentQuestionIndex
            } else {
                player.extraTimeGrantedOnQuestionIndex
            }
        )
        val updatedPlayers = st.playersById + (actor to updatedPlayer)

        val updated = when (command.lifeline) {
            TriviaLifeline.FIFTY_FIFTY -> {
                if (st.isSealedMode && st.currentQuestion.correctIndex == -1) {
                    st.copy(
                        playersById = updatedPlayers,
                        pendingFiftyFiftyPlayers = st.pendingFiftyFiftyPlayers + actor,
                        sequenceNumber = st.sequenceNumber + 1L,
                        lastEventLogicalMs = maxOf(st.lastEventLogicalMs, command.nowLogicalMs)
                    )
                } else {
                    val eliminated = TriviaRulesEngine.computeFiftyFiftyEliminations(
                        correctIndex = st.currentQuestion.correctIndex,
                        seed = seedLong xor (st.currentQuestionIndex * 31L) xor actor.value.hashCode().toLong()
                    )
                    st.copy(
                        playersById = updatedPlayers,
                        eliminatedOptionIndicesByPlayer = st.eliminatedOptionIndicesByPlayer + (actor to eliminated),
                        sequenceNumber = st.sequenceNumber + 1L,
                        lastEventLogicalMs = maxOf(st.lastEventLogicalMs, command.nowLogicalMs)
                    )
                }
            }
            TriviaLifeline.EXTRA_TIME -> {
                st.copy(
                    playersById = updatedPlayers,
                    sequenceNumber = st.sequenceNumber + 1L,
                    lastEventLogicalMs = maxOf(st.lastEventLogicalMs, command.nowLogicalMs)
                )
            }
            TriviaLifeline.SKIP_SWAP -> {
                if (st.config.playMode == TriviaPlayMode.SIMULTANEOUS && st.currentAnswers.isNotEmpty()) {
                    return GameTransitionOutcome.Rejected("پس از ثبت پاسخ دیگران امکان تعویض سوال وجود ندارد.")
                }
                if (st.isSealedMode) {
                    val refundedPlayers = updatedPlayers.toMutableMap()
                    for (affectedId in st.eliminatedOptionIndicesByPlayer.keys + st.pendingFiftyFiftyPlayers) {
                        if (affectedId != actor) {
                            val p = refundedPlayers[affectedId] ?: continue
                            refundedPlayers[affectedId] = p.copy(
                                usedLifelines = p.usedLifelines - TriviaLifeline.FIFTY_FIFTY
                            )
                        }
                    }
                    internalState = st.copy(
                        playersById = refundedPlayers,
                        currentQuestion = null,
                        currentAnswerCommitmentHash = null,
                        dealerSealedAnswerEnvelope = ByteArray(0),
                        pendingCategoryForDealer = st.currentQuestion.category,
                        eliminatedOptionIndicesByPlayer = emptyMap(),
                        pendingFiftyFiftyPlayers = emptySet(),
                        currentAnswers = emptyMap(),
                        submittedPlayerIds = emptySet(),
                        pendingRevealAfterAnswers = false,
                        sequenceNumber = st.sequenceNumber + 1L,
                        lastEventLogicalMs = maxOf(st.lastEventLogicalMs, command.nowLogicalMs)
                    )
                    return GameTransitionOutcome.Applied("trivia_swap_awaiting_seal")
                }
                val replacement = TriviaQuestionBank.pickFreshQuestion(
                    category = st.currentQuestion.category,
                    excludeIds = st.usedQuestionIds,
                    seed = seedLong xor (st.sequenceNumber * 131L) xor 0x5A17L
                ) ?: return GameTransitionOutcome.Rejected("سوال جایگزینی موجود نیست.")
                // Refund FIFTY_FIFTY lifeline for any other player who already spent it on the swapped-out question.
                val refundedPlayers = updatedPlayers.toMutableMap()
                for (affectedId in st.eliminatedOptionIndicesByPlayer.keys) {
                    if (affectedId != actor) {
                        val p = refundedPlayers[affectedId] ?: continue
                        refundedPlayers[affectedId] = p.copy(
                            usedLifelines = p.usedLifelines - TriviaLifeline.FIFTY_FIFTY
                        )
                    }
                }
                questionStartedAtLogicalMs = if (command.nowLogicalMs > 0L) command.nowLogicalMs else null
                st.copy(
                    playersById = refundedPlayers,
                    currentQuestion = replacement,
                    usedQuestionIds = st.usedQuestionIds + replacement.id,
                    eliminatedOptionIndicesByPlayer = emptyMap(),
                    currentAnswers = emptyMap(),
                    submittedPlayerIds = emptySet(),
                    sequenceNumber = st.sequenceNumber + 1L,
                    lastEventLogicalMs = maxOf(st.lastEventLogicalMs, command.nowLogicalMs)
                )
            }
        }
        internalState = updated
        return GameTransitionOutcome.Applied("trivia_lifeline_used")
    }

    private fun handleSubmitAnswer(
        context: GameSessionContext,
        st: TriviaMatchState,
        actor: PlayerId,
        command: TriviaCommand.SubmitAnswer
    ): GameTransitionOutcome {
        if (context.proposerPlayerId != null && !st.isSealedMode) {
            return GameTransitionOutcome.Rejected("SEALED_QUESTION_REQUIRED_ON_NETWORK")
        }
        if (st.phase != TriviaPhase.QUESTION_ACTIVE || st.currentQuestion == null) {
            return GameTransitionOutcome.Rejected("در حال حاضر سوال فعالی وجود ندارد.")
        }
        if (st.pendingRevealAfterAnswers) {
            return GameTransitionOutcome.Rejected("در انتظار افشای پاسخ صحیح از سوی پخش‌کننده هستیم.")
        }
        if (command.questionIndex != st.currentQuestionIndex) {
            return GameTransitionOutcome.Rejected("این پاسخ متعلق به سوال قبلی است.")
        }
        if (st.config.playMode == TriviaPlayMode.HOTSEAT_TURN_BASED && actor != st.activePlayerId) {
            return GameTransitionOutcome.Rejected("الان نوبت شما نیست.")
        }
        val player = st.playersById[actor] ?: return GameTransitionOutcome.Rejected("بازیکن یافت نشد.")
        if (player.isEliminated) {
            return GameTransitionOutcome.Rejected("شما از مسابقه حذف شده‌اید.")
        }
        if (actor in st.currentAnswers) {
            return GameTransitionOutcome.Rejected("پاسخ شما قبلاً ثبت شده است.")
        }

        if (command.optionIndex !in -1..3) {
            return GameTransitionOutcome.Rejected("گزینه انتخاب‌شده نامعتبر است.")
        }
        val actorStatus = st.participants.firstOrNull { it.playerId == actor }?.status
        if (actorStatus == ParticipantStatus.LEFT || actorStatus == ParticipantStatus.KICKED) {
            return GameTransitionOutcome.Rejected("بازیکن از مسابقه خارج شده است.")
        }
        val eliminatedForActor = st.eliminatedOptionIndicesByPlayer[actor].orEmpty()
        if (command.optionIndex != -1 && command.optionIndex in eliminatedForActor) {
            return GameTransitionOutcome.Rejected("این گزینه با راهنمای ۵۰/۵۰ حذف شده است.")
        }

        val effectiveTimer = st.effectiveTimerSecondsFor(actor)
        val maxTimerMs = effectiveTimer * 1000L
        val qStart = questionStartedAtLogicalMs
        val logicalElapsedMs = if (qStart != null && qStart > 0L && command.nowLogicalMs > qStart) {
            command.nowLogicalMs - qStart
        } else {
            0L
        }
        val clampedElapsedMs = maxOf(command.elapsedMs.coerceAtLeast(0L), logicalElapsedMs).coerceIn(0L, maxTimerMs)
        if (st.isSealedMode) {
            val pendingAnswer = TriviaSubmittedAnswer(
                playerId = actor,
                optionIndex = command.optionIndex,
                elapsedMs = clampedElapsedMs,
                isCorrect = false,
                pointsAwarded = 0,
                speedBonus = 0,
                streakBonus = 0,
                wasDoublePoints = st.isDoublePointsQuestion
            )
            val updatedAnswers = st.currentAnswers + (actor to pendingAnswer)
            val requiredRespondents = if (st.config.playMode == TriviaPlayMode.HOTSEAT_TURN_BASED) {
                setOf(st.activePlayerId)
            } else {
                st.alivePlayerIds.toSet()
            }
            val allAnswered = requiredRespondents.all { it in updatedAnswers }
            internalState = st.copy(
                currentAnswers = updatedAnswers,
                submittedPlayerIds = updatedAnswers.keys,
                pendingRevealAfterAnswers = allAnswered,
                sequenceNumber = st.sequenceNumber + 1L,
                lastEventLogicalMs = maxOf(st.lastEventLogicalMs, command.nowLogicalMs)
            )
            return GameTransitionOutcome.Applied(if (allAnswered) "trivia_awaiting_answer_reveal" else "trivia_answer_recorded_sealed")
        }
        val isCorrect = command.optionIndex == st.currentQuestion.correctIndex
        val breakdown = TriviaRulesEngine.scoreAnswer(
            isCorrect = isCorrect,
            elapsedMs = clampedElapsedMs,
            timerDurationSeconds = effectiveTimer,
            previousStreak = player.currentStreak,
            isDoublePoints = st.isDoublePointsQuestion
        )
        val nextLives = if (st.config.variant == TriviaVariant.SURVIVAL_3_LIVES && !isCorrect) {
            (player.livesRemaining - 1).coerceAtLeast(0)
        } else {
            player.livesRemaining
        }
        val nowEliminated = st.config.variant == TriviaVariant.SURVIVAL_3_LIVES && nextLives <= 0

        val updatedPlayer = player.copy(
            score = player.score + breakdown.pointsAwarded,
            livesRemaining = nextLives,
            isEliminated = nowEliminated,
            currentStreak = breakdown.newStreak,
            bestStreak = maxOf(player.bestStreak, breakdown.newStreak),
            correctCount = player.correctCount + if (isCorrect) 1 else 0,
            answeredCount = player.answeredCount + 1,
            totalAnswerTimeMs = player.totalAnswerTimeMs + clampedElapsedMs
        )
        val updatedPlayers = st.playersById + (actor to updatedPlayer)
        val answer = TriviaSubmittedAnswer(
            playerId = actor,
            optionIndex = command.optionIndex,
            elapsedMs = clampedElapsedMs,
            isCorrect = isCorrect,
            pointsAwarded = breakdown.pointsAwarded,
            speedBonus = breakdown.speedBonus,
            streakBonus = breakdown.streakBonus,
            wasDoublePoints = st.isDoublePointsQuestion
        )
        val updatedAnswers = st.currentAnswers + (actor to answer)

        // چه زمانی وارد فاز ANSWER_REVEAL شویم؟
        val requiredRespondents = if (st.config.playMode == TriviaPlayMode.HOTSEAT_TURN_BASED) {
            setOf(st.activePlayerId)
        } else {
            // بازیکنان زنده و حاضری که قبل از این سوال زنده بودند
            st.alivePlayerIds.toSet()
        }
        val allAnswered = requiredRespondents.all { it in updatedAnswers }

        val updatedStandings = TriviaRulesEngine.computeStandings(updatedPlayers.values, st.config.variant)
        val updated = if (allAnswered) {
            st.copy(
                phase = TriviaPhase.ANSWER_REVEAL,
                playersById = updatedPlayers,
                currentAnswers = updatedAnswers,
                submittedPlayerIds = updatedAnswers.keys,
                lastReveal = TriviaRoundReveal(
                    questionIndex = st.currentQuestionIndex,
                    questionId = st.currentQuestion.id,
                    correctIndex = st.currentQuestion.correctIndex,
                    funFact = st.currentQuestion.funFact,
                    answersByPlayer = updatedAnswers
                ),
                standings = updatedStandings,
                sequenceNumber = st.sequenceNumber + 1L,
                lastEventLogicalMs = maxOf(st.lastEventLogicalMs, command.nowLogicalMs)
            )
        } else {
            st.copy(
                playersById = updatedPlayers,
                currentAnswers = updatedAnswers,
                submittedPlayerIds = updatedAnswers.keys,
                standings = updatedStandings,
                sequenceNumber = st.sequenceNumber + 1L,
                lastEventLogicalMs = maxOf(st.lastEventLogicalMs, command.nowLogicalMs)
            )
        }
        internalState = updated
        return GameTransitionOutcome.Applied("trivia_answer_submitted")
    }

    private fun handleTimeoutRound(
        context: GameSessionContext,
        st: TriviaMatchState,
        actor: PlayerId,
        command: TriviaCommand.TimeoutRound
    ): GameTransitionOutcome {
        if (st.phase != TriviaPhase.QUESTION_ACTIVE || st.currentQuestion == null) {
            return GameTransitionOutcome.Rejected("سوال فعالی برای پایان زمان وجود ندارد.")
        }
        if (command.questionIndex != st.currentQuestionIndex) {
            return GameTransitionOutcome.Rejected("اندیس سوال نامعتبر است.")
        }
        val hostId = context.humanHostPlayerId ?: st.alivePlayerIds.firstOrNull() ?: st.seatOrder.firstOrNull()
        val actorState = st.playersById[actor]
        if (hostId != null && actor != hostId) {
            return GameTransitionOutcome.Rejected("فقط میزبان مجاز به پایان دادن به زمان سوال است.")
        }
        val isHost = hostId != null && actor == hostId
        if (!isHost && actorState?.isEliminated == true && st.alivePlayerIds.isNotEmpty()) {
            return GameTransitionOutcome.Rejected("بازیکن حذف‌شده مجاز به ارسال فرمان نیست.")
        }

        val pendingActors = if (st.config.playMode == TriviaPlayMode.HOTSEAT_TURN_BASED) {
            listOf(st.activePlayerId).filter { it !in st.currentAnswers }
        } else {
            st.alivePlayerIds.filter { it !in st.currentAnswers }
        }
        val qStart = questionStartedAtLogicalMs
        if (pendingActors.isNotEmpty() && qStart != null && qStart > 0L) {
            val requiredWaitMs = pendingActors.maxOf { st.effectiveTimerSecondsFor(it) * 1000L }
            if (command.nowLogicalMs <= 0L || command.nowLogicalMs < qStart + requiredWaitMs) {
                return GameTransitionOutcome.Rejected("زمان پاسخگویی به سوال هنوز به پایان نرسیده است.")
            }
        }

        if (st.isSealedMode) {
            val updatedAnswers = st.currentAnswers.toMutableMap()
            for (pid in pendingActors) {
                val effMs = st.effectiveTimerSecondsFor(pid) * 1000L
                updatedAnswers[pid] = TriviaSubmittedAnswer(
                    playerId = pid,
                    optionIndex = -1,
                    elapsedMs = effMs,
                    isCorrect = false,
                    pointsAwarded = 0,
                    speedBonus = 0,
                    streakBonus = 0,
                    wasDoublePoints = st.isDoublePointsQuestion
                )
            }
            internalState = st.copy(
                currentAnswers = updatedAnswers,
                submittedPlayerIds = updatedAnswers.keys,
                pendingRevealAfterAnswers = true,
                sequenceNumber = st.sequenceNumber + 1L,
                lastEventLogicalMs = maxOf(st.lastEventLogicalMs, command.nowLogicalMs)
            )
            return GameTransitionOutcome.Applied("trivia_timeout_awaiting_reveal")
        }
        val updatedPlayers = st.playersById.toMutableMap()
        val updatedAnswers = st.currentAnswers.toMutableMap()
        for (pid in pendingActors) {
            val p = updatedPlayers[pid] ?: continue
            val effMs = st.effectiveTimerSecondsFor(pid) * 1000L
            val nextLives = if (st.config.variant == TriviaVariant.SURVIVAL_3_LIVES) {
                (p.livesRemaining - 1).coerceAtLeast(0)
            } else {
                p.livesRemaining
            }
            updatedPlayers[pid] = p.copy(
                livesRemaining = nextLives,
                isEliminated = st.config.variant == TriviaVariant.SURVIVAL_3_LIVES && nextLives <= 0,
                currentStreak = 0,
                answeredCount = p.answeredCount + 1,
                totalAnswerTimeMs = p.totalAnswerTimeMs + effMs
            )
            updatedAnswers[pid] = TriviaSubmittedAnswer(
                playerId = pid,
                optionIndex = -1,
                elapsedMs = effMs,
                isCorrect = false,
                pointsAwarded = 0,
                speedBonus = 0,
                streakBonus = 0,
                wasDoublePoints = st.isDoublePointsQuestion
            )
        }
        val updated = st.copy(
            phase = TriviaPhase.ANSWER_REVEAL,
            playersById = updatedPlayers,
            currentAnswers = updatedAnswers,
            submittedPlayerIds = updatedAnswers.keys,
            lastReveal = TriviaRoundReveal(
                questionIndex = st.currentQuestionIndex,
                questionId = st.currentQuestion.id,
                correctIndex = st.currentQuestion.correctIndex,
                funFact = st.currentQuestion.funFact,
                answersByPlayer = updatedAnswers
            ),
            standings = TriviaRulesEngine.computeStandings(updatedPlayers.values, st.config.variant),
            sequenceNumber = st.sequenceNumber + 1L,
            lastEventLogicalMs = maxOf(st.lastEventLogicalMs, command.nowLogicalMs)
        )
        internalState = updated
        return GameTransitionOutcome.Applied("trivia_round_timeout")
    }

    private fun handleAdvanceRound(
        context: GameSessionContext,
        st: TriviaMatchState,
        actor: PlayerId,
        command: TriviaCommand.AdvanceRound
    ): GameTransitionOutcome {
        if (st.phase != TriviaPhase.ANSWER_REVEAL) {
            return GameTransitionOutcome.Rejected("ابتدا باید پاسخ این سوال نمایش داده شود.")
        }
        val hostId = context.humanHostPlayerId ?: st.alivePlayerIds.firstOrNull() ?: st.seatOrder.firstOrNull()
        val isAuthorized = (hostId != null && actor == hostId) || actor == st.activePlayerId
        if (!isAuthorized) {
            return GameTransitionOutcome.Rejected("فقط میزبان یا بازیکن فعال می‌تواند به سوال بعدی برود.")
        }
        val isHost = hostId != null && actor == hostId
        if (!isHost && st.playersById[actor]?.isEliminated == true && st.alivePlayerIds.isNotEmpty()) {
            return GameTransitionOutcome.Rejected("بازیکن حذف‌شده مجاز به پیشبرد بازی نیست.")
        }

        val aliveAfter = st.alivePlayerIds
        val survivalEnded = st.config.variant == TriviaVariant.SURVIVAL_3_LIVES && (
            (st.seatOrder.size > 1 && aliveAfter.size <= 1) ||
                aliveAfter.isEmpty()
            )
        val nextIndex = st.currentQuestionIndex + 1
        val reachedLimit = nextIndex >= st.totalPlannedQuestions

        if (survivalEnded || reachedLimit) {
            val standings = TriviaRulesEngine.computeStandings(st.playersById.values, st.config.variant)
            val finished = st.copy(
                phase = TriviaPhase.MATCH_FINISHED,
                standings = standings,
                winnerPlayerId = TriviaRulesEngine.determineWinner(standings),
                sequenceNumber = st.sequenceNumber + 1L,
                lastEventLogicalMs = maxOf(st.lastEventLogicalMs, command.nowLogicalMs)
            )
            internalState = finished
            return GameTransitionOutcome.Applied("trivia_match_finished")
        }

        val nextActivePlayer = if (st.config.playMode == TriviaPlayMode.HOTSEAT_TURN_BASED) {
            findNextAliveSeat(st.seatOrder, st.activePlayerId, st.playersById)
        } else {
            st.alivePlayerIds.firstOrNull() ?: st.seatOrder.first()
        }
        val nextPicker = findNextAliveSeat(st.seatOrder, st.categoryPickerPlayerId, st.playersById)
        val nextRoundNum = if (st.config.playMode == TriviaPlayMode.HOTSEAT_TURN_BASED) {
            (nextIndex / st.seatOrder.size.coerceAtLeast(1)) + 1
        } else {
            nextIndex + 1
        }

        if (st.config.variant == TriviaVariant.CATEGORY_PICK) {
            val offered = TriviaQuestionBank.offerThreeCategories(
                focusCategories = st.config.focusCategories,
                excludeIds = st.usedQuestionIds,
                seed = seedLong xor (nextIndex * 1009L) xor 0x3A5BL
            )
            val updated = st.copy(
                phase = TriviaPhase.CATEGORY_SELECTION,
                currentQuestionIndex = nextIndex,
                currentQuestion = null,
                activePlayerId = if (st.config.playMode == TriviaPlayMode.HOTSEAT_TURN_BASED) nextActivePlayer else nextPicker,
                categoryPickerPlayerId = nextPicker,
                offeredCategories = offered,
                eliminatedOptionIndicesByPlayer = emptyMap(),
                currentAnswers = emptyMap(),
                submittedPlayerIds = emptySet(),
                roundNumber = nextRoundNum,
                sequenceNumber = st.sequenceNumber + 1L,
                lastEventLogicalMs = maxOf(st.lastEventLogicalMs, command.nowLogicalMs)
            )
            questionStartedAtLogicalMs = null
            internalState = updated
            return GameTransitionOutcome.Applied("trivia_next_category_pick")
        }

        if (st.isSealedMode) {
            val updated = st.copy(
                phase = TriviaPhase.QUESTION_ACTIVE,
                currentQuestionIndex = nextIndex,
                currentQuestion = null,
                currentAnswerCommitmentHash = null,
                dealerSealedAnswerEnvelope = ByteArray(0),
                pendingCategoryForDealer = null,
                pendingRevealAfterAnswers = false,
                pendingFiftyFiftyPlayers = emptySet(),
                timerDurationSeconds = st.config.variant.baseTimerSeconds,
                isDoublePointsQuestion = TriviaRulesEngine.isDoublePointsQuestion(
                    st.config.variant,
                    nextIndex,
                    st.totalPlannedQuestions
                ),
                activePlayerId = nextActivePlayer,
                eliminatedOptionIndicesByPlayer = emptyMap(),
                currentAnswers = emptyMap(),
                submittedPlayerIds = emptySet(),
                roundNumber = nextRoundNum,
                sequenceNumber = st.sequenceNumber + 1L,
                lastEventLogicalMs = maxOf(st.lastEventLogicalMs, command.nowLogicalMs)
            )
            questionStartedAtLogicalMs = null
            internalState = updated
            return GameTransitionOutcome.Applied("trivia_next_question_awaiting_seal")
        }
        val nextQuestion = plannedDeck.getOrNull(nextIndex)
            ?: TriviaQuestionBank.pickFreshQuestion(
                category = TriviaCategory.entries[nextIndex % TriviaCategory.entries.size],
                excludeIds = st.usedQuestionIds,
                seed = seedLong xor (nextIndex * 773L)
            )
        if (nextQuestion == null) {
            val standings = TriviaRulesEngine.computeStandings(st.playersById.values, st.config.variant)
            val finished = st.copy(
                phase = TriviaPhase.MATCH_FINISHED,
                standings = standings,
                winnerPlayerId = TriviaRulesEngine.determineWinner(standings),
                sequenceNumber = st.sequenceNumber + 1L,
                lastEventLogicalMs = maxOf(st.lastEventLogicalMs, command.nowLogicalMs)
            )
            internalState = finished
            return GameTransitionOutcome.Applied("trivia_match_finished")
        }

        val updated = st.copy(
            phase = TriviaPhase.QUESTION_ACTIVE,
            currentQuestionIndex = nextIndex,
            currentQuestion = nextQuestion,
            timerDurationSeconds = st.config.variant.baseTimerSeconds,
            isDoublePointsQuestion = TriviaRulesEngine.isDoublePointsQuestion(
                st.config.variant,
                nextIndex,
                st.totalPlannedQuestions
            ),
            activePlayerId = nextActivePlayer,
            eliminatedOptionIndicesByPlayer = emptyMap(),
            currentAnswers = emptyMap(),
            submittedPlayerIds = emptySet(),
            usedQuestionIds = st.usedQuestionIds + nextQuestion.id,
            roundNumber = nextRoundNum,
            sequenceNumber = st.sequenceNumber + 1L,
            lastEventLogicalMs = maxOf(st.lastEventLogicalMs, command.nowLogicalMs)
        )
        questionStartedAtLogicalMs = if (command.nowLogicalMs > 0L) command.nowLogicalMs else null
        internalState = updated
        return GameTransitionOutcome.Applied("trivia_next_question")
    }

    private fun handleCommitSealedQuestion(
        st: TriviaMatchState,
        actor: PlayerId,
        cmd: TriviaCommand.CommitSealedQuestion
    ): GameTransitionOutcome {
        if (st.phase == TriviaPhase.MATCH_FINISHED) {
            return GameTransitionOutcome.Rejected("مسابقه به پایان رسیده است.")
        }
        if (st.dealerPlayerId != null && actor != st.dealerPlayerId && !com.example.game.bot.BotPlayerCatalog.isBotPlayerId(actor)) {
            return GameTransitionOutcome.Rejected("ONLY_DEALER_CAN_COMMIT_TRIVIA_QUESTION")
        }
        val allowedInitial = !st.isSealedMode && st.currentAnswers.isEmpty() && st.currentQuestionIndex == cmd.questionIndex
        val allowedNextOrSwap = st.isSealedMode && st.currentQuestion == null && st.currentQuestionIndex == cmd.questionIndex
        if (!allowedInitial && !allowedNextOrSwap) {
            return GameTransitionOutcome.Rejected("INVALID_SEALED_QUESTION_TRANSITION")
        }
        if (cmd.options.size != 4 ||
            cmd.answerCommitmentHash.size != com.example.game.core.HiddenStateCommitHelper.HASH_SIZE_BYTES ||
            cmd.dealerSealedAnswerEnvelope.isEmpty()
        ) {
            return GameTransitionOutcome.Rejected("INVALID_TRIVIA_COMMITMENT")
        }
        val maskedQuestion = TriviaQuestion(
            id = cmd.questionId,
            category = cmd.category,
            difficulty = cmd.difficulty,
            prompt = cmd.prompt,
            options = cmd.options.toList(),
            correctIndex = -1,
            funFact = ""
        )
        questionStartedAtLogicalMs = if (cmd.nowLogicalMs > 0L) cmd.nowLogicalMs else null
        internalState = st.copy(
            phase = TriviaPhase.QUESTION_ACTIVE,
            isSealedMode = true,
            dealerPlayerId = st.dealerPlayerId ?: actor,
            currentQuestion = maskedQuestion,
            currentAnswerCommitmentHash = cmd.answerCommitmentHash.copyOf(),
            dealerSealedAnswerEnvelope = cmd.dealerSealedAnswerEnvelope.copyOf(),
            timerDurationSeconds = cmd.timerDurationSeconds.coerceAtLeast(1),
            isDoublePointsQuestion = cmd.isDoublePoints,
            pendingCategoryForDealer = null,
            pendingRevealAfterAnswers = false,
            pendingFiftyFiftyPlayers = emptySet(),
            eliminatedOptionIndicesByPlayer = emptyMap(),
            currentAnswers = emptyMap(),
            submittedPlayerIds = emptySet(),
            usedQuestionIds = st.usedQuestionIds + cmd.questionId,
            answerIntegrityVerified = null,
            sequenceNumber = st.sequenceNumber + 1L,
            lastEventLogicalMs = maxOf(st.lastEventLogicalMs, cmd.nowLogicalMs)
        )
        return GameTransitionOutcome.Applied("trivia_sealed_question_committed")
    }

    private fun handleRevealQuestionAnswer(
        context: GameSessionContext,
        st: TriviaMatchState,
        actor: PlayerId,
        cmd: TriviaCommand.RevealQuestionAnswer
    ): GameTransitionOutcome {
        if (!st.isSealedMode || !st.pendingRevealAfterAnswers) {
            return GameTransitionOutcome.Rejected("NO_PENDING_TRIVIA_REVEAL")
        }
        val dealer = st.dealerPlayerId ?: return GameTransitionOutcome.Rejected("MISSING_TRIVIA_DEALER")
        if (actor != dealer && !com.example.game.bot.BotPlayerCatalog.isBotPlayerId(actor)) {
            return GameTransitionOutcome.Rejected("ONLY_DEALER_CAN_REVEAL_TRIVIA_ANSWER")
        }
        val q = st.currentQuestion ?: return GameTransitionOutcome.Rejected("NO_ACTIVE_QUESTION")
        if (cmd.questionIndex != st.currentQuestionIndex) {
            return GameTransitionOutcome.Rejected("QUESTION_INDEX_MISMATCH")
        }
        val valid = com.example.game.core.HiddenStateCommitHelper.verifyScopedCommitment(
            expectedHash = st.currentAnswerCommitmentHash,
            roomId = context.roomId,
            gameId = gameId,
            matchId = st.matchId,
            roundNumber = cmd.questionIndex + 1,
            playerId = dealer,
            payload = TriviaQuestionDealer.encodeCanonicalAnswer(q.id, cmd.correctIndex, cmd.funFact),
            salt = cmd.salt
        )
        if (!valid) {
            internalState = st.copy(
                cheatingDetected = true,
                answerIntegrityVerified = false,
                sequenceNumber = st.sequenceNumber + 1L,
                lastEventLogicalMs = maxOf(st.lastEventLogicalMs, cmd.nowLogicalMs)
            )
            return GameTransitionOutcome.Rejected("CHEATING_DETECTED:TRIVIA_ANSWER_COMMITMENT_MISMATCH")
        }
        val updatedPlayers = st.playersById.toMutableMap()
        val scoredAnswers = LinkedHashMap<PlayerId, TriviaSubmittedAnswer>(st.currentAnswers.size)
        for ((pid, pending) in st.currentAnswers) {
            val player = updatedPlayers[pid] ?: continue
            val isCorrect = pending.optionIndex == cmd.correctIndex
            val effTimer = st.effectiveTimerSecondsFor(pid)
            val breakdown = TriviaRulesEngine.scoreAnswer(
                isCorrect = isCorrect,
                elapsedMs = pending.elapsedMs,
                timerDurationSeconds = effTimer,
                previousStreak = player.currentStreak,
                isDoublePoints = st.isDoublePointsQuestion
            )
            val nextLives = if (st.config.variant == TriviaVariant.SURVIVAL_3_LIVES && !isCorrect) {
                (player.livesRemaining - 1).coerceAtLeast(0)
            } else {
                player.livesRemaining
            }
            val nowEliminated = st.config.variant == TriviaVariant.SURVIVAL_3_LIVES && nextLives <= 0
            updatedPlayers[pid] = player.copy(
                score = player.score + breakdown.pointsAwarded,
                livesRemaining = nextLives,
                isEliminated = nowEliminated,
                currentStreak = breakdown.newStreak,
                bestStreak = maxOf(player.bestStreak, breakdown.newStreak),
                correctCount = player.correctCount + if (isCorrect) 1 else 0,
                answeredCount = player.answeredCount + 1,
                totalAnswerTimeMs = player.totalAnswerTimeMs + pending.elapsedMs
            )
            scoredAnswers[pid] = pending.copy(
                isCorrect = isCorrect,
                pointsAwarded = breakdown.pointsAwarded,
                speedBonus = breakdown.speedBonus,
                streakBonus = breakdown.streakBonus
            )
        }
        val standings = TriviaRulesEngine.computeStandings(updatedPlayers.values, st.config.variant)
        internalState = st.copy(
            phase = TriviaPhase.ANSWER_REVEAL,
            playersById = updatedPlayers,
            currentQuestion = q.copy(correctIndex = cmd.correctIndex, funFact = cmd.funFact),
            currentAnswers = scoredAnswers,
            submittedPlayerIds = scoredAnswers.keys,
            pendingRevealAfterAnswers = false,
            answerIntegrityVerified = true,
            lastReveal = TriviaRoundReveal(
                questionIndex = st.currentQuestionIndex,
                questionId = q.id,
                correctIndex = cmd.correctIndex,
                funFact = cmd.funFact,
                answersByPlayer = scoredAnswers
            ),
            standings = standings,
            sequenceNumber = st.sequenceNumber + 1L,
            lastEventLogicalMs = maxOf(st.lastEventLogicalMs, cmd.nowLogicalMs)
        )
        return GameTransitionOutcome.Applied("trivia_answer_revealed_verified")
    }

    private fun handleRevealFiftyFifty(
        st: TriviaMatchState,
        actor: PlayerId,
        cmd: TriviaCommand.RevealFiftyFifty
    ): GameTransitionOutcome {
        if (!st.isSealedMode || st.phase != TriviaPhase.QUESTION_ACTIVE) {
            return GameTransitionOutcome.Rejected("NO_PENDING_FIFTY_FIFTY")
        }
        if (actor != st.dealerPlayerId && !com.example.game.bot.BotPlayerCatalog.isBotPlayerId(actor)) {
            return GameTransitionOutcome.Rejected("ONLY_DEALER_CAN_REVEAL_FIFTY_FIFTY")
        }
        if (cmd.questionIndex != st.currentQuestionIndex || cmd.targetPlayerId !in st.pendingFiftyFiftyPlayers) {
            return GameTransitionOutcome.Rejected("FIFTY_FIFTY_TARGET_MISMATCH")
        }
        internalState = st.copy(
            eliminatedOptionIndicesByPlayer = st.eliminatedOptionIndicesByPlayer + (cmd.targetPlayerId to cmd.eliminatedIndices),
            pendingFiftyFiftyPlayers = st.pendingFiftyFiftyPlayers - cmd.targetPlayerId,
            sequenceNumber = st.sequenceNumber + 1L,
            lastEventLogicalMs = maxOf(st.lastEventLogicalMs, cmd.nowLogicalMs)
        )
        return GameTransitionOutcome.Applied("trivia_fifty_fifty_revealed")
    }

    private fun findNextAliveSeat(
        seats: List<PlayerId>,
        current: PlayerId,
        players: Map<PlayerId, TriviaPlayerState>
    ): PlayerId {
        if (seats.isEmpty()) return current
        val startIdx = seats.indexOf(current).coerceAtLeast(0)
        for (offset in 1..seats.size) {
            val candidate = seats[(startIdx + offset) % seats.size]
            if (players[candidate]?.isEliminated != true) return candidate
        }
        return current
    }

    override fun onParticipantStatusChanged(
        context: GameSessionContext,
        playerId: PlayerId,
        newStatus: ParticipantStatus
    ): GameTransitionOutcome? {
        val st = internalState
        if (playerId !in st.playersById) return null
        val updatedParticipants = st.participants.map { p ->
            if (p.playerId == playerId) p.copy(status = newStatus) else p
        }
        val updatedState = st.copy(participants = updatedParticipants)
        val isPermanentLeave = newStatus == ParticipantStatus.LEFT || newStatus == ParticipantStatus.KICKED
        if (!isPermanentLeave || st.phase == TriviaPhase.MATCH_FINISHED) {
            internalState = updatedState
            return null
        }

        val remainingNonDeparted = updatedParticipants
            .filter { it.status != ParticipantStatus.LEFT && it.status != ParticipantStatus.KICKED }
            .map { it.playerId }
            .toSet()
        if (st.seatOrder.size > 1 && remainingNonDeparted.size < 2) {
            val standings = TriviaRulesEngine.computeStandings(
                updatedState.playersById.values.filter { it.playerId in remainingNonDeparted }.ifEmpty { updatedState.playersById.values },
                updatedState.config.variant
            )
            internalState = updatedState.copy(
                phase = TriviaPhase.MATCH_FINISHED,
                standings = standings,
                winnerPlayerId = TriviaRulesEngine.determineWinner(standings),
                sequenceNumber = st.sequenceNumber + 1L,
                lastEventLogicalMs = st.lastEventLogicalMs + 1L
            )
            return GameTransitionOutcome.Applied("trivia_match_finished_insufficient_players")
        }

        val nextAlive = updatedState.alivePlayerIds
        val seatOrderList = st.seatOrder.ifEmpty { updatedState.playersById.keys.toList() }
        fun nextAliveCircularAfter(departing: PlayerId): PlayerId? {
            if (nextAlive.isEmpty()) return null
            val startIdx = seatOrderList.indexOf(departing)
            if (startIdx < 0) return nextAlive.firstOrNull()
            for (step in 1..seatOrderList.size) {
                val candidate = seatOrderList[(startIdx + step) % seatOrderList.size]
                if (candidate in nextAlive) return candidate
            }
            return nextAlive.firstOrNull()
        }

        if (st.phase == TriviaPhase.CATEGORY_SELECTION && st.categoryPickerPlayerId == playerId) {
            val nextPicker = nextAliveCircularAfter(playerId) ?: st.categoryPickerPlayerId
            internalState = updatedState.copy(
                categoryPickerPlayerId = nextPicker,
                activePlayerId = nextPicker,
                sequenceNumber = st.sequenceNumber + 1L,
                lastEventLogicalMs = st.lastEventLogicalMs + 1L
            )
            return GameTransitionOutcome.Applied("trivia_picker_handoff_on_leave")
        }

        if (st.phase == TriviaPhase.QUESTION_ACTIVE && st.currentQuestion != null) {
            if (st.config.playMode == TriviaPlayMode.HOTSEAT_TURN_BASED && st.activePlayerId == playerId) {
                val nextActive = nextAliveCircularAfter(playerId) ?: st.activePlayerId
                internalState = updatedState.copy(
                    activePlayerId = nextActive,
                    sequenceNumber = st.sequenceNumber + 1L,
                    lastEventLogicalMs = st.lastEventLogicalMs + 1L
                )
                return GameTransitionOutcome.Applied("trivia_active_handoff_on_leave")
            }
            // In sealed mode (correctIndex == -1), never reveal an invalid -1 answer!
            // Keep QUESTION_ACTIVE so the dealer's lifecycle driver publishes the real unsealed reveal.
            if (st.currentQuestion.correctIndex >= 0 &&
                nextAlive.isNotEmpty() &&
                nextAlive.all { it in updatedState.currentAnswers }
            ) {
                internalState = updatedState.copy(
                    phase = TriviaPhase.ANSWER_REVEAL,
                    lastReveal = TriviaRoundReveal(
                        questionIndex = st.currentQuestionIndex,
                        questionId = st.currentQuestion.id,
                        correctIndex = st.currentQuestion.correctIndex,
                        funFact = st.currentQuestion.funFact,
                        answersByPlayer = updatedState.currentAnswers
                    ),
                    sequenceNumber = st.sequenceNumber + 1L,
                    lastEventLogicalMs = st.lastEventLogicalMs + 1L
                )
                return GameTransitionOutcome.Applied("trivia_reveal_after_leave")
            }
        }

        internalState = updatedState.copy(
            sequenceNumber = st.sequenceNumber + 1L,
            lastEventLogicalMs = st.lastEventLogicalMs + 1L
        )
        return GameTransitionOutcome.Applied("trivia_participant_left")
    }

    override fun onEarlyTermination(context: GameSessionContext): GameTransitionOutcome {
        val st = internalState
        if (st.phase == TriviaPhase.MATCH_FINISHED) {
            return GameTransitionOutcome.Applied("already_finished")
        }
        val standings = TriviaRulesEngine.computeStandings(st.playersById.values, st.config.variant)
        internalState = st.copy(
            phase = TriviaPhase.MATCH_FINISHED,
            standings = standings,
            winnerPlayerId = TriviaRulesEngine.determineWinner(standings),
            sequenceNumber = st.sequenceNumber + 1L,
            lastEventLogicalMs = st.lastEventLogicalMs + 1L
        )
        return GameTransitionOutcome.Applied("trivia_early_termination")
    }

    private fun resolveActorFromActionId(
        actionId: ActionId,
        context: GameSessionContext
    ): PlayerId? {
        val raw = actionId.value
        val marker = "-actor:"
        val start = raw.lastIndexOf(marker)
        val parsed = if (start >= 0) {
            val after = raw.substring(start + marker.length)
            val end = after.indexOf('|').takeIf { it >= 0 } ?: after.length
            val rawActor = after.substring(0, end).trim()
            if (rawActor.isNotEmpty()) {
                val candidate = PlayerId(rawActor)
                if (candidate in context.participants && candidate in internalState.playersById) candidate else null
            } else {
                null
            }
        } else {
            null
        }
        val proposer = context.proposerPlayerId
        if (proposer != null) {
            return when {
                parsed != null && com.example.game.bot.BotPlayerCatalog.isBotPlayerId(parsed) -> parsed
                parsed != null && parsed != proposer -> null
                proposer in context.participants && proposer in internalState.playersById -> proposer
                else -> null
            }
        }
        return parsed
    }

    private fun deriveSeed(bytes: ByteArray): Long {
        if (bytes.size >= 8) {
            return ByteBuffer.wrap(bytes, 0, 8).long
        }
        var acc = 0x9E3779B97F4A7C15UL.toLong()
        for (b in bytes) {
            acc = (acc * 31L) xor (b.toLong() and 0xFFL)
        }
        return acc
    }
}
