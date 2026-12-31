package com.example.session.games.lifecycle

import com.example.game.bot.BotPlayerCatalog
import com.example.game.carddeck.DeckSlotRef
import com.example.game.carddeck.SecretCardSlotEntry
import com.example.game.core.HiddenStateSealerHook
import com.example.game.dastehjoor.DastehJoorBotAi
import com.example.game.dastehjoor.DastehJoorCardInstance
import com.example.game.dastehjoor.DastehJoorCategoryCatalog
import com.example.game.dastehjoor.DastehJoorCommand
import com.example.game.dastehjoor.DastehJoorConstants
import com.example.game.dastehjoor.DastehJoorDealer
import com.example.game.dastehjoor.DastehJoorMode
import com.example.game.dastehjoor.DastehJoorPhase
import com.example.game.dastehjoor.DastehJoorState
import com.example.game.dastehjoor.DastehJoorStateMachine
import com.example.game.dastehjoor.DastehJoorWireCodec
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
import java.security.MessageDigest

/**
 * درایور چرخه حیات «دسته‌جور» روی ترد Actor:
 * - پخش اولیه مهروموم‌شده HPKE (با بُر دوباره خودکار در صورت ۴تایی اولیه)
 * - گشودن محلی کارت‌های اولیه و انتقال‌های A -> B فقط در RAM
 * - پاس خودکار تایم‌اوت، بستن مسابقه اسلپ، ادامه پس از بلوف و پیشروی دور
 * - اجرای ربات‌های ۳ سطحی با زمان واکنش انسانی (لگ-نرمال قطعی)
 */
internal class DastehJoorLifecycleDriver(
    private val botCoordinator: SessionBotCoordinator
) {
    private val proposedDealActionIds = HashSet<ActionId>()
    private val dealerSecretEntries = LinkedHashMap<String, MutableMap<DeckSlotRef, SecretCardSlotEntry>>()
    private val openedLocalEntriesBySlot = LinkedHashMap<DeckSlotRef, SecretCardSlotEntry>()
    private val openedTransferSeqs = HashSet<Int>()
    private var cachedMatchRoundKey: String? = null
    private var cachedLocalHand: List<DastehJoorCardInstance> = emptyList()
    private val botPassedCatCounts = HashMap<PlayerId, MutableMap<String, Int>>()
    private val botSlapDueMs = HashMap<String, Long>()

    fun localHand(): List<DastehJoorCardInstance> = cachedLocalHand

    fun localSecretEntriesForRefs(refs: List<DeckSlotRef>): List<SecretCardSlotEntry>? {
        val entries = refs.mapNotNull { openedLocalEntriesBySlot[it] }
        return if (entries.size == refs.size) entries else null
    }

    fun localSecretEntryForRef(ref: DeckSlotRef): SecretCardSlotEntry? =
        openedLocalEntriesBySlot[ref]

    fun drive(
        roomId: RoomId,
        roomPhase: RoomPhase,
        completedMatchCount: Int,
        state: DastehJoorState?,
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
        onErrorFa: (String) -> Unit,
        onBotEmoteEvent: (String, PlayerId, List<String>, Long) -> Unit
    ) {
        if (state == null || roomPhase != RoomPhase.IN_MATCH) {
            clearSecrets()
            return
        }
        val matchRoundKey = "${roomId.value}:${state.matchId}:r${state.roundIndex}:e${state.deckEpoch}"
        if (cachedMatchRoundKey != matchRoundKey) {
            cachedMatchRoundKey = matchRoundKey
            openedLocalEntriesBySlot.clear()
            openedTransferSeqs.clear()
            cachedLocalHand = emptyList()
            botSlapDueMs.clear()
        }

        // ۱. پخش اولیه مهروموم‌شده HPKE در آغاز هر دور توسط رهبر فنی
        if (state.phase == DastehJoorPhase.DEALING_PENDING && isLeaderWithCommittedNoOp) {
            val allKeysReady = state.seatOrder.isNotEmpty() && state.seatOrder.all { it in verifiedHpkePublicKeys }
            val dealActionId = ActionId("dj-deal-${state.matchId}-r${state.roundIndex}-e${state.deckEpoch}")
            if (allKeysReady && dealActionId !in proposedDealActionIds && !isActionPendingOrApplied(dealActionId)) {
                val seed = MessageDigest.getInstance("SHA-256")
                    .digest("${roomId.value}:${state.matchId}:${state.roundIndex}".toByteArray(Charsets.UTF_8))
                DastehJoorDealer.generateAndSealDeal(
                    roomId = roomId,
                    matchId = state.matchId,
                    config = state.config,
                    matchSeed = seed,
                    roundIndex = state.roundIndex,
                    deckEpoch = state.deckEpoch,
                    seatOrder = state.seatOrder,
                    dealerPlayerId = localPlayerId,
                    verifiedHpkeKeys = verifiedHpkePublicKeys,
                    nowLogicalMs = maxOf(state.lastEventLogicalMs + 1L, nowMs),
                    sealerHook = sealerHook,
                    random = securityRandom
                ).onSuccess { generated ->
                    val res = proposeCommand(dealActionId, DastehJoorWireCodec.encodeToEnvelope(generated.command))
                    if (res is ProposalResult.Accepted || res is ProposalResult.DuplicateActionId) {
                        proposedDealActionIds += dealActionId
                        dealerSecretEntries[matchRoundKey] = generated.entriesBySlotRef.toMutableMap()
                    }
                }.onFailure { err ->
                    onErrorFa("خطا در آماده‌سازی رمزنگاری «دسته‌جور»: ${err.message}")
                }
            }
            return
        }

        // ۲. گشودن دست محلی (کارت‌های اولیه + انتقال‌های دریافتی A -> B) فقط در RAM
        if (state.isSealedMode && localPlayerId in state.seatOrder && state.phase != DastehJoorPhase.MATCH_FINISHED) {
            syncLocalOpenedCards(roomId, state, localPlayerId, localHpkeKeyPair, sealerHook)
        } else if (state.phase == DastehJoorPhase.MATCH_FINISHED) {
            clearSecrets()
            return
        }

        // ۳. لغو ایمن در صورت خروج پخش‌کننده
        if (state.dealerUnavailable && isLeader) {
            val cancelId = ActionId("dj-cancel-${state.matchId}-r${state.roundIndex}")
            if (!isActionPendingOrApplied(cancelId)) {
                proposeCommand(
                    cancelId,
                    DastehJoorWireCodec.encodeToEnvelope(
                        DastehJoorCommand.CancelDealerUnavailable(
                            roundIndex = state.roundIndex,
                            nowLogicalMs = maxOf(state.lastEventLogicalMs + 1L, nowMs)
                        )
                    )
                )
            }
            return
        }

        if (!isLeaderWithCommittedNoOp) return

        // ۴. مدیریت فازهای گذار و تایم‌اوت‌ها توسط رهبر فنی
        when (state.phase) {
            DastehJoorPhase.PASSING_TURN, DastehJoorPhase.PASSING_SIMULTANEOUS -> {
                driveBotPassesAndClaims(
                    roomId = roomId,
                    matchRoundKey = matchRoundKey,
                    state = state,
                    localPlayerId = localPlayerId,
                    localHpkeKeyPair = localHpkeKeyPair,
                    verifiedHpkePublicKeys = verifiedHpkePublicKeys,
                    sealerHook = sealerHook,
                    nowMs = nowMs,
                    isActionPendingOrApplied = isActionPendingOrApplied,
                    enqueueCommand = enqueueCommand,
                    onBotEmoteEvent = onBotEmoteEvent
                )
                driveTurnTimeout(
                    roomId = roomId,
                    matchRoundKey = matchRoundKey,
                    state = state,
                    localPlayerId = localPlayerId,
                    localHpkeKeyPair = localHpkeKeyPair,
                    verifiedHpkePublicKeys = verifiedHpkePublicKeys,
                    sealerHook = sealerHook,
                    nowMs = nowMs,
                    localAnchoredRemainingMs = localAnchoredRemainingMs,
                    isActionPendingOrApplied = isActionPendingOrApplied,
                    enqueueCommand = enqueueCommand
                )
            }

            DastehJoorPhase.HAND_SLAP_RACE -> {
                driveBotSlaps(
                    state = state,
                    nowMs = nowMs,
                    isActionPendingOrApplied = isActionPendingOrApplied,
                    enqueueCommand = enqueueCommand
                )
                val graceMs = if (state.raceIsBluff) {
                    DastehJoorConstants.BLUFF_RACE_GRACE_MS
                } else {
                    DastehJoorConstants.SLAP_RACE_GRACE_MS
                }
                val rem = localAnchoredRemainingMs(
                    "dj-race:${state.matchId}:r${state.roundIndex}:re${state.raceEpoch}",
                    state.raceStartedLogicalMs,
                    graceMs,
                    nowMs
                )
                if (rem == 0L || state.raceSlapsByPlayer.size >= state.seatOrder.size) {
                    val resolveId = ActionId("dj-resolve-${state.matchId}-re${state.raceEpoch}")
                    if (!isActionPendingOrApplied(resolveId)) {
                        enqueueCommand(
                            resolveId,
                            DastehJoorWireCodec.encodeToEnvelope(
                                DastehJoorCommand.ResolveSlapRace(
                                    raceEpoch = state.raceEpoch,
                                    nowLogicalMs = maxOf(state.lastEventLogicalMs + 1L, nowMs)
                                )
                            )
                        )
                    }
                }
            }

            DastehJoorPhase.BLUFF_RESOLVE -> {
                val waitKey = "dj-bluff-resume:${state.matchId}:re${state.raceEpoch}"
                if (botCoordinator.isTurnReady(waitKey, nowMs) {
                        if (GamePacingConfig.instantForTests) 0L else 2_800L
                    }
                ) {
                    val actId = ActionId("dj-bluff-resume-${state.matchId}-re${state.raceEpoch}")
                    if (!isActionPendingOrApplied(actId)) {
                        enqueueCommand(
                            actId,
                            DastehJoorWireCodec.encodeToEnvelope(
                                DastehJoorCommand.ResumeAfterBluffReveal(
                                    raceEpoch = state.raceEpoch,
                                    nowLogicalMs = maxOf(state.lastEventLogicalMs + 1L, nowMs)
                                )
                            )
                        )
                    }
                }
            }

            DastehJoorPhase.ROUND_RESULTS -> {
                val waitKey = "dj-next-round:${state.matchId}:r${state.roundIndex}"
                if (botCoordinator.isTurnReady(waitKey, nowMs) {
                        if (GamePacingConfig.instantForTests) 0L else DastehJoorConstants.ROUND_RESULTS_AUTO_ADVANCE_MS
                    }
                ) {
                    val actId = ActionId("dj-adv-${state.matchId}-r${state.roundIndex}-m$completedMatchCount")
                    if (!isActionPendingOrApplied(actId)) {
                        enqueueCommand(
                            actId,
                            DastehJoorWireCodec.encodeToEnvelope(
                                DastehJoorCommand.AdvanceNextRound(
                                    completedRoundIndex = state.roundIndex,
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

    private fun syncLocalOpenedCards(
        roomId: RoomId,
        state: DastehJoorState,
        localPlayerId: PlayerId,
        localHpkeKeyPair: PrivatePayloadSealer.HpkeRecipientKeyPair,
        sealerHook: HiddenStateSealerHook
    ) {
        if (openedLocalEntriesBySlot.isEmpty() && localPlayerId in state.sealedInitialHandsByPlayer) {
            DastehJoorDealer.openLocalInitialHand(
                roomId = roomId,
                matchState = state,
                localPlayerId = localPlayerId,
                localHpkeKeyPair = localHpkeKeyPair,
                sealerHook = sealerHook
            ).onSuccess { entries ->
                entries.forEach { openedLocalEntriesBySlot[it.slotRef] = it }
            }
        }
        state.lastTransferBySeq.forEach { (seq, transfer) ->
            if (transfer.toPlayerId == localPlayerId &&
                seq !in openedTransferSeqs &&
                transfer.sealedCardForRecipient.isNotEmpty()
            ) {
                DastehJoorDealer.openCardTransfer(
                    roomId = roomId,
                    matchId = state.matchId,
                    roundIndex = state.roundIndex,
                    passSeq = seq,
                    recipientPlayerId = localPlayerId,
                    ciphertext = transfer.sealedCardForRecipient,
                    localHpkeKeyPair = localHpkeKeyPair,
                    sealerHook = sealerHook
                ).onSuccess { entry ->
                    openedLocalEntriesBySlot[entry.slotRef] = entry
                    openedTransferSeqs += seq
                }
            }
        }
        val myRefs = state.handSlotRefsByPlayer[localPlayerId].orEmpty()
        cachedLocalHand = myRefs.mapNotNull { ref ->
            val entry = openedLocalEntriesBySlot[ref] ?: return@mapNotNull null
            val card = DastehJoorCategoryCatalog.resolveCard(entry.cardCode, state.config.customCategories)
            DastehJoorCardInstance(
                slotRef = ref,
                card = card,
                receivedAtPassSeq = state.receivedOrderBySlot[ref] ?: 0
            )
        }
    }

    private fun driveBotPassesAndClaims(
        roomId: RoomId,
        matchRoundKey: String,
        state: DastehJoorState,
        localPlayerId: PlayerId,
        localHpkeKeyPair: PrivatePayloadSealer.HpkeRecipientKeyPair,
        verifiedHpkePublicKeys: Map<PlayerId, HpkePublicKey>,
        sealerHook: HiddenStateSealerHook,
        nowMs: Long,
        isActionPendingOrApplied: (ActionId) -> Boolean,
        enqueueCommand: (ActionId, VersionedPayloadEnvelope) -> Unit,
        onBotEmoteEvent: (String, PlayerId, List<String>, Long) -> Unit
    ) {
        val entriesMap = loadOrOpenDealerEntries(roomId, matchRoundKey, state, localPlayerId, localHpkeKeyPair, sealerHook) ?: return
        val topScore = state.scoresByPlayer.values.maxOrNull() ?: 0

        // اول بررسی ادعای «دست!» (یا بلوف) توسط هر ربات دارای ۴تایی
        val bots = state.seatOrder.filter { BotPlayerCatalog.isBotPlayerId(it) }
        for (botId in bots) {
            val refs = state.handSlotRefsByPlayer[botId].orEmpty()
            val hand = buildCardInstances(refs, entriesMap, state)
            if (hand.size != DastehJoorConstants.CARDS_PER_CATEGORY) continue
            val claimRng = DastehJoorBotAi.deterministicRng(state.matchId, state.roundIndex, state.passSeq, botId)
            val claimDecision = DastehJoorBotAi.shouldClaimHand(
                hand = hand,
                bluffEnabled = state.config.bluffEnabled,
                difficulty = botCoordinator.currentBotDifficulty(),
                isLeadingOrTied = (state.scoresByPlayer[botId] ?: 0) >= topScore,
                rng = claimRng
            )
            if (claimDecision.shouldClaim) {
                val claimKey = "dj-bot-claim:${state.matchId}:r${state.roundIndex}:s${state.passSeq}:${botId.value}"
                if (botCoordinator.isTurnReady(claimKey, nowMs) {
                        if (GamePacingConfig.instantForTests) 0L else DastehJoorBotAi.sampleReactionTimeMs(
                            botCoordinator.currentBotDifficulty(),
                            claimRng
                        )
                    }
                ) {
                    val revealed = refs.mapNotNull { entriesMap[it] }
                    if (revealed.size == DastehJoorConstants.CARDS_PER_CATEGORY) {
                        val actionId = ActionId("dj-claim-${state.matchId}-r${state.roundIndex}-s${state.passSeq}-${botId.value}")
                        if (!isActionPendingOrApplied(actionId)) {
                            onBotEmoteEvent(
                                "dj-emote-claim:${state.matchId}:s${state.passSeq}",
                                botId,
                                listOf("fire", "wow"),
                                nowMs
                            )
                            enqueueCommand(
                                actionId,
                                DastehJoorWireCodec.encodeToEnvelope(
                                    DastehJoorCommand.ClaimHand(
                                        claimantPlayerId = botId,
                                        roundIndex = state.roundIndex,
                                        revealedEntries = revealed,
                                        isBluffDeclaration = claimDecision.isBluff,
                                        nowLogicalMs = maxOf(state.lastEventLogicalMs + 1L, nowMs)
                                    )
                                )
                            )
                        }
                    }
                }
                return
            }
        }

        // دوم: پاس نوبتی یا هم‌زمان ربات‌ها
        val botsNeedingPass = when (state.phase) {
            DastehJoorPhase.PASSING_TURN -> listOfNotNull(state.activePlayerId?.takeIf { BotPlayerCatalog.isBotPlayerId(it) })
            DastehJoorPhase.PASSING_SIMULTANEOUS -> bots.filter { it !in state.pendingSimultaneousPasses }
            else -> emptyList()
        }
        val botId = botsNeedingPass.firstOrNull() ?: return
        val passKey = "dj-bot-pass:${state.matchId}:r${state.roundIndex}:s${state.passSeq}:${botId.value}"
        if (!botCoordinator.isTurnReady(passKey, nowMs) {
                GamePacingConfig.botBaseThinkDelayMs(botCoordinator.currentAnimationSpeed())
            }
        ) return

        val refs = state.handSlotRefsByPlayer[botId].orEmpty()
        val hand = buildCardInstances(refs, entriesMap, state)
        if (hand.isEmpty()) return
        val chosen = DastehJoorBotAi.chooseCardToPass(
            hand = hand,
            forbiddenSlotRef = state.lastReceivedSlotByPlayer[botId],
            difficulty = botCoordinator.currentBotDifficulty(),
            passedCategoryCountsToNeighbor = botPassedCatCounts[botId].orEmpty(),
            rng = DastehJoorBotAi.deterministicRng(state.matchId, state.roundIndex, state.passSeq + 7, botId)
        )
        val entry = entriesMap[chosen.slotRef] ?: return
        val recipient = DastehJoorStateMachine.nextClockwiseSeat(state.seatOrder, botId)
        val recipientKey = verifiedHpkePublicKeys[recipient] ?: return
        val sealed = DastehJoorDealer.sealCardTransfer(
            roomId = roomId,
            matchId = state.matchId,
            roundIndex = state.roundIndex,
            passSeq = state.passSeq + 1,
            recipientPlayerId = recipient,
            entry = entry,
            recipientHpkeKey = recipientKey,
            sealerHook = sealerHook
        ).getOrNull() ?: return

        val actionId = ActionId("dj-pass-${state.matchId}-r${state.roundIndex}-s${state.passSeq}-${botId.value}")
        if (isActionPendingOrApplied(actionId)) return

        val passedMap = botPassedCatCounts.getOrPut(botId) { HashMap() }
        passedMap[chosen.card.categoryId] = (passedMap[chosen.card.categoryId] ?: 0) + 1

        val cmd: DastehJoorCommand = if (state.config.mode == DastehJoorMode.FAST_SIMULTANEOUS) {
            DastehJoorCommand.SubmitSimultaneousPass(
                actorPlayerId = botId,
                roundIndex = state.roundIndex,
                expectedPassSeq = state.passSeq,
                outgoingSlotRef = chosen.slotRef,
                sealedCardForRecipient = sealed,
                nowLogicalMs = maxOf(state.lastEventLogicalMs + 1L, nowMs)
            )
        } else {
            DastehJoorCommand.PassCard(
                actorPlayerId = botId,
                roundIndex = state.roundIndex,
                expectedPassSeq = state.passSeq,
                outgoingSlotRef = chosen.slotRef,
                sealedCardForRecipient = sealed,
                nowLogicalMs = maxOf(state.lastEventLogicalMs + 1L, nowMs)
            )
        }
        enqueueCommand(actionId, DastehJoorWireCodec.encodeToEnvelope(cmd))
    }

    private fun driveBotSlaps(
        state: DastehJoorState,
        nowMs: Long,
        isActionPendingOrApplied: (ActionId) -> Boolean,
        enqueueCommand: (ActionId, VersionedPayloadEnvelope) -> Unit
    ) {
        val pendingBots = state.seatOrder.filter {
            BotPlayerCatalog.isBotPlayerId(it) && it !in state.raceSlapsByPlayer
        }
        for (botId in pendingBots) {
            val key = "${state.matchId}:re${state.raceEpoch}:${botId.value}"
            val rng = DastehJoorBotAi.deterministicRng(state.matchId, state.roundIndex, state.raceEpoch, botId)
            if (state.raceIsBluff && !DastehJoorBotAi.shouldSlapDuringBluff(botCoordinator.currentBotDifficulty(), rng)) {
                continue
            }
            val reactionMs = DastehJoorBotAi.sampleReactionTimeMs(botCoordinator.currentBotDifficulty(), rng)
            val dueMs = botSlapDueMs.getOrPut(key) {
                if (GamePacingConfig.instantForTests) nowMs else state.raceStartedLogicalMs + reactionMs
            }
            if (nowMs >= dueMs) {
                val actionId = ActionId("dj-slap-${state.matchId}-re${state.raceEpoch}-${botId.value}")
                if (!isActionPendingOrApplied(actionId)) {
                    enqueueCommand(
                        actionId,
                        DastehJoorWireCodec.encodeToEnvelope(
                            DastehJoorCommand.SlapHand(
                                playerId = botId,
                                raceEpoch = state.raceEpoch,
                                localReactionMs = reactionMs,
                                clientClaimedAtMs = state.raceStartedLogicalMs + reactionMs,
                                nowLogicalMs = maxOf(state.lastEventLogicalMs + 1L, nowMs)
                            )
                        )
                    )
                }
            }
        }
    }

    private fun driveTurnTimeout(
        roomId: RoomId,
        matchRoundKey: String,
        state: DastehJoorState,
        localPlayerId: PlayerId,
        localHpkeKeyPair: PrivatePayloadSealer.HpkeRecipientKeyPair,
        verifiedHpkePublicKeys: Map<PlayerId, HpkePublicKey>,
        sealerHook: HiddenStateSealerHook,
        nowMs: Long,
        localAnchoredRemainingMs: (String, Long, Long, Long) -> Long,
        isActionPendingOrApplied: (ActionId) -> Boolean,
        enqueueCommand: (ActionId, VersionedPayloadEnvelope) -> Unit
    ) {
        val rem = localAnchoredRemainingMs(
            "dj-turn:${state.matchId}:r${state.roundIndex}:s${state.passSeq}:${state.turnStartedLogicalMs}",
            state.turnStartedLogicalMs,
            state.config.turnTimerMs,
            nowMs
        )
        if (rem != 0L) return
        val actionId = ActionId("dj-timeout-${state.matchId}-r${state.roundIndex}-s${state.passSeq}")
        if (isActionPendingOrApplied(actionId)) return

        val entriesMap = loadOrOpenDealerEntries(roomId, matchRoundKey, state, localPlayerId, localHpkeKeyPair, sealerHook) ?: return
        val playersNeedingFallback = when (state.phase) {
            DastehJoorPhase.PASSING_TURN -> listOfNotNull(state.activePlayerId)
            DastehJoorPhase.PASSING_SIMULTANEOUS -> state.seatOrder.filter { it !in state.pendingSimultaneousPasses }
            else -> emptyList()
        }
        val fallbackSealed = LinkedHashMap<PlayerId, ByteArray>()
        for (pid in playersNeedingFallback) {
            val refs = state.handSlotRefsByPlayer[pid].orEmpty()
            val forbidden = state.lastReceivedSlotByPlayer[pid]
            val slot = refs.filter { it != forbidden }.ifEmpty { refs }
                .minWithOrNull(compareBy<DeckSlotRef>({ state.receivedOrderBySlot[it] ?: 0 }, { it.slotIndex }))
                ?: continue
            val entry = entriesMap[slot] ?: continue
            val recipient = DastehJoorStateMachine.nextClockwiseSeat(state.seatOrder, pid)
            val key = verifiedHpkePublicKeys[recipient] ?: return
            val ct = DastehJoorDealer.sealCardTransfer(
                roomId = roomId,
                matchId = state.matchId,
                roundIndex = state.roundIndex,
                passSeq = state.passSeq + 1,
                recipientPlayerId = recipient,
                entry = entry,
                recipientHpkeKey = key,
                sealerHook = sealerHook
            ).getOrNull() ?: return
            fallbackSealed[pid] = ct
        }
        enqueueCommand(
            actionId,
            DastehJoorWireCodec.encodeToEnvelope(
                DastehJoorCommand.AutoPassOnTimeout(
                    expectedPassSeq = state.passSeq,
                    nowLogicalMs = maxOf(nowMs, state.turnStartedLogicalMs + state.config.turnTimerMs),
                    fallbackSealedByPlayer = fallbackSealed
                )
            )
        )
    }

    private fun buildCardInstances(
        refs: List<DeckSlotRef>,
        entriesMap: Map<DeckSlotRef, SecretCardSlotEntry>,
        state: DastehJoorState
    ): List<DastehJoorCardInstance> = refs.mapNotNull { ref ->
        val entry = entriesMap[ref] ?: return@mapNotNull null
        DastehJoorCardInstance(
            slotRef = ref,
            card = DastehJoorCategoryCatalog.resolveCard(entry.cardCode, state.config.customCategories),
            receivedAtPassSeq = state.receivedOrderBySlot[ref] ?: 0
        )
    }

    private fun loadOrOpenDealerEntries(
        roomId: RoomId,
        matchRoundKey: String,
        state: DastehJoorState,
        localPlayerId: PlayerId,
        localHpkeKeyPair: PrivatePayloadSealer.HpkeRecipientKeyPair,
        sealerHook: HiddenStateSealerHook
    ): MutableMap<DeckSlotRef, SecretCardSlotEntry>? {
        return dealerSecretEntries[matchRoundKey]
            ?: DastehJoorDealer.openDealerDeckBundle(
                roomId = roomId,
                matchState = state,
                dealerPlayerId = localPlayerId,
                dealerHpkeKeyPair = localHpkeKeyPair,
                sealerHook = sealerHook
            ).getOrNull()?.entries?.associateBy { it.slotRef }?.toMutableMap()?.also {
                dealerSecretEntries[matchRoundKey] = it
            }
    }

    fun clearSecrets() {
        cachedLocalHand = emptyList()
        openedLocalEntriesBySlot.clear()
        openedTransferSeqs.clear()
        dealerSecretEntries.clear()
        botSlapDueMs.clear()
        botPassedCatCounts.clear()
    }

    fun reset() {
        clearSecrets()
        proposedDealActionIds.clear()
        cachedMatchRoundKey = null
    }
}
