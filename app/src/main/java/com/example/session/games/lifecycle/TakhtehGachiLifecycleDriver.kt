package com.example.session.games.lifecycle

import com.example.game.core.FuzzyMatchResult
import com.example.game.core.HiddenStateSealerHook
import com.example.game.core.PersianFuzzyMatcher
import com.example.game.esmfamil.PersianWordNormalizer
import com.example.game.takhtehgachi.ChalkStroke
import com.example.game.takhtehgachi.TakhtehGachiCommand
import com.example.game.takhtehgachi.TakhtehGachiConstants
import com.example.game.takhtehgachi.TakhtehGachiGuessOutcome
import com.example.game.takhtehgachi.TakhtehGachiPhase
import com.example.game.takhtehgachi.TakhtehGachiState
import com.example.game.takhtehgachi.TakhtehGachiWireCodec
import com.example.game.takhtehgachi.TakhtehGachiWord
import com.example.game.takhtehgachi.TakhtehGachiWordBank
import com.example.game.takhtehgachi.TakhtehGachiWordSealer
import com.example.governance.PlayerId
import com.example.governance.RoomId
import com.example.governance.RoomPhase
import com.example.raft.core.ProposalResult
import com.example.raft.model.ActionId
import com.example.raft.model.VersionedPayloadEnvelope
import com.example.security.HpkePublicKey
import com.example.security.PrivatePayloadSealer
import com.example.security.SecurityRandom
import com.example.session.games.SessionBotCoordinator
import com.example.ui.motion.GamePacingConfig
import java.util.concurrent.atomic.AtomicInteger

/**
 * درایور چرخه حیات «تخته گچی» روی ترد Actor:
 * - مهروموم HPKE سه گزینه و واژه فعال برای کلید X25519 نقاش
 * - آشکارسازی حرف راهنمای ثانیه ۳۰ (و اختیاری ۶۰)
 * - بررسی ضدنشت حدس‌های خصوصی دریافتی روی `JBSM` (بدون نشت متن درست/نزدیک در Raft!)
 * - مدیریت تایم‌اوت نقاشی، فرصت سرقت ۱۰ ثانیه‌ای، مهلت ۱۰ ثانیه بازگشت نقاش، و پیشروی خودکار نوبت
 * - نگهداری موقت `liveCanvasDeltaStroke` در RAM برای بازسازی روان ۶۰fps
 */
internal class TakhtehGachiLifecycleDriver(
    private val botCoordinator: SessionBotCoordinator
) {
    private val proposedActionIds = HashSet<ActionId>()
    private val dealerChoicesByTurn = LinkedHashMap<String, List<Pair<TakhtehGachiWord, ByteArray>>>()
    private val dealerActiveWordByTurn = LinkedHashMap<String, TakhtehGachiWord>()
    private var cachedTurnKey: String? = null
    private var localOpenedChoices: List<TakhtehGachiWord> = emptyList()
    private var localOpenedActiveWord: TakhtehGachiWord? = null
    private var localLiveStroke: ChalkStroke? = null
    private var closeHintSeq = AtomicInteger(0)

    fun localChoices(): List<TakhtehGachiWord> = localOpenedChoices
    fun localActiveWord(): TakhtehGachiWord? = localOpenedActiveWord
    fun localLiveStroke(): ChalkStroke? = localLiveStroke
    fun closeHintSeq(): Int = closeHintSeq.get()

    fun dealerWordForChoice(matchId: String, turnNumber: Int, choiceIndex: Int): Pair<TakhtehGachiWord, ByteArray>? =
        dealerChoicesByTurn["$matchId:t$turnNumber"]?.getOrNull(choiceIndex)

    fun dealerActiveWord(matchId: String, turnNumber: Int): TakhtehGachiWord? =
        dealerActiveWordByTurn["$matchId:t$turnNumber"]

    fun onDealerSelectedWord(matchId: String, turnNumber: Int, word: TakhtehGachiWord) {
        dealerActiveWordByTurn["$matchId:t$turnNumber"] = word
    }

    fun onLiveCanvasDelta(stroke: ChalkStroke, isStrokeEnd: Boolean) {
        localLiveStroke = if (isStrokeEnd) null else stroke
    }

    fun onPrivateCloseHintReceived() {
        closeHintSeq.incrementAndGet()
    }

    /**
     * بررسی ضدنشت یک حدس تایپی خصوصی توسط پخش‌کننده فنی روی `JBSM`:
     * - درست: فقط اعلام «فلانی درست حدس زد!» در Raft بدون متن کلمه
     * - نزدیک: هیچ مدخلی در Raft! فقط پیام خصوصی «نزدیک شدی!» برای همان بازیکن
     * - غلط: ثبت عمومی حدس غلط (صرفاً وقتی هیچ همپوشانی نزدیکی با جواب ندارد)
     */
    fun handlePrivateGuessAsDealer(
        state: TakhtehGachiState,
        dealerPlayerId: PlayerId,
        guesserPlayerId: PlayerId,
        turnNumber: Int,
        rawGuess: String,
        nowMs: Long,
        enqueueCommand: (ActionId, VersionedPayloadEnvelope) -> Unit,
        sendPrivateCloseHint: (PlayerId, String, Int) -> Unit
    ) {
        if (state.phase != TakhtehGachiPhase.DRAWING || state.turnNumber != turnNumber) return
        val secretWord = dealerActiveWordByTurn["${state.matchId}:t$turnNumber"] ?: return
        val match = PersianFuzzyMatcher.match(
            guessRaw = rawGuess,
            targetRaw = secretWord.textFa,
            synonymsRaw = secretWord.synonymsFa
        )
        when (match) {
            FuzzyMatchResult.EXACT -> {
                val id = ActionId("tg-guess-ok-${state.matchId}-t$turnNumber-${guesserPlayerId.value}")
                enqueueCommand(
                    id,
                    TakhtehGachiWireCodec.encodeToEnvelope(
                        TakhtehGachiCommand.RecordGuessOutcome(
                            dealerPlayerId = dealerPlayerId,
                            guesserPlayerId = guesserPlayerId,
                            turnNumber = turnNumber,
                            outcome = TakhtehGachiGuessOutcome.CORRECT,
                            publicWrongGuessLabel = "",
                            nowLogicalMs = maxOf(state.lastEventLogicalMs + 1L, nowMs)
                        )
                    )
                )
            }
            FuzzyMatchResult.CLOSE -> {
                // ارسال صرفاً خصوصی — صفر نوشتن در Raft یا فید عمومی!
                sendPrivateCloseHint(guesserPlayerId, state.matchId, turnNumber)
            }
            FuzzyMatchResult.NONE -> {
                val cleaned = rawGuess.trim().take(36)
                if (cleaned.isNotEmpty()) {
                    val id = ActionId("tg-guess-no-${state.matchId}-t$turnNumber-${guesserPlayerId.value}-${nowMs % 100000}")
                    enqueueCommand(
                        id,
                        TakhtehGachiWireCodec.encodeToEnvelope(
                            TakhtehGachiCommand.RecordGuessOutcome(
                                dealerPlayerId = dealerPlayerId,
                                guesserPlayerId = guesserPlayerId,
                                turnNumber = turnNumber,
                                outcome = TakhtehGachiGuessOutcome.WRONG,
                                publicWrongGuessLabel = cleaned,
                                nowLogicalMs = maxOf(state.lastEventLogicalMs + 1L, nowMs)
                            )
                        )
                    )
                }
            }
        }
    }

    fun drive(
        roomId: RoomId,
        roomPhase: RoomPhase,
        completedMatchCount: Int,
        state: TakhtehGachiState?,
        localPlayerId: PlayerId,
        localHpkeKeyPair: PrivatePayloadSealer.HpkeRecipientKeyPair,
        verifiedHpkePublicKeys: Map<PlayerId, HpkePublicKey>,
        sealerHook: HiddenStateSealerHook,
        securityRandom: SecurityRandom,
        isLeader: Boolean,
        isLeaderWithCommittedNoOp: Boolean,
        nowMs: Long,
        localAnchoredRemainingMs: (String, Long, Long, Long) -> Long,
        isActionPendingOrApplied: (ActionId) -> Boolean,
        proposeCommand: (ActionId, VersionedPayloadEnvelope) -> ProposalResult,
        enqueueCommand: (ActionId, VersionedPayloadEnvelope) -> Unit,
        onErrorFa: (String) -> Unit
    ) {
        if (state == null || roomPhase != RoomPhase.IN_MATCH) {
            clearSecrets()
            return
        }
        val turnKey = "${roomId.value}:${state.matchId}:t${state.turnNumber}:sw${state.swapCount}"
        if (cachedTurnKey != turnKey) {
            cachedTurnKey = turnKey
            localOpenedChoices = emptyList()
            localOpenedActiveWord = null
            localLiveStroke = null
        }

        // ۱. مهروموم ۳ گزینه واژه توسط پخش‌کننده در ابتدای هر نوبت
        if (state.phase == TakhtehGachiPhase.WORD_CHOICES_PENDING && isLeaderWithCommittedNoOp) {
            val drawerKey = verifiedHpkePublicKeys[state.drawerPlayerId]
            val actId = ActionId("tg-choices-${state.matchId}-t${state.turnNumber}")
            if (drawerKey != null && actId !in proposedActionIds && !isActionPendingOrApplied(actId)) {
                val seed = TakhtehGachiWordBank.deterministicSeedLong(
                    roomId.value,
                    state.matchId,
                    "t${state.turnNumber}"
                )
                val choices = TakhtehGachiWordBank.drawThreeChoices(
                    config = state.config,
                    usedWordIds = state.usedWordIds,
                    seed = seed
                )
                TakhtehGachiWordSealer.sealThreeChoicesForDrawer(
                    roomId = roomId,
                    matchId = state.matchId,
                    turnNumber = state.turnNumber,
                    drawerPlayerId = state.drawerPlayerId,
                    drawerHpkeKey = drawerKey,
                    choices = choices,
                    sealerHook = sealerHook,
                    random = securityRandom
                ).onSuccess { bundle ->
                    val cmd = TakhtehGachiCommand.CommitWordChoices(
                        dealerPlayerId = localPlayerId,
                        turnNumber = state.turnNumber,
                        summaries = bundle.summaries,
                        sealedChoicesForDrawer = bundle.sealedChoicesCiphertext,
                        nowLogicalMs = maxOf(state.lastEventLogicalMs + 1L, nowMs)
                    )
                    val res = proposeCommand(actId, TakhtehGachiWireCodec.encodeToEnvelope(cmd))
                    if (res is ProposalResult.Accepted || res is ProposalResult.DuplicateActionId) {
                        proposedActionIds += actId
                        dealerChoicesByTurn["${state.matchId}:t${state.turnNumber}"] =
                            bundle.choices.zip(bundle.salts)
                    }
                }.onFailure { err ->
                    onErrorFa("خطا در آماده‌سازی واژگان «تخته گچی»: ${err.message}")
                }
            }
            return
        }

        // ۲. گشودن ۳ گزینه و واژه فعال صرفاً برای نقاش در RAM
        if (state.isSealedMode && localPlayerId == state.drawerPlayerId && state.phase != TakhtehGachiPhase.MATCH_FINISHED) {
            if (state.phase == TakhtehGachiPhase.WORD_SELECTION &&
                localOpenedChoices.isEmpty() &&
                state.sealedChoicesForDrawer.isNotEmpty()
            ) {
                TakhtehGachiWordSealer.openChoicesForDrawer(
                    roomId = roomId,
                    state = state,
                    drawerPlayerId = localPlayerId,
                    drawerHpkeKeyPair = localHpkeKeyPair,
                    sealerHook = sealerHook
                ).onSuccess { list ->
                    localOpenedChoices = list.map { it.first }
                }
            }
            if ((state.phase == TakhtehGachiPhase.DRAWING || state.phase == TakhtehGachiPhase.STEAL_WINDOW) &&
                localOpenedActiveWord == null &&
                state.sealedActiveWordForDrawer.isNotEmpty()
            ) {
                TakhtehGachiWordSealer.openActiveWordForDrawer(
                    roomId = roomId,
                    state = state,
                    drawerPlayerId = localPlayerId,
                    drawerHpkeKeyPair = localHpkeKeyPair,
                    sealerHook = sealerHook
                ).onSuccess { (word, _) ->
                    localOpenedActiveWord = word
                }
            }
        } else if (state.phase == TakhtehGachiPhase.MATCH_FINISHED) {
            clearSecrets()
            return
        }

        // ۳. لغو ایمن در صورت قطع پخش‌کننده
        if (state.dealerUnavailable && isLeader) {
            val cancelId = ActionId("tg-cancel-${state.matchId}-t${state.turnNumber}")
            if (!isActionPendingOrApplied(cancelId)) {
                proposeCommand(
                    cancelId,
                    TakhtehGachiWireCodec.encodeToEnvelope(
                        TakhtehGachiCommand.CancelDealerUnavailable(
                            turnNumber = state.turnNumber,
                            nowLogicalMs = maxOf(state.lastEventLogicalMs + 1L, nowMs)
                        )
                    )
                )
            }
            return
        }

        if (!isLeaderWithCommittedNoOp) return

        // ۴. بررسی مهلت ۱۰ ثانیه‌ای قطع اتصال نقاش
        val discStart = state.drawerDisconnectedAtLogicalMs
        if (discStart != null &&
            (state.phase == TakhtehGachiPhase.WORD_SELECTION || state.phase == TakhtehGachiPhase.DRAWING) &&
            nowMs - discStart >= TakhtehGachiConstants.DISCONNECT_GRACE_MS
        ) {
            val handoffId = ActionId("tg-handoff-${state.matchId}-t${state.turnNumber}")
            if (!isActionPendingOrApplied(handoffId)) {
                val revealed = dealerActiveWordByTurn["${state.matchId}:t${state.turnNumber}"]?.textFa.orEmpty()
                enqueueCommand(
                    handoffId,
                    TakhtehGachiWireCodec.encodeToEnvelope(
                        TakhtehGachiCommand.DisconnectHandoff(
                            turnNumber = state.turnNumber,
                            disconnectedDrawerId = state.drawerPlayerId,
                            revealedWordFa = revealed,
                            nowLogicalMs = maxOf(state.lastEventLogicalMs + 1L, nowMs)
                        )
                    )
                )
            }
            return
        }

        // ۵. تایم‌اوت‌ها و راهنمای حرف در ثانیه ۳۰/۶۰
        when (state.phase) {
            TakhtehGachiPhase.WORD_SELECTION -> {
                val rem = localAnchoredRemainingMs(
                    "tg-select:${state.matchId}:t${state.turnNumber}",
                    state.turnSelectionStartedLogicalMs,
                    TakhtehGachiConstants.WORD_SELECT_TIMEOUT_MS,
                    nowMs
                )
                if (rem == 0L) {
                    val actId = ActionId("tg-auto-sel-${state.matchId}-t${state.turnNumber}")
                    val firstPair = dealerChoicesByTurn["${state.matchId}:t${state.turnNumber}"]?.firstOrNull()
                    val drawerKey = verifiedHpkePublicKeys[state.drawerPlayerId]
                    if (firstPair != null && drawerKey != null && !isActionPendingOrApplied(actId)) {
                        TakhtehGachiWordSealer.sealActiveWordForDrawer(
                            roomId = roomId,
                            matchId = state.matchId,
                            turnNumber = state.turnNumber,
                            swapIndex = 0,
                            drawerPlayerId = state.drawerPlayerId,
                            drawerHpkeKey = drawerKey,
                            word = firstPair.first,
                            saltOverride = firstPair.second,
                            sealerHook = sealerHook,
                            random = securityRandom
                        ).onSuccess { pkg ->
                            dealerActiveWordByTurn["${state.matchId}:t${state.turnNumber}"] = pkg.word
                            enqueueCommand(
                                actId,
                                TakhtehGachiWireCodec.encodeToEnvelope(
                                    TakhtehGachiCommand.SelectWord(
                                        drawerPlayerId = state.drawerPlayerId,
                                        turnNumber = state.turnNumber,
                                        choiceIndex = 0,
                                        difficulty = pkg.word.difficulty,
                                        category = pkg.word.category,
                                        sealedActiveWordForDrawer = pkg.sealedWordCiphertext,
                                        activeWordCommitmentHash = pkg.wordCommitmentHash,
                                        normalizedLength = pkg.normalizedLength,
                                        spaceIndices = pkg.spaceIndices,
                                        wordCount = pkg.wordCount,
                                        nowLogicalMs = maxOf(state.lastEventLogicalMs + 1L, nowMs)
                                    )
                                )
                            )
                        }
                    }
                }
            }

            TakhtehGachiPhase.DRAWING -> {
                if (discStart != null) return // تایمر در طول ۱۰ ثانیه انتظار اتصال متوقف است
                val effectiveDuration = state.drawDurationEffectiveMs + state.disconnectedPauseAccumMs
                val rem = localAnchoredRemainingMs(
                    "tg-draw:${state.matchId}:t${state.turnNumber}:sw${state.swapCount}",
                    state.drawStartedLogicalMs,
                    effectiveDuration,
                    nowMs
                )
                val secretWord = dealerActiveWordByTurn["${state.matchId}:t${state.turnNumber}"]
                if (secretWord != null) {
                    val norm = PersianWordNormalizer.normalize(secretWord.textFa)
                    if (state.config.earlyHint60s && !state.earlyHintApplied &&
                        rem in 1L..TakhtehGachiConstants.OPTIONAL_EARLY_HINT_AT_REMAINING_MS
                    ) {
                        proposeHint(state, norm, isEarly = true, nowMs, isActionPendingOrApplied, enqueueCommand)
                    } else if (!state.hint30sApplied &&
                        rem in 1L..TakhtehGachiConstants.HINT_REVEAL_AT_REMAINING_MS
                    ) {
                        proposeHint(state, norm, isEarly = false, nowMs, isActionPendingOrApplied, enqueueCommand)
                    }
                }
                if (rem == 0L) {
                    val timeoutId = ActionId("tg-draw-to-${state.matchId}-t${state.turnNumber}")
                    if (!isActionPendingOrApplied(timeoutId)) {
                        val reveal = if (state.config.mode.isTeamMode) "" else (secretWord?.textFa.orEmpty())
                        enqueueCommand(
                            timeoutId,
                            TakhtehGachiWireCodec.encodeToEnvelope(
                                TakhtehGachiCommand.TimeoutPhase(
                                    turnNumber = state.turnNumber,
                                    expectedPhaseCode = TakhtehGachiPhase.DRAWING.ordinal,
                                    revealedWordFa = reveal,
                                    nowLogicalMs = maxOf(state.lastEventLogicalMs + 1L, nowMs)
                                )
                            )
                        )
                    }
                }
            }

            TakhtehGachiPhase.STEAL_WINDOW -> {
                val rem = localAnchoredRemainingMs(
                    "tg-steal:${state.matchId}:t${state.turnNumber}",
                    state.stealStartedLogicalMs,
                    TakhtehGachiConstants.STEAL_WINDOW_MS,
                    nowMs
                )
                if (rem == 0L) {
                    val timeoutId = ActionId("tg-steal-to-${state.matchId}-t${state.turnNumber}")
                    if (!isActionPendingOrApplied(timeoutId)) {
                        val revealed = dealerActiveWordByTurn["${state.matchId}:t${state.turnNumber}"]?.textFa.orEmpty()
                        enqueueCommand(
                            timeoutId,
                            TakhtehGachiWireCodec.encodeToEnvelope(
                                TakhtehGachiCommand.TimeoutPhase(
                                    turnNumber = state.turnNumber,
                                    expectedPhaseCode = TakhtehGachiPhase.STEAL_WINDOW.ordinal,
                                    revealedWordFa = revealed,
                                    nowLogicalMs = maxOf(state.lastEventLogicalMs + 1L, nowMs)
                                )
                            )
                        )
                    }
                }
            }

            TakhtehGachiPhase.TURN_RESULTS -> {
                val waitKey = "tg-next:${state.matchId}:t${state.turnNumber}"
                if (botCoordinator.isTurnReady(waitKey, nowMs) {
                        if (GamePacingConfig.instantForTests) 0L else TakhtehGachiConstants.TURN_RESULTS_AUTO_ADVANCE_MS
                    }
                ) {
                    val advId = ActionId("tg-adv-${state.matchId}-t${state.turnNumber}-m$completedMatchCount")
                    if (!isActionPendingOrApplied(advId)) {
                        enqueueCommand(
                            advId,
                            TakhtehGachiWireCodec.encodeToEnvelope(
                                TakhtehGachiCommand.AdvanceTurn(
                                    completedTurnNumber = state.turnNumber,
                                    nowLogicalMs = maxOf(state.lastEventLogicalMs + 1L, nowMs)
                                )
                            )
                        )
                    }
                }
            }

            else -> Unit
        }
    }

    private fun proposeHint(
        state: TakhtehGachiState,
        normalizedWord: String,
        isEarly: Boolean,
        nowMs: Long,
        isActionPendingOrApplied: (ActionId) -> Boolean,
        enqueueCommand: (ActionId, VersionedPayloadEnvelope) -> Unit
    ) {
        val hintIdx = TakhtehGachiWordBank.pickHintIndex(
            matchId = state.matchId,
            turnNumber = state.turnNumber,
            swapCount = state.swapCount,
            normalizedWord = normalizedWord,
            alreadyRevealed = state.revealedHintIndices.keys
        ) ?: return
        val tag = if (isEarly) "60" else "30"
        val id = ActionId("tg-hint$tag-${state.matchId}-t${state.turnNumber}-sw${state.swapCount}")
        if (isActionPendingOrApplied(id)) return
        enqueueCommand(
            id,
            TakhtehGachiWireCodec.encodeToEnvelope(
                TakhtehGachiCommand.RevealHintLetter(
                    turnNumber = state.turnNumber,
                    swapCount = state.swapCount,
                    charIndex = hintIdx,
                    charValue = normalizedWord[hintIdx],
                    isEarlyHint60s = isEarly,
                    nowLogicalMs = maxOf(state.lastEventLogicalMs + 1L, nowMs)
                )
            )
        )
    }

    fun clearSecrets() {
        localOpenedChoices = emptyList()
        localOpenedActiveWord = null
        localLiveStroke = null
        dealerChoicesByTurn.clear()
        dealerActiveWordByTurn.clear()
    }

    fun reset() {
        clearSecrets()
        proposedActionIds.clear()
        cachedTurnKey = null
        closeHintSeq.set(0)
    }
}
