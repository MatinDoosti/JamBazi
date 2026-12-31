package com.example.game.dastehjoor

import com.example.game.bot.BotPlayerCatalog
import com.example.game.carddeck.CardDeckCommitment
import com.example.game.carddeck.DeckSlotRef
import com.example.game.core.GameParticipantSnapshot
import com.example.game.core.GameSessionContext
import com.example.game.core.GameSessionStateMachine
import com.example.game.core.GameTransitionOutcome
import com.example.game.core.PlayerMatchStanding
import com.example.governance.ParticipantStatus
import com.example.governance.PlayerId
import com.example.raft.model.ActionId
import java.security.MessageDigest

/**
 * ماشین وضعیت قطعی بازی «دسته‌جور» (`dasteh_joor`).
 * منطبق بر قرارداد رسمی [GameSessionStateMachine]:
 * - اعتبارسنجی `context.proposerPlayerId` روی تمام فرمان‌های حساس
 * - قانون ضد پینگ‌پنگ (عدم امکان پاس برعکس کارت تازه‌دریافتی)
 * - پاس خودکار پس از تایمر ۱۰ ثانیه (قدیمی‌ترین کارت مجاز)
 * - پاس هم‌زمان اتمیک در حالت سریع
 * - تأیید ثابت‌زمان `SHA-256` برای ادعای «دست!»
 * - اعتبارسنجی ضدتقلب `localReactionMs` + تساوی‌شکنی قطعی Raft
 * - امتیازدهی رسمی `N, N-2, N-3, ..., 0` و قوانین حالت بلوف (`-1` فریب‌خورده / `-1` خودسوزی)
 */
class DastehJoorStateMachine(
    private val config: DastehJoorConfig = DastehJoorConfig(),
    initialParticipants: List<GameParticipantSnapshot>,
    private val matchSeed: ByteArray,
    private val matchId: String = deriveMatchId(matchSeed)
) : GameSessionStateMachine<DastehJoorState, DastehJoorCommand> {

    override val gameId: String = DastehJoorConstants.GAME_ID

    private val orderedParticipants: List<GameParticipantSnapshot> = initialParticipants
        .sortedWith(compareBy<GameParticipantSnapshot> { it.joinOrder }.thenBy { it.playerId.value })

    private val initialSeatOrder: List<PlayerId> = orderedParticipants.map { it.playerId }

    private var internalState: DastehJoorState = DastehJoorState(
        matchId = matchId,
        config = config,
        participants = orderedParticipants,
        seatOrder = initialSeatOrder,
        scoresByPlayer = initialSeatOrder.associateWith { 0 },
        standings = computeStandings(initialSeatOrder.associateWith { 0 })
    )

    override val state: DastehJoorState
        get() = internalState

    override val isMatchFinished: Boolean
        get() = internalState.phase == DastehJoorPhase.MATCH_FINISHED

    override val finalStandings: List<PlayerMatchStanding>
        get() = if (isMatchFinished) internalState.standings else emptyList()

    override fun applyCommand(
        context: GameSessionContext,
        actionId: ActionId,
        command: DastehJoorCommand
    ): GameTransitionOutcome {
        val current = internalState
        val nowMs = maxOf(
            current.lastEventLogicalMs,
            context.consensusLogicalMs,
            commandLogicalMs(command)
        )
        return when (command) {
            is DastehJoorCommand.CommitInitialDeal -> applyCommitInitialDeal(current, command, context, nowMs)
            is DastehJoorCommand.CommitLocalDeal -> applyCommitLocalDeal(current, command, nowMs)
            is DastehJoorCommand.PassCard -> applyPassCard(current, command, context, nowMs)
            is DastehJoorCommand.SubmitSimultaneousPass -> applySubmitSimultaneousPass(current, command, context, nowMs)
            is DastehJoorCommand.AutoPassOnTimeout -> applyAutoPassOnTimeout(current, command, nowMs)
            is DastehJoorCommand.ClaimHand -> applyClaimHand(current, command, context, nowMs)
            is DastehJoorCommand.SlapHand -> applySlapHand(current, command, context, nowMs)
            is DastehJoorCommand.ResolveSlapRace -> applyResolveSlapRace(current, command, nowMs)
            is DastehJoorCommand.ResumeAfterBluffReveal -> applyResumeAfterBluffReveal(current, command, nowMs)
            is DastehJoorCommand.AdvanceNextRound -> applyAdvanceNextRound(current, command, nowMs)
            is DastehJoorCommand.CancelDealerUnavailable -> applyCancelDealerUnavailable(current, command, nowMs)
        }
    }

    override fun onParticipantStatusChanged(
        context: GameSessionContext,
        playerId: PlayerId,
        newStatus: ParticipantStatus
    ): GameTransitionOutcome? {
        val current = internalState
        if (playerId !in current.seatOrder) return null
        return when (newStatus) {
            ParticipantStatus.DISCONNECTED,
            ParticipantStatus.LEFT,
            ParticipantStatus.KICKED -> {
                val nextDisconnected = current.disconnectedPlayers + playerId
                val dealerDown = current.dealerUnavailable || (current.isSealedMode && playerId == current.dealerPlayerId)
                val nextActive = if (current.phase == DastehJoorPhase.PASSING_TURN && current.activePlayerId == playerId) {
                    nextConnectedSeat(current.seatOrder, playerId, nextDisconnected) ?: current.activePlayerId
                } else {
                    current.activePlayerId
                }
                internalState = current.copy(
                    disconnectedPlayers = nextDisconnected,
                    dealerUnavailable = dealerDown,
                    activePlayerId = nextActive,
                    statusMessageFa = if (dealerDown) "اتصال پخش‌کننده قطع شد" else current.statusMessageFa
                )
                GameTransitionOutcome.Applied("وضعیت اتصال ${playerId.value} به‌روزرسانی شد.")
            }

            ParticipantStatus.ACTIVE -> {
                val nextDisconnected = current.disconnectedPlayers - playerId
                internalState = current.copy(
                    disconnectedPlayers = nextDisconnected,
                    dealerUnavailable = if (playerId == current.dealerPlayerId) false else current.dealerUnavailable
                )
                GameTransitionOutcome.Applied("اتصال ${playerId.value} برقرار شد.")
            }
        }
    }

    override fun onEarlyTermination(context: GameSessionContext): GameTransitionOutcome {
        val current = internalState
        internalState = current.copy(
            phase = DastehJoorPhase.MATCH_FINISHED,
            standings = computeStandings(current.scoresByPlayer),
            lastEventLogicalMs = maxOf(current.lastEventLogicalMs, context.consensusLogicalMs),
            sequenceNumber = current.sequenceNumber + 1L,
            statusMessageFa = "مسابقه با رأی اعضا پایان یافت."
        )
        return GameTransitionOutcome.Applied("مسابقه دسته‌جور زودتر از موعد پایان یافت.")
    }

    private fun applyCommitInitialDeal(
        current: DastehJoorState,
        cmd: DastehJoorCommand.CommitInitialDeal,
        context: GameSessionContext,
        nowMs: Long
    ): GameTransitionOutcome {
        if (current.phase != DastehJoorPhase.DEALING_PENDING) {
            return GameTransitionOutcome.Rejected("در حال حاضر امکان ثبت پخش جدید وجود ندارد.")
        }
        if (cmd.roundIndex != current.roundIndex) {
            return GameTransitionOutcome.Rejected("شماره دور نامعتبر است.")
        }
        if (cmd.seatOrder.size !in DastehJoorConstants.MIN_PLAYERS..DastehJoorConstants.MAX_PLAYERS) {
            return GameTransitionOutcome.Rejected("تعداد بازیکنان باید بین ۳ تا ۸ باشد.")
        }
        if (cmd.seatOrder.toSet() != current.seatOrder.toSet()) {
            return GameTransitionOutcome.Rejected("ترکیب بازیکنان پخش با اعضای اتاق مطابقت ندارد.")
        }
        if (context.proposerPlayerId != null && context.proposerPlayerId != cmd.dealerPlayerId) {
            return GameTransitionOutcome.Rejected("فقط پخش‌کننده رسمی مجاز به ثبت دست مهروموم‌شده است.")
        }
        val expectedCards = cmd.seatOrder.size * DastehJoorConstants.CARDS_PER_CATEGORY
        if (cmd.slotCommitments.size != expectedCards) {
            return GameTransitionOutcome.Rejected("تعداد تعهدهای کارت با تعداد بازیکنان سازگار نیست.")
        }
        if (cmd.sealedInitialHandsByPlayer.size != cmd.seatOrder.size ||
            cmd.initialHandSlotRefsByPlayer.values.any { it.size != DastehJoorConstants.CARDS_PER_CATEGORY }
        ) {
            return GameTransitionOutcome.Rejected("توزیع دست‌های اولیه نامعتبر است.")
        }

        val initialOrderBySlot = HashMap<DeckSlotRef, Int>(expectedCards)
        cmd.initialHandSlotRefsByPlayer.values.flatten().forEach { ref -> initialOrderBySlot[ref] = 0 }
        val nextPhase = if (config.mode == DastehJoorMode.FAST_SIMULTANEOUS) {
            DastehJoorPhase.PASSING_SIMULTANEOUS
        } else {
            DastehJoorPhase.PASSING_TURN
        }
        val starter = cmd.seatOrder[(current.roundIndex - 1) % cmd.seatOrder.size]
        val banner = if (cmd.redealAttempt > 0) {
            "بُر دوباره! یکی از اول جفت بود!"
        } else {
            "دور ${cmd.roundIndex} شروع شد — ۴ کارت هم‌دسته بساز و دستی «دست!» را بزن!"
        }
        internalState = current.copy(
            seatOrder = cmd.seatOrder,
            activeCategoryIds = cmd.activeCategoryIds,
            phase = nextPhase,
            deckEpoch = cmd.deckEpoch,
            redealAttempt = cmd.redealAttempt,
            isSealedMode = true,
            dealerPlayerId = cmd.dealerPlayerId,
            dealerUnavailable = false,
            slotCommitments = cmd.slotCommitments,
            fullDeckCommitmentHash = cmd.fullDeckCommitmentHash,
            dealerSealedDeckEnvelope = cmd.dealerSealedDeckEnvelope,
            sealedInitialHandsByPlayer = cmd.sealedInitialHandsByPlayer,
            handSlotRefsByPlayer = cmd.initialHandSlotRefsByPlayer,
            unsealedHandsByPlayer = emptyMap(),
            lastReceivedSlotByPlayer = emptyMap(),
            receivedOrderBySlot = initialOrderBySlot,
            activePlayerId = if (nextPhase == DastehJoorPhase.PASSING_TURN) starter else null,
            passSeq = 0,
            lastTransferBySeq = emptyMap(),
            pendingSimultaneousPasses = emptyMap(),
            simultaneousReadyPlayers = emptySet(),
            lastPassEvent = null,
            raceInitiatorPlayerId = null,
            raceIsBluff = false,
            raceMatchedCategoryId = null,
            raceSlapsByPlayer = emptyMap(),
            turnStartedLogicalMs = nowMs,
            lastEventLogicalMs = nowMs,
            sequenceNumber = current.sequenceNumber + 1L,
            statusMessageFa = banner
        )
        return GameTransitionOutcome.Applied("دور ${cmd.roundIndex} پخش شد.")
    }

    private fun applyCommitLocalDeal(
        current: DastehJoorState,
        cmd: DastehJoorCommand.CommitLocalDeal,
        nowMs: Long
    ): GameTransitionOutcome {
        if (current.phase != DastehJoorPhase.DEALING_PENDING) {
            return GameTransitionOutcome.Rejected("در حال حاضر امکان پخش جدید وجود ندارد.")
        }
        if (cmd.seatOrder.size !in DastehJoorConstants.MIN_PLAYERS..DastehJoorConstants.MAX_PLAYERS) {
            return GameTransitionOutcome.Rejected("تعداد بازیکنان باید بین ۳ تا ۸ باشد.")
        }
        val refsByPlayer = cmd.unsealedHandsByPlayer.mapValues { (_, list) -> list.map { it.slotRef } }
        if (refsByPlayer.values.any { it.size != DastehJoorConstants.CARDS_PER_CATEGORY }) {
            return GameTransitionOutcome.Rejected("هر بازیکن باید دقیقاً ۴ کارت داشته باشد.")
        }
        val initialOrderBySlot = HashMap<DeckSlotRef, Int>()
        refsByPlayer.values.flatten().forEach { initialOrderBySlot[it] = 0 }
        val nextPhase = if (config.mode == DastehJoorMode.FAST_SIMULTANEOUS) {
            DastehJoorPhase.PASSING_SIMULTANEOUS
        } else {
            DastehJoorPhase.PASSING_TURN
        }
        val starter = cmd.seatOrder[(current.roundIndex - 1) % cmd.seatOrder.size]
        val banner = if (cmd.redealAttempt > 0) {
            "بُر دوباره! یکی از اول جفت بود!"
        } else {
            "دور ${cmd.roundIndex} شروع شد!"
        }
        internalState = current.copy(
            seatOrder = cmd.seatOrder,
            activeCategoryIds = cmd.activeCategoryIds,
            phase = nextPhase,
            deckEpoch = cmd.deckEpoch,
            redealAttempt = cmd.redealAttempt,
            isSealedMode = false,
            dealerPlayerId = null,
            dealerUnavailable = false,
            slotCommitments = emptyList(),
            fullDeckCommitmentHash = ByteArray(0),
            dealerSealedDeckEnvelope = ByteArray(0),
            sealedInitialHandsByPlayer = emptyMap(),
            handSlotRefsByPlayer = refsByPlayer,
            unsealedHandsByPlayer = cmd.unsealedHandsByPlayer,
            lastReceivedSlotByPlayer = emptyMap(),
            receivedOrderBySlot = initialOrderBySlot,
            activePlayerId = if (nextPhase == DastehJoorPhase.PASSING_TURN) starter else null,
            passSeq = 0,
            lastTransferBySeq = emptyMap(),
            pendingSimultaneousPasses = emptyMap(),
            simultaneousReadyPlayers = emptySet(),
            lastPassEvent = null,
            raceInitiatorPlayerId = null,
            raceIsBluff = false,
            raceMatchedCategoryId = null,
            raceSlapsByPlayer = emptyMap(),
            turnStartedLogicalMs = nowMs,
            lastEventLogicalMs = nowMs,
            sequenceNumber = current.sequenceNumber + 1L,
            statusMessageFa = banner
        )
        return GameTransitionOutcome.Applied("دور ${cmd.roundIndex} به‌صورت محلی پخش شد.")
    }

    private fun applyPassCard(
        current: DastehJoorState,
        cmd: DastehJoorCommand.PassCard,
        context: GameSessionContext,
        nowMs: Long
    ): GameTransitionOutcome {
        if (current.phase != DastehJoorPhase.PASSING_TURN) {
            return GameTransitionOutcome.Rejected("در حال حاضر نوبت پاس تک‌نفره نیست.")
        }
        if (cmd.roundIndex != current.roundIndex || cmd.expectedPassSeq != current.passSeq) {
            return GameTransitionOutcome.Rejected("شماره ترتیب پاس همگام نیست.")
        }
        if (cmd.actorPlayerId != current.activePlayerId) {
            return GameTransitionOutcome.Rejected("الان نوبت این بازیکن نیست.")
        }
        val proposer = context.proposerPlayerId
        if (proposer != null && proposer != cmd.actorPlayerId && !BotPlayerCatalog.isBotPlayerId(cmd.actorPlayerId)) {
            return GameTransitionOutcome.Rejected("فقط خود بازیکن مجاز به پاس دادن کارتش است.")
        }
        val handRefs = current.handSlotRefsByPlayer[cmd.actorPlayerId].orEmpty()
        if (cmd.outgoingSlotRef !in handRefs) {
            return GameTransitionOutcome.Rejected("این کارت در دست بازیکن وجود ندارد.")
        }
        val forbidden = current.lastReceivedSlotByPlayer[cmd.actorPlayerId]
        if (forbidden != null && cmd.outgoingSlotRef == forbidden) {
            return GameTransitionOutcome.Rejected("نمی‌توانید کارتی که همین الان گرفتید را بلافاصله رد کنید!")
        }
        if (current.isSealedMode && cmd.sealedCardForRecipient.isEmpty()) {
            return GameTransitionOutcome.Rejected("کارت در حال عبور باید با HPKE مهروموم شود.")
        }

        internalState = executeSinglePass(
            state = current,
            fromPlayerId = cmd.actorPlayerId,
            outgoingSlotRef = cmd.outgoingSlotRef,
            sealedCard = cmd.sealedCardForRecipient,
            wasTimeoutAutoPass = false,
            nowMs = nowMs
        )
        return GameTransitionOutcome.Applied("کارت پاس داده شد.")
    }

    private fun applySubmitSimultaneousPass(
        current: DastehJoorState,
        cmd: DastehJoorCommand.SubmitSimultaneousPass,
        context: GameSessionContext,
        nowMs: Long
    ): GameTransitionOutcome {
        if (current.phase != DastehJoorPhase.PASSING_SIMULTANEOUS) {
            return GameTransitionOutcome.Rejected("حالت پاس هم‌زمان فعال نیست.")
        }
        if (cmd.roundIndex != current.roundIndex || cmd.expectedPassSeq != current.passSeq) {
            return GameTransitionOutcome.Rejected("شماره نوبت هم‌زمان معتبر نیست.")
        }
        if (cmd.actorPlayerId !in current.seatOrder) {
            return GameTransitionOutcome.Rejected("بازیکن عضو این میز نیست.")
        }
        val proposer = context.proposerPlayerId
        if (proposer != null && proposer != cmd.actorPlayerId && !BotPlayerCatalog.isBotPlayerId(cmd.actorPlayerId)) {
            return GameTransitionOutcome.Rejected("فقط خود بازیکن مجاز به انتخاب کارت خروجی است.")
        }
        if (cmd.actorPlayerId in current.pendingSimultaneousPasses) {
            return GameTransitionOutcome.Rejected("کارت خروجی این بازیکن قبلاً قفل شده است.")
        }
        val handRefs = current.handSlotRefsByPlayer[cmd.actorPlayerId].orEmpty()
        if (cmd.outgoingSlotRef !in handRefs) {
            return GameTransitionOutcome.Rejected("این کارت در دست بازیکن وجود ندارد.")
        }
        val forbidden = current.lastReceivedSlotByPlayer[cmd.actorPlayerId]
        if (forbidden != null && cmd.outgoingSlotRef == forbidden) {
            return GameTransitionOutcome.Rejected("نمی‌توانید کارتی که همین الان گرفتید را بلافاصله رد کنید!")
        }
        if (current.isSealedMode && cmd.sealedCardForRecipient.isEmpty()) {
            return GameTransitionOutcome.Rejected("کارت در حال عبور باید با HPKE مهروموم شود.")
        }

        val toPlayerId = nextClockwiseSeat(current.seatOrder, cmd.actorPlayerId)
        val pending = DastehJoorPendingPass(
            fromPlayerId = cmd.actorPlayerId,
            toPlayerId = toPlayerId,
            passSeq = current.passSeq + 1,
            outgoingSlotRef = cmd.outgoingSlotRef,
            sealedCardForRecipient = cmd.sealedCardForRecipient,
            submittedLogicalMs = nowMs
        )
        val nextPending = current.pendingSimultaneousPasses + (cmd.actorPlayerId to pending)
        val nextReady = current.simultaneousReadyPlayers + cmd.actorPlayerId

        internalState = if (nextPending.size >= current.seatOrder.size) {
            executeAtomicSimultaneousRotation(current, nextPending, wasTimeoutAutoPass = false, nowMs = nowMs)
        } else {
            current.copy(
                pendingSimultaneousPasses = nextPending,
                simultaneousReadyPlayers = nextReady,
                lastEventLogicalMs = nowMs,
                sequenceNumber = current.sequenceNumber + 1L
            )
        }
        return GameTransitionOutcome.Applied("کارت هم‌زمان قفل شد.")
    }

    private fun applyAutoPassOnTimeout(
        current: DastehJoorState,
        cmd: DastehJoorCommand.AutoPassOnTimeout,
        nowMs: Long
    ): GameTransitionOutcome {
        if (cmd.expectedPassSeq != current.passSeq) {
            return GameTransitionOutcome.Rejected("ترتیب پاس برای تایم‌اوت قدیمی است.")
        }
        val elapsed = (nowMs - current.turnStartedLogicalMs).coerceAtLeast(0L)
        if (elapsed < config.turnTimerMs) {
            return GameTransitionOutcome.Rejected("زمان نوبت هنوز تمام نشده است.")
        }

        internalState = when (current.phase) {
            DastehJoorPhase.PASSING_TURN -> {
                val active = current.activePlayerId
                    ?: return GameTransitionOutcome.Rejected("بازیکن فعال مشخص نیست.")
                val chosenSlot = pickOldestValidSlot(current, active)
                    ?: return GameTransitionOutcome.Rejected("کارتی برای پاس خودکار یافت نشد.")
                val sealed = if (current.isSealedMode) {
                    cmd.fallbackSealedByPlayer[active] ?: ByteArray(0)
                } else {
                    ByteArray(0)
                }
                if (current.isSealedMode && sealed.isEmpty()) {
                    return GameTransitionOutcome.Rejected("بسته مهروموم‌شده پاس خودکار موجود نیست.")
                }
                executeSinglePass(current, active, chosenSlot, sealed, wasTimeoutAutoPass = true, nowMs = nowMs)
            }

            DastehJoorPhase.PASSING_SIMULTANEOUS -> {
                val filled = LinkedHashMap(current.pendingSimultaneousPasses)
                for (pid in current.seatOrder) {
                    if (pid in filled) continue
                    val chosenSlot = pickOldestValidSlot(current, pid) ?: continue
                    val sealed = if (current.isSealedMode) {
                        cmd.fallbackSealedByPlayer[pid]
                            ?: return GameTransitionOutcome.Rejected("بسته مهروموم‌شده برای ${pid.value} موجود نیست.")
                    } else {
                        ByteArray(0)
                    }
                    filled[pid] = DastehJoorPendingPass(
                        fromPlayerId = pid,
                        toPlayerId = nextClockwiseSeat(current.seatOrder, pid),
                        passSeq = current.passSeq + 1,
                        outgoingSlotRef = chosenSlot,
                        sealedCardForRecipient = sealed,
                        submittedLogicalMs = nowMs
                    )
                }
                executeAtomicSimultaneousRotation(current, filled, wasTimeoutAutoPass = true, nowMs = nowMs)
            }

            else -> return GameTransitionOutcome.Rejected("تایم‌اوت پاس در این فاز فعال نیست.")
        }
        return GameTransitionOutcome.Applied("پاس خودکار با پایان زمان انجام شد.")
    }

    private fun applyClaimHand(
        current: DastehJoorState,
        cmd: DastehJoorCommand.ClaimHand,
        context: GameSessionContext,
        nowMs: Long
    ): GameTransitionOutcome {
        if (current.phase != DastehJoorPhase.PASSING_TURN && current.phase != DastehJoorPhase.PASSING_SIMULTANEOUS) {
            return GameTransitionOutcome.Rejected("الان امکان اعلام «دست!» وجود ندارد.")
        }
        if (cmd.roundIndex != current.roundIndex) {
            return GameTransitionOutcome.Rejected("شماره دور نامعتبر است.")
        }
        val claimant = cmd.claimantPlayerId
        if (claimant !in current.seatOrder) {
            return GameTransitionOutcome.Rejected("بازیکن عضو این میز نیست.")
        }
        val proposer = context.proposerPlayerId
        if (proposer != null && proposer != claimant && !BotPlayerCatalog.isBotPlayerId(claimant)) {
            return GameTransitionOutcome.Rejected("فقط خود بازیکن مجاز به اعلام «دست!» است.")
        }

        val ownedRefs = current.handSlotRefsByPlayer[claimant].orEmpty().toSet()
        if (ownedRefs.size != DastehJoorConstants.CARDS_PER_CATEGORY) {
            return GameTransitionOutcome.Rejected("تعداد کارت‌های بازیکن کامل نیست.")
        }

        val matchedCategoryId: String?
        if (current.isSealedMode) {
            if (cmd.revealedEntries.size != DastehJoorConstants.CARDS_PER_CATEGORY) {
                return GameTransitionOutcome.Rejected("برای اثبات دست باید هر ۴ کارت ارائه شوند.")
            }
            val seenSlots = HashSet<DeckSlotRef>(DastehJoorConstants.CARDS_PER_CATEGORY)
            val deckContext = DastehJoorDealer.deckContext(context.roomId, current.matchId, current.roundIndex)
            val categories = ArrayList<String>(DastehJoorConstants.CARDS_PER_CATEGORY)
            for (entry in cmd.revealedEntries) {
                if (entry.deckEpoch != current.deckEpoch) {
                    return GameTransitionOutcome.Rejected("نسخه دسته‌کارت نامعتبر است.")
                }
                if (entry.slotRef !in ownedRefs || !seenSlots.add(entry.slotRef)) {
                    return GameTransitionOutcome.Rejected("اسلات کارت ادعاشده متعلق به این بازیکن نیست.")
                }
                val expectedCommit = current.slotCommitments.getOrNull(entry.slotIndex)
                    ?: return GameTransitionOutcome.Rejected("تعهد اسلات کارت یافت نشد.")
                val ok = CardDeckCommitment.verifySlotCommitment(
                    expectedHash = expectedCommit,
                    context = deckContext,
                    deckEpoch = entry.deckEpoch,
                    slotIndex = entry.slotIndex,
                    cardCode = entry.cardCode,
                    salt = entry.salt
                )
                if (!ok) {
                    return GameTransitionOutcome.Rejected("تأیید رمزنگاری کارت ناموفق بود.")
                }
                val catId = DastehJoorCard.parseCode(entry.cardCode)?.first ?: entry.cardCode
                categories += catId
            }
            matchedCategoryId = if (categories.all { it == categories.first() }) categories.first() else null
        } else {
            val localHand = current.unsealedHandsByPlayer[claimant].orEmpty()
            if (localHand.size != DastehJoorConstants.CARDS_PER_CATEGORY) {
                return GameTransitionOutcome.Rejected("دست محلی بازیکن یافت نشد.")
            }
            val firstCat = localHand.first().card.categoryId
            matchedCategoryId = if (localHand.all { it.card.categoryId == firstCat }) firstCat else null
        }

        val isRealFourOfAKind = matchedCategoryId != null && !cmd.isBluffDeclaration
        if (!isRealFourOfAKind && !config.bluffEnabled) {
            return GameTransitionOutcome.Rejected("هنوز ۴ کارت هم‌دسته نداری! (حالت بلوف خاموش است)")
        }

        val nextRaceEpoch = current.raceEpoch + 1
        val initiatorSlap = DastehJoorSlapEntry(
            playerId = claimant,
            localReactionMs = 0L,
            effectiveReactionMs = 0L,
            consensusLogicalMs = nowMs,
            flag = DastehJoorSlapFlag.INITIATOR
        )
        internalState = current.copy(
            phase = DastehJoorPhase.HAND_SLAP_RACE,
            raceEpoch = nextRaceEpoch,
            raceInitiatorPlayerId = claimant,
            raceIsBluff = !isRealFourOfAKind,
            raceMatchedCategoryId = if (isRealFourOfAKind) matchedCategoryId else null,
            raceStartedLogicalMs = nowMs,
            raceSlapsByPlayer = mapOf(claimant to initiatorSlap),
            lastEventLogicalMs = nowMs,
            sequenceNumber = current.sequenceNumber + 1L,
            statusMessageFa = "بزن رو دست!"
        )
        return GameTransitionOutcome.Applied("مسابقه اسلپ آغاز شد.")
    }

    private fun applySlapHand(
        current: DastehJoorState,
        cmd: DastehJoorCommand.SlapHand,
        context: GameSessionContext,
        nowMs: Long
    ): GameTransitionOutcome {
        if (current.phase != DastehJoorPhase.HAND_SLAP_RACE) {
            return GameTransitionOutcome.Rejected("در حال حاضر مسابقه اسلپ فعال نیست.")
        }
        if (cmd.raceEpoch != current.raceEpoch) {
            return GameTransitionOutcome.Rejected("شناسه مسابقه اسلپ همگام نیست.")
        }
        if (cmd.playerId !in current.seatOrder) {
            return GameTransitionOutcome.Rejected("بازیکن عضو این میز نیست.")
        }
        val proposer = context.proposerPlayerId
        if (proposer != null && proposer != cmd.playerId && !BotPlayerCatalog.isBotPlayerId(cmd.playerId)) {
            return GameTransitionOutcome.Rejected("فقط خود بازیکن مجاز به ثبت ضربه است.")
        }
        if (cmd.playerId in current.raceSlapsByPlayer) {
            return GameTransitionOutcome.Rejected("ضربه این بازیکن قبلاً ثبت شده است.")
        }
        if (cmd.localReactionMs < 0L) {
            return GameTransitionOutcome.Rejected("زمان واکنش منفی نامعتبر است.")
        }

        val leaderElapsedMs = (nowMs - current.raceStartedLogicalMs).coerceAtLeast(0L)
        val (effectiveMs, flag) = when {
            cmd.localReactionMs < DastehJoorConstants.MIN_VALID_REACTION_MS -> {
                val penalized = maxOf(leaderElapsedMs, cmd.localReactionMs) + DastehJoorConstants.NETWORK_GRACE_MS
                penalized to DastehJoorSlapFlag.SUSPICIOUS_FAST
            }

            cmd.localReactionMs > DastehJoorConstants.MAX_VALID_REACTION_MS -> {
                DastehJoorConstants.MAX_VALID_REACTION_MS to DastehJoorSlapFlag.TIMEOUT_DNF
            }

            leaderElapsedMs > DastehJoorConstants.MAX_RTT_TOLERANCE_MS &&
                cmd.localReactionMs < (leaderElapsedMs - DastehJoorConstants.MAX_RTT_TOLERANCE_MS) -> {
                leaderElapsedMs to DastehJoorSlapFlag.DRIFT_CLAMPED
            }

            else -> {
                cmd.localReactionMs to DastehJoorSlapFlag.VALID
            }
        }

        val entry = DastehJoorSlapEntry(
            playerId = cmd.playerId,
            localReactionMs = cmd.localReactionMs,
            effectiveReactionMs = effectiveMs,
            consensusLogicalMs = nowMs,
            flag = flag
        )
        val nextSlaps = current.raceSlapsByPlayer + (cmd.playerId to entry)
        val updated = current.copy(
            raceSlapsByPlayer = nextSlaps,
            lastEventLogicalMs = nowMs,
            sequenceNumber = current.sequenceNumber + 1L
        )
        val activeNeeded = current.seatOrder.count { it !in current.disconnectedPlayers }.coerceAtLeast(1)
        internalState = if (nextSlaps.size >= current.seatOrder.size || nextSlaps.keys.count { it !in current.disconnectedPlayers } >= activeNeeded) {
            resolveRaceState(updated, nowMs)
        } else {
            updated
        }
        return GameTransitionOutcome.Applied("ضربه ثبت شد.")
    }

    private fun applyResolveSlapRace(
        current: DastehJoorState,
        cmd: DastehJoorCommand.ResolveSlapRace,
        nowMs: Long
    ): GameTransitionOutcome {
        if (current.phase != DastehJoorPhase.HAND_SLAP_RACE) {
            return GameTransitionOutcome.Rejected("مسابقه اسلپ فعالی وجود ندارد.")
        }
        if (cmd.raceEpoch != current.raceEpoch) {
            return GameTransitionOutcome.Rejected("شناسه مسابقه اسلپ نامعتبر است.")
        }
        val graceMs = if (current.raceIsBluff) {
            DastehJoorConstants.BLUFF_RACE_GRACE_MS
        } else {
            DastehJoorConstants.SLAP_RACE_GRACE_MS
        }
        val elapsed = (nowMs - current.raceStartedLogicalMs).coerceAtLeast(0L)
        val allResponded = current.raceSlapsByPlayer.size >= current.seatOrder.size
        if (!allResponded && elapsed < graceMs) {
            return GameTransitionOutcome.Rejected("مهلت مسابقه اسلپ هنوز به پایان نرسیده است.")
        }
        internalState = resolveRaceState(current, nowMs)
        return GameTransitionOutcome.Applied("نتیجه اسلپ ثبت شد.")
    }

    private fun applyResumeAfterBluffReveal(
        current: DastehJoorState,
        cmd: DastehJoorCommand.ResumeAfterBluffReveal,
        nowMs: Long
    ): GameTransitionOutcome {
        if (current.phase != DastehJoorPhase.BLUFF_RESOLVE) {
            return GameTransitionOutcome.Rejected("در فاز نمایش بلوف نیستیم.")
        }
        if (cmd.raceEpoch != current.raceEpoch) {
            return GameTransitionOutcome.Rejected("شناسه بلوف نامعتبر است.")
        }
        val nextPhase = if (config.mode == DastehJoorMode.FAST_SIMULTANEOUS) {
            DastehJoorPhase.PASSING_SIMULTANEOUS
        } else {
            DastehJoorPhase.PASSING_TURN
        }
        internalState = current.copy(
            phase = nextPhase,
            raceInitiatorPlayerId = null,
            raceIsBluff = false,
            raceMatchedCategoryId = null,
            raceSlapsByPlayer = emptyMap(),
            turnStartedLogicalMs = nowMs,
            lastEventLogicalMs = nowMs,
            sequenceNumber = current.sequenceNumber + 1L,
            statusMessageFa = "ادامه بازی! حواستان به کارت‌ها باشد"
        )
        return GameTransitionOutcome.Applied("ادامه دور پس از بلوف.")
    }

    private fun applyAdvanceNextRound(
        current: DastehJoorState,
        cmd: DastehJoorCommand.AdvanceNextRound,
        nowMs: Long
    ): GameTransitionOutcome {
        if (current.phase != DastehJoorPhase.ROUND_RESULTS) {
            return GameTransitionOutcome.Rejected("هنوز نتیجه دور جاری نمایش داده نشده است.")
        }
        if (cmd.completedRoundIndex != current.roundIndex) {
            return GameTransitionOutcome.Rejected("شماره دور تکمیل‌شده همخوانی ندارد.")
        }
        internalState = if (current.roundIndex >= config.totalRounds) {
            current.copy(
                phase = DastehJoorPhase.MATCH_FINISHED,
                standings = computeStandings(current.scoresByPlayer),
                lastEventLogicalMs = nowMs,
                sequenceNumber = current.sequenceNumber + 1L,
                statusMessageFa = "پایان مسابقه دسته‌جور!"
            )
        } else {
            current.copy(
                phase = DastehJoorPhase.DEALING_PENDING,
                roundIndex = current.roundIndex + 1,
                deckEpoch = current.deckEpoch + 1,
                redealAttempt = 0,
                activePlayerId = null,
                passSeq = 0,
                lastTransferBySeq = emptyMap(),
                pendingSimultaneousPasses = emptyMap(),
                simultaneousReadyPlayers = emptySet(),
                lastReceivedSlotByPlayer = emptyMap(),
                receivedOrderBySlot = emptyMap(),
                lastPassEvent = null,
                raceInitiatorPlayerId = null,
                raceIsBluff = false,
                raceMatchedCategoryId = null,
                raceSlapsByPlayer = emptyMap(),
                lastEventLogicalMs = nowMs,
                sequenceNumber = current.sequenceNumber + 1L,
                statusMessageFa = "آماده‌سازی دور ${current.roundIndex + 1}..."
            )
        }
        return GameTransitionOutcome.Applied("انتقال به مرحله بعد انجام شد.")
    }

    private fun applyCancelDealerUnavailable(
        current: DastehJoorState,
        cmd: DastehJoorCommand.CancelDealerUnavailable,
        nowMs: Long
    ): GameTransitionOutcome {
        if (cmd.roundIndex != current.roundIndex) {
            return GameTransitionOutcome.Rejected("شماره دور نامعتبر است.")
        }
        internalState = current.copy(
            phase = DastehJoorPhase.MATCH_FINISHED,
            standings = computeStandings(current.scoresByPlayer),
            lastEventLogicalMs = nowMs,
            sequenceNumber = current.sequenceNumber + 1L,
            statusMessageFa = "دور به دلیل قطع اتصال پخش‌کننده پایان یافت."
        )
        return GameTransitionOutcome.Applied("دور لغو شد.")
    }

    private fun resolveRaceState(current: DastehJoorState, nowMs: Long): DastehJoorState {
        val initiator = current.raceInitiatorPlayerId ?: current.seatOrder.first()
        val n = current.seatOrder.size
        val suspicious = current.raceSlapsByPlayer.values
            .filter { it.flag == DastehJoorSlapFlag.SUSPICIOUS_FAST }
            .map { it.playerId }

        if (current.raceIsBluff) {
            val fooled = current.seatOrder.filter { pid ->
                pid != initiator && current.raceSlapsByPlayer[pid]?.let { it.flag != DastehJoorSlapFlag.TIMEOUT_DNF } == true
            }
            val deltas = LinkedHashMap<PlayerId, Int>(n)
            for (pid in current.seatOrder) {
                deltas[pid] = when {
                    pid == initiator -> when {
                        fooled.isEmpty() -> -1
                        config.bluffBonusForFooling -> 1
                        else -> 0
                    }
                    pid in fooled -> -1
                    else -> 0
                }
            }
            val newScores = current.scoresByPlayer.toMutableMap()
            deltas.forEach { (pid, d) -> newScores[pid] = (newScores[pid] ?: 0) + d }
            val result = DastehJoorRoundResult(
                roundIndex = current.roundIndex,
                initiatorPlayerId = initiator,
                wasBluff = true,
                matchedCategoryTitleFa = null,
                finishOrder = listOf(initiator) + fooled,
                fooledPlayerIds = fooled,
                pointDeltasByPlayer = deltas,
                reactionMsByPlayer = current.raceSlapsByPlayer.mapValues { it.value.effectiveReactionMs },
                suspiciousPlayers = suspicious
            )
            val updatedFools = current.stats.successfulBluffFoolsByPlayer.toMutableMap()
            if (fooled.isNotEmpty()) {
                updatedFools[initiator] = (updatedFools[initiator] ?: 0) + fooled.size
            }
            val updatedFalseSlaps = current.stats.falseSlapsByPlayer.toMutableMap()
            fooled.forEach { pid -> updatedFalseSlaps[pid] = (updatedFalseSlaps[pid] ?: 0) + 1 }
            val msg = if (fooled.isEmpty()) {
                "بلوف لو رفت! هیچ‌کس فریب نخورد (۱- برای بلوف‌زن)"
            } else {
                "دست بلوف بود! ${fooled.size} نفر فریب خوردند (۱-)"
            }
            return current.copy(
                phase = DastehJoorPhase.BLUFF_RESOLVE,
                scoresByPlayer = newScores,
                standings = computeStandings(newScores),
                lastRoundResult = result,
                roundHistory = current.roundHistory + result,
                stats = current.stats.copy(
                    successfulBluffFoolsByPlayer = updatedFools,
                    falseSlapsByPlayer = updatedFalseSlaps
                ),
                lastEventLogicalMs = nowMs,
                sequenceNumber = current.sequenceNumber + 1L,
                statusMessageFa = msg
            )
        }

        val othersSorted = current.seatOrder
            .filter { it != initiator }
            .sortedWith { a, b -> compareSlapEntries(current, a, b) }
        val finishOrder = listOf(initiator) + othersSorted
        val deltas = LinkedHashMap<PlayerId, Int>(n)
        finishOrder.forEachIndexed { idx, pid ->
            deltas[pid] = officialScoreForRank(playerCount = n, zeroBasedRank = idx)
        }
        val newScores = current.scoresByPlayer.toMutableMap()
        deltas.forEach { (pid, d) -> newScores[pid] = (newScores[pid] ?: 0) + d }

        var fastestPid = current.stats.fastestSlapPlayerId
        var fastestMs = current.stats.fastestSlapMs
        for ((pid, entry) in current.raceSlapsByPlayer) {
            if (pid == initiator) continue
            if (entry.flag == DastehJoorSlapFlag.VALID && entry.effectiveReactionMs < fastestMs) {
                fastestMs = entry.effectiveReactionMs
                fastestPid = pid
            }
        }
        val updatedWins = current.stats.winsByPlayer.toMutableMap()
        updatedWins[initiator] = (updatedWins[initiator] ?: 0) + 1

        val catTitle = current.raceMatchedCategoryId?.let { id ->
            DastehJoorCategoryCatalog.allAvailableCategories(config).firstOrNull { it.id == id }?.titleFa
        }
        val result = DastehJoorRoundResult(
            roundIndex = current.roundIndex,
            initiatorPlayerId = initiator,
            wasBluff = false,
            matchedCategoryTitleFa = catTitle,
            finishOrder = finishOrder,
            fooledPlayerIds = emptyList(),
            pointDeltasByPlayer = deltas,
            reactionMsByPlayer = current.raceSlapsByPlayer.mapValues { it.value.effectiveReactionMs },
            suspiciousPlayers = suspicious
        )
        return current.copy(
            phase = DastehJoorPhase.ROUND_RESULTS,
            scoresByPlayer = newScores,
            standings = computeStandings(newScores),
            lastRoundResult = result,
            roundHistory = current.roundHistory + result,
            stats = current.stats.copy(
                fastestSlapPlayerId = fastestPid,
                fastestSlapMs = fastestMs,
                winsByPlayer = updatedWins
            ),
            lastEventLogicalMs = nowMs,
            sequenceNumber = current.sequenceNumber + 1L,
            statusMessageFa = catTitle?.let { "دست کامل شد ($it)!" } ?: "دست کامل شد!"
        )
    }

    private fun compareSlapEntries(current: DastehJoorState, a: PlayerId, b: PlayerId): Int {
        val ea = current.raceSlapsByPlayer[a]
        val eb = current.raceSlapsByPlayer[b]
        val aDnf = ea == null || ea.flag == DastehJoorSlapFlag.TIMEOUT_DNF
        val bDnf = eb == null || eb.flag == DastehJoorSlapFlag.TIMEOUT_DNF
        if (aDnf != bDnf) return if (aDnf) 1 else -1

        val aSusp = ea?.flag == DastehJoorSlapFlag.SUSPICIOUS_FAST
        val bSusp = eb?.flag == DastehJoorSlapFlag.SUSPICIOUS_FAST
        if (aSusp != bSusp) return if (aSusp) 1 else -1

        if (ea != null && eb != null) {
            val effCmp = ea.effectiveReactionMs.compareTo(eb.effectiveReactionMs)
            if (effCmp != 0) return effCmp
            val logCmp = ea.consensusLogicalMs.compareTo(eb.consensusLogicalMs)
            if (logCmp != 0) return logCmp
        }
        return deterministicTieBreakHash(current.roundIndex, a).compareTo(deterministicTieBreakHash(current.roundIndex, b))
    }

    private fun deterministicTieBreakHash(roundIndex: Int, playerId: PlayerId): String {
        val d = MessageDigest.getInstance("SHA-256")
        d.update(matchSeed)
        d.update(byteArrayOf((roundIndex ushr 8).toByte(), roundIndex.toByte()))
        d.update(playerId.value.toByteArray(Charsets.UTF_8))
        return d.digest().joinToString("") { "%02x".format(it) }
    }

    private fun executeSinglePass(
        state: DastehJoorState,
        fromPlayerId: PlayerId,
        outgoingSlotRef: DeckSlotRef,
        sealedCard: ByteArray,
        wasTimeoutAutoPass: Boolean,
        nowMs: Long
    ): DastehJoorState {
        val toPlayerId = nextClockwiseSeat(state.seatOrder, fromPlayerId)
        val nextSeq = state.passSeq + 1
        val nextRefs = state.handSlotRefsByPlayer.mapValues { it.value.toMutableList() }
        nextRefs.getValue(fromPlayerId).remove(outgoingSlotRef)
        nextRefs.getValue(toPlayerId).add(outgoingSlotRef)

        val nextUnsealed = if (!state.isSealedMode) {
            val map = state.unsealedHandsByPlayer.mapValues { it.value.toMutableList() }
            val moved = map.getValue(fromPlayerId).first { it.slotRef == outgoingSlotRef }
            map.getValue(fromPlayerId).remove(moved)
            map.getValue(toPlayerId).add(moved.copy(receivedAtPassSeq = nextSeq))
            map
        } else {
            state.unsealedHandsByPlayer
        }

        val nextReceivedOrder = state.receivedOrderBySlot + (outgoingSlotRef to nextSeq)
        val nextLastReceived = state.lastReceivedSlotByPlayer + (toPlayerId to outgoingSlotRef)
        val transfer = DastehJoorPendingPass(
            fromPlayerId = fromPlayerId,
            toPlayerId = toPlayerId,
            passSeq = nextSeq,
            outgoingSlotRef = outgoingSlotRef,
            sealedCardForRecipient = sealedCard,
            submittedLogicalMs = nowMs
        )
        val nextTransfers = LinkedHashMap(state.lastTransferBySeq)
        nextTransfers[nextSeq] = transfer
        while (nextTransfers.size > DastehJoorConstants.MAX_PLAYERS * 2) {
            nextTransfers.remove(nextTransfers.keys.first())
        }
        val nextPassCounts = state.stats.totalPassesByPlayer.toMutableMap()
        nextPassCounts[fromPlayerId] = (nextPassCounts[fromPlayerId] ?: 0) + 1

        val nextActive = nextConnectedSeat(state.seatOrder, fromPlayerId, state.disconnectedPlayers) ?: toPlayerId
        return state.copy(
            handSlotRefsByPlayer = nextRefs,
            unsealedHandsByPlayer = nextUnsealed,
            lastReceivedSlotByPlayer = nextLastReceived,
            receivedOrderBySlot = nextReceivedOrder,
            activePlayerId = nextActive,
            passSeq = nextSeq,
            lastTransferBySeq = nextTransfers,
            lastPassEvent = DastehJoorPassEvent(
                passSeq = nextSeq,
                fromPlayerId = fromPlayerId,
                toPlayerId = toPlayerId,
                wasTimeoutAutoPass = wasTimeoutAutoPass,
                timestampLogicalMs = nowMs
            ),
            stats = state.stats.copy(totalPassesByPlayer = nextPassCounts),
            turnStartedLogicalMs = nowMs,
            lastEventLogicalMs = nowMs,
            sequenceNumber = state.sequenceNumber + 1L
        )
    }

    private fun executeAtomicSimultaneousRotation(
        state: DastehJoorState,
        pending: Map<PlayerId, DastehJoorPendingPass>,
        wasTimeoutAutoPass: Boolean,
        nowMs: Long
    ): DastehJoorState {
        val nextSeq = state.passSeq + 1
        val nextRefs = state.handSlotRefsByPlayer.mapValues { it.value.toMutableList() }
        val nextUnsealed = if (!state.isSealedMode) {
            state.unsealedHandsByPlayer.mapValues { it.value.toMutableList() }
        } else {
            emptyMap()
        }
        val nextReceivedOrder = state.receivedOrderBySlot.toMutableMap()
        val nextLastReceived = state.lastReceivedSlotByPlayer.toMutableMap()
        val nextTransfers = LinkedHashMap(state.lastTransferBySeq)
        val nextPassCounts = state.stats.totalPassesByPlayer.toMutableMap()
        var seqCursor = nextSeq

        val movedUnsealed = HashMap<PlayerId, DastehJoorCardInstance>()
        for (pid in state.seatOrder) {
            val p = pending[pid] ?: continue
            nextRefs.getValue(pid).remove(p.outgoingSlotRef)
            if (!state.isSealedMode) {
                val card = nextUnsealed.getValue(pid).first { it.slotRef == p.outgoingSlotRef }
                nextUnsealed.getValue(pid).remove(card)
                movedUnsealed[p.toPlayerId] = card
            }
            nextPassCounts[pid] = (nextPassCounts[pid] ?: 0) + 1
        }
        for (pid in state.seatOrder) {
            val p = pending[pid] ?: continue
            nextRefs.getValue(p.toPlayerId).add(p.outgoingSlotRef)
            if (!state.isSealedMode) {
                movedUnsealed[p.toPlayerId]?.let { nextUnsealed.getValue(p.toPlayerId).add(it.copy(receivedAtPassSeq = nextSeq)) }
            }
            nextReceivedOrder[p.outgoingSlotRef] = nextSeq
            nextLastReceived[p.toPlayerId] = p.outgoingSlotRef
            nextTransfers[seqCursor] = p.copy(passSeq = seqCursor)
            seqCursor++
        }
        while (nextTransfers.size > DastehJoorConstants.MAX_PLAYERS * 3) {
            nextTransfers.remove(nextTransfers.keys.first())
        }

        val firstP = pending.values.firstOrNull()
        return state.copy(
            handSlotRefsByPlayer = nextRefs,
            unsealedHandsByPlayer = if (!state.isSealedMode) nextUnsealed else state.unsealedHandsByPlayer,
            lastReceivedSlotByPlayer = nextLastReceived,
            receivedOrderBySlot = nextReceivedOrder,
            passSeq = nextSeq,
            lastTransferBySeq = nextTransfers,
            pendingSimultaneousPasses = emptyMap(),
            simultaneousReadyPlayers = emptySet(),
            lastPassEvent = firstP?.let {
                DastehJoorPassEvent(
                    passSeq = nextSeq,
                    fromPlayerId = it.fromPlayerId,
                    toPlayerId = it.toPlayerId,
                    wasTimeoutAutoPass = wasTimeoutAutoPass,
                    timestampLogicalMs = nowMs
                )
            },
            stats = state.stats.copy(totalPassesByPlayer = nextPassCounts),
            turnStartedLogicalMs = nowMs,
            lastEventLogicalMs = nowMs,
            sequenceNumber = state.sequenceNumber + 1L
        )
    }

    private fun pickOldestValidSlot(state: DastehJoorState, playerId: PlayerId): DeckSlotRef? {
        val refs = state.handSlotRefsByPlayer[playerId].orEmpty()
        if (refs.isEmpty()) return null
        val forbidden = state.lastReceivedSlotByPlayer[playerId]
        val legal = refs.filter { it != forbidden }.ifEmpty { refs }
        return legal.minWithOrNull(
            compareBy<DeckSlotRef>({ state.receivedOrderBySlot[it] ?: 0 }, { it.slotIndex })
        )
    }

    private fun commandLogicalMs(cmd: DastehJoorCommand): Long = when (cmd) {
        is DastehJoorCommand.CommitInitialDeal -> cmd.nowLogicalMs
        is DastehJoorCommand.CommitLocalDeal -> cmd.nowLogicalMs
        is DastehJoorCommand.PassCard -> cmd.nowLogicalMs
        is DastehJoorCommand.SubmitSimultaneousPass -> cmd.nowLogicalMs
        is DastehJoorCommand.AutoPassOnTimeout -> cmd.nowLogicalMs
        is DastehJoorCommand.ClaimHand -> cmd.nowLogicalMs
        is DastehJoorCommand.SlapHand -> cmd.nowLogicalMs
        is DastehJoorCommand.ResolveSlapRace -> cmd.nowLogicalMs
        is DastehJoorCommand.ResumeAfterBluffReveal -> cmd.nowLogicalMs
        is DastehJoorCommand.AdvanceNextRound -> cmd.nowLogicalMs
        is DastehJoorCommand.CancelDealerUnavailable -> cmd.nowLogicalMs
    }

    companion object {
        fun officialScoreForRank(playerCount: Int, zeroBasedRank: Int): Int = when {
            zeroBasedRank <= 0 -> playerCount
            zeroBasedRank >= playerCount - 1 -> 0
            else -> (playerCount - 1 - zeroBasedRank).coerceAtLeast(1)
        }

        fun nextClockwiseSeat(seatOrder: List<PlayerId>, fromPlayerId: PlayerId): PlayerId {
            val idx = seatOrder.indexOf(fromPlayerId)
            return if (idx < 0) seatOrder.first() else seatOrder[(idx + 1) % seatOrder.size]
        }

        private fun nextConnectedSeat(
            seatOrder: List<PlayerId>,
            fromPlayerId: PlayerId,
            disconnected: Set<PlayerId>
        ): PlayerId? {
            val idx = seatOrder.indexOf(fromPlayerId)
            if (idx < 0) return null
            for (step in 1..seatOrder.size) {
                val candidate = seatOrder[(idx + step) % seatOrder.size]
                if (candidate !in disconnected) return candidate
            }
            return null
        }

        fun computeStandings(scores: Map<PlayerId, Int>): List<PlayerMatchStanding> {
            val sorted = scores.entries.sortedWith(
                compareByDescending<Map.Entry<PlayerId, Int>> { it.value }.thenBy { it.key.value }
            )
            val result = ArrayList<PlayerMatchStanding>(sorted.size)
            var currentRank = 1
            sorted.forEachIndexed { idx, entry ->
                if (idx > 0 && entry.value < sorted[idx - 1].value) {
                    currentRank = idx + 1
                }
                result += PlayerMatchStanding(
                    playerId = entry.key,
                    totalScore = entry.value,
                    rank = currentRank
                )
            }
            return result
        }

        private fun deriveMatchId(seed: ByteArray): String {
            val h = MessageDigest.getInstance("SHA-256").digest(seed)
            return "dj-" + h.take(6).joinToString("") { "%02x".format(it) }
        }
    }
}
