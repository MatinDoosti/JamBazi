package com.example.game.kahroba

import com.example.game.core.GameParticipantSnapshot
import com.example.game.core.GameSessionContext
import com.example.game.core.GameSessionStateMachine
import com.example.game.core.GameTransitionOutcome
import com.example.game.core.PlayerMatchStanding
import com.example.governance.ParticipantStatus
import com.example.governance.PlayerId
import com.example.raft.model.ActionId

/**
 * ماشین وضعیت قطعی بازی «کهربا» منطبق بر قرارداد `GameSessionStateMachine`.
 */
class KahrobaStateMachine(
    private val config: KahrobaRulesConfig = KahrobaRulesConfig(),
    private val initialParticipants: List<GameParticipantSnapshot>,
    private val matchSeed: ByteArray,
    private val matchId: String = KahrobaConstants.GAME_ID
) : GameSessionStateMachine<KahrobaMatchState, KahrobaCommand> {

    private var internalState: KahrobaMatchState = KahrobaRulesEngine.createInitialState(
        config = config,
        participants = initialParticipants,
        matchSeed = matchSeed,
        matchId = matchId
    )

    override val gameId: String = KahrobaConstants.GAME_ID

    override val state: KahrobaMatchState
        get() = internalState

    override val isMatchFinished: Boolean
        get() = internalState.phase == KahrobaPhase.MATCH_FINISHED

    override val finalStandings: List<PlayerMatchStanding>
        get() = internalState.standings

    private val appliedActionIds = LinkedHashSet<ActionId>()

    override fun applyCommand(
        context: GameSessionContext,
        actionId: ActionId,
        command: KahrobaCommand
    ): GameTransitionOutcome {
        if (!appliedActionIds.add(actionId)) {
            return GameTransitionOutcome.Applied("DUPLICATE_ACTION_ID_IGNORED")
        }
        val actor = resolveActorFromActionId(actionId, context)
            ?: return GameTransitionOutcome.Rejected("فرستنده فرمان مشخص نیست.")
        if (command is KahrobaCommand.SelectVariant) {
            val hostId = context.humanHostPlayerId ?: initialParticipants.firstOrNull()?.playerId
            if (hostId != null && actor != hostId) {
                return GameTransitionOutcome.Rejected("فقط میزبان می‌تواند گونه بازی را تغییر دهد.")
            }
        }
        return applyCommandForActor(actor, command, sessionContext = context)
    }

    override fun onParticipantStatusChanged(
        context: GameSessionContext,
        playerId: PlayerId,
        newStatus: ParticipantStatus
    ): GameTransitionOutcome? {
        val current = internalState
        if (!current.isParticipant(playerId)) return null
        val updatedParticipants = current.participants.map { p ->
            if (p.playerId == playerId) p.copy(status = newStatus) else p
        }
        val updatedState = if (current.subPhase == KahrobaSubPhase.DISCARD_TOKENS && current.activePlayerId == playerId) {
            val leaver = current.playerState(playerId)
            if (leaver != null) {
                val restoredBank = current.bankTokens.toMutableMap()
                for ((gem, count) in leaver.tokens) {
                    if (count > 0) restoredBank[gem] = (restoredBank[gem] ?: 0) + count
                }
                val clearedLeaver = leaver.copy(tokens = KahrobaRulesEngine.emptyTokenMap())
                current.copy(
                    participants = updatedParticipants,
                    players = current.players.map { if (it.playerId == playerId) clearedLeaver else it },
                    bankTokens = restoredBank,
                    subPhase = KahrobaSubPhase.NORMAL_TURN
                )
            } else {
                current.copy(participants = updatedParticipants, subPhase = KahrobaSubPhase.NORMAL_TURN)
            }
        } else {
            current.copy(participants = updatedParticipants)
        }
        val isPermanentLeave = newStatus == ParticipantStatus.LEFT || newStatus == ParticipantStatus.KICKED
        if (!isPermanentLeave || current.phase == KahrobaPhase.MATCH_FINISHED) {
            internalState = updatedState
            return null
        }

        val activeIndices = updatedState.players.indices.filter { idx ->
            val pid = updatedState.players[idx].playerId
            val status = updatedState.participants.firstOrNull { it.playerId == pid }?.status
            status != ParticipantStatus.LEFT && status != ParticipantStatus.KICKED
        }
        if (activeIndices.size < 2) {
            val standings = KahrobaRulesEngine.buildStandings(updatedState.players, updatedState.variant.usesCities)
            val winner = activeIndices.firstOrNull()?.let { updatedState.players[it].playerId }
                ?: standings.firstOrNull()?.playerId
            internalState = updatedState.copy(
                phase = KahrobaPhase.MATCH_FINISHED,
                subPhase = KahrobaSubPhase.NORMAL_TURN,
                eligibleNobleIds = emptyList(),
                winnerPlayerId = winner,
                standings = standings,
                sequenceNumber = current.sequenceNumber + 1L,
                lastEventLogicalMs = current.lastEventLogicalMs + 1L,
                lastActionEventFa = "تعداد بازیکنان کافی نیست؛ مسابقه «کهربا» به پایان رسید."
            )
            return GameTransitionOutcome.Applied(summary = "match_finished_insufficient_players")
        }

        if (current.activePlayerId == playerId) {
            val departedIdx = current.activeSeatIndex
            val lastActiveIdx = activeIndices.last()
            if (current.isFinalRound && departedIdx >= lastActiveIdx) {
                val standings = KahrobaRulesEngine.buildStandings(updatedState.players, updatedState.variant.usesCities)
                val winner = standings.firstOrNull()?.playerId
                internalState = updatedState.copy(
                    phase = KahrobaPhase.MATCH_FINISHED,
                    subPhase = KahrobaSubPhase.NORMAL_TURN,
                    eligibleNobleIds = emptyList(),
                    winnerPlayerId = winner,
                    standings = standings,
                    sequenceNumber = current.sequenceNumber + 1L,
                    lastEventLogicalMs = current.lastEventLogicalMs + 1L,
                    lastActionEventFa = "پایان بازی «کهربا» پس از خروج بازیکن."
                )
                return GameTransitionOutcome.Applied(summary = "match_finished_on_leave")
            }
            var nextSeat = (departedIdx + 1) % updatedState.players.size
            var nextTurn = if (nextSeat == 0) current.turnNumber + 1 else current.turnNumber
            while (nextSeat !in activeIndices) {
                nextSeat = (nextSeat + 1) % updatedState.players.size
                if (nextSeat == 0) nextTurn += 1
            }
            internalState = updatedState.copy(
                activeSeatIndex = nextSeat,
                turnNumber = nextTurn,
                subPhase = KahrobaSubPhase.NORMAL_TURN,
                eligibleNobleIds = emptyList(),
                sequenceNumber = current.sequenceNumber + 1L,
                lastEventLogicalMs = current.lastEventLogicalMs + 1L
            )
            return GameTransitionOutcome.Applied(summary = "participant_left_turn_advanced")
        }

        internalState = updatedState
        return GameTransitionOutcome.Applied(summary = "participant_left")
    }

    override fun onEarlyTermination(context: GameSessionContext): GameTransitionOutcome {
        val current = internalState
        if (current.phase == KahrobaPhase.MATCH_FINISHED) {
            return GameTransitionOutcome.Applied(summary = "already_finished")
        }
        val standings = KahrobaRulesEngine.buildStandings(current.players, current.variant.usesCities)
        val winner = standings.firstOrNull()?.playerId
        internalState = current.copy(
            phase = KahrobaPhase.MATCH_FINISHED,
            winnerPlayerId = winner,
            standings = standings,
            lastActionEventFa = "مسابقه «کهربا» زودتر از موعد به پایان رسید.",
            sequenceNumber = current.sequenceNumber + 1L
        )
        return GameTransitionOutcome.Applied(summary = "early_termination")
    }

    fun applyCommandForActor(
        actorPlayerId: PlayerId,
        command: KahrobaCommand,
        sessionContext: GameSessionContext? = null
    ): GameTransitionOutcome {
        val current = internalState
        val logicalMs = maxOf(current.lastEventLogicalMs + 1L, command.nowLogicalMs)
        when (command) {
            is KahrobaCommand.CommitInitialSealedDecks -> return handleCommitInitialSealedDecks(current, actorPlayerId, command, logicalMs)
            is KahrobaCommand.RevealDrawnCard -> return handleRevealDrawnCard(current, actorPlayerId, command, logicalMs)
            is KahrobaCommand.RevealBlindReserveSealed -> return handleRevealBlindReserveSealed(current, actorPlayerId, command, logicalMs)
            is KahrobaCommand.VerifyFullDeckReveal -> return handleVerifyFullDeckReveal(sessionContext, current, command, logicalMs)
            else -> Unit
        }
        if (current.isSealedDeckMode && (current.pendingRefillTier != null || current.pendingBlindReservePlayerId != null)) {
            return GameTransitionOutcome.Rejected("در انتظار افشای کارت بعدی دسته از سوی پخش‌کننده هستیم.")
        }
        val result = when (command) {
            is KahrobaCommand.TakeDifferentGems ->
                KahrobaRulesEngine.takeDifferentGems(current, actorPlayerId, command.gems, logicalMs)
            is KahrobaCommand.TakeTwoSameGem ->
                KahrobaRulesEngine.takeTwoSameGem(current, actorPlayerId, command.gem, logicalMs)
            is KahrobaCommand.ReserveBoardCard ->
                KahrobaRulesEngine.reserveBoardCard(current, actorPlayerId, command.tier, command.slot, logicalMs)
            is KahrobaCommand.ReserveDeckTop ->
                if (current.isSealedDeckMode) {
                    return handleSealedReserveDeckTop(current, actorPlayerId, command.tier, logicalMs)
                } else {
                    KahrobaRulesEngine.reserveDeckTop(current, actorPlayerId, command.tier, logicalMs)
                }
            is KahrobaCommand.PurchaseBoardCard ->
                KahrobaRulesEngine.purchaseBoardCard(current, actorPlayerId, command.tier, command.slot, logicalMs)
            is KahrobaCommand.PurchaseReservedCard ->
                KahrobaRulesEngine.purchaseReservedCard(current, actorPlayerId, command.cardId, logicalMs)
            is KahrobaCommand.DiscardTokens ->
                KahrobaRulesEngine.discardTokens(current, actorPlayerId, command.tokens, logicalMs)
            is KahrobaCommand.SelectNoble ->
                KahrobaRulesEngine.selectNoble(current, actorPlayerId, command.nobleId, logicalMs)
            is KahrobaCommand.SelectVariant ->
                KahrobaRulesEngine.selectVariant(current, command.variant, matchSeed, logicalMs)
        }

        return when (result) {
            is KahrobaRulesEngine.TransitionResult.Ok -> {
                var next = result.newState
                if (current.isSealedDeckMode) {
                    when (command) {
                        is KahrobaCommand.ReserveBoardCard -> {
                            val slotEmpty = next.boardCard(command.tier, command.slot) == null
                            if (slotEmpty && next.deckCount(command.tier) > 0) {
                                next = next.copy(pendingRefillTier = command.tier, pendingRefillSlot = command.slot)
                            }
                        }
                        is KahrobaCommand.PurchaseBoardCard -> {
                            val slotEmpty = next.boardCard(command.tier, command.slot) == null
                            if (slotEmpty && next.deckCount(command.tier) > 0) {
                                next = next.copy(pendingRefillTier = command.tier, pendingRefillSlot = command.slot)
                            }
                        }
                        else -> Unit
                    }
                }
                internalState = next
                GameTransitionOutcome.Applied(summary = result.eventSummaryFa)
            }
            is KahrobaRulesEngine.TransitionResult.Rejected ->
                GameTransitionOutcome.Rejected(reason = result.reasonFa)
        }
    }

    private fun handleCommitInitialSealedDecks(
        current: KahrobaMatchState,
        actor: PlayerId,
        cmd: KahrobaCommand.CommitInitialSealedDecks,
        logicalMs: Long
    ): GameTransitionOutcome {
        if (current.turnNumber > 1 || current.sequenceNumber > 0L) {
            return GameTransitionOutcome.Rejected("تعهد اولیه دسته‌ها فقط پیش از شروع نوبت اول مجاز است.")
        }
        if (cmd.dealerPlayerId != actor && !com.example.game.bot.BotPlayerCatalog.isBotPlayerId(actor)) {
            return GameTransitionOutcome.Rejected("ONLY_DEALER_CAN_COMMIT_KAHROBA_DECKS")
        }
        if (cmd.deckCommitmentHash.size != 32 || cmd.dealerSealedDeckEnvelope.isEmpty()) {
            return GameTransitionOutcome.Rejected("INVALID_KAHROBA_DECK_COMMITMENT")
        }
        val board = mapOf(
            1 to cmd.tier1MarketIds.map { KahrobaDeckCatalog.cardsById.getValue(it) },
            2 to cmd.tier2MarketIds.map { KahrobaDeckCatalog.cardsById.getValue(it) },
            3 to cmd.tier3MarketIds.map { KahrobaDeckCatalog.cardsById.getValue(it) }
        )
        val counts = mapOf(1 to cmd.tier1DeckCount, 2 to cmd.tier2DeckCount, 3 to cmd.tier3DeckCount)
        val nobles = cmd.nobleIds.mapNotNull { id -> KahrobaDeckCatalog.allNobles.firstOrNull { it.id == id } }
        val cities = cmd.cityIds.mapNotNull { id -> KahrobaDeckCatalog.allCities.firstOrNull { it.id == id } }
        val initialHist = mapOf(
            1 to cmd.tier1MarketIds.toList(),
            2 to cmd.tier2MarketIds.toList(),
            3 to cmd.tier3MarketIds.toList()
        )
        internalState = current.copy(
            isSealedDeckMode = true,
            dealerPlayerId = cmd.dealerPlayerId,
            deckCommitmentHash = cmd.deckCommitmentHash.copyOf(),
            dealerSealedDeckEnvelope = cmd.dealerSealedDeckEnvelope.copyOf(),
            boardByTier = board,
            decksByTier = mapOf(1 to emptyList(), 2 to emptyList(), 3 to emptyList()),
            deckCountsByTier = counts,
            availableNobles = nobles,
            availableCities = cities,
            revealedDrawHistoryByTier = initialHist,
            pendingRefillTier = null,
            pendingRefillSlot = null,
            pendingBlindReservePlayerId = null,
            pendingBlindReserveTier = null,
            deckIntegrityVerified = null,
            sequenceNumber = current.sequenceNumber + 1L,
            lastEventLogicalMs = logicalMs,
            lastActionEventFa = "دسته‌های کهربا با تعهد SHA-256 و رمزنگاری HPKE قفل شدند."
        )
        return GameTransitionOutcome.Applied("kahroba_sealed_decks_committed")
    }

    private fun handleSealedReserveDeckTop(
        current: KahrobaMatchState,
        actor: PlayerId,
        tier: Int,
        logicalMs: Long
    ): GameTransitionOutcome {
        val player = current.playerState(actor) ?: return GameTransitionOutcome.Rejected("بازیکن یافت نشد.")
        if (current.activePlayerId != actor) return GameTransitionOutcome.Rejected("الان نوبت شما نیست.")
        if (player.reservedCards.size >= 3) return GameTransitionOutcome.Rejected("حداکثر ۳ کارت رزرو مجاز است.")
        if (current.deckCount(tier) <= 0) return GameTransitionOutcome.Rejected("این دسته کارت خالی شده است.")
        internalState = current.copy(
            pendingBlindReservePlayerId = actor,
            pendingBlindReserveTier = tier,
            sequenceNumber = current.sequenceNumber + 1L,
            lastEventLogicalMs = logicalMs
        )
        return GameTransitionOutcome.Applied("blind_reserve_pending_seal")
    }

    private fun handleRevealDrawnCard(
        current: KahrobaMatchState,
        actor: PlayerId,
        cmd: KahrobaCommand.RevealDrawnCard,
        logicalMs: Long
    ): GameTransitionOutcome {
        if (!current.isSealedDeckMode) return GameTransitionOutcome.Rejected("NOT_IN_SEALED_DECK_MODE")
        if (actor != current.dealerPlayerId && !com.example.game.bot.BotPlayerCatalog.isBotPlayerId(actor)) {
            return GameTransitionOutcome.Rejected("ONLY_DEALER_CAN_REVEAL_CARD")
        }
        val reqTier = current.pendingRefillTier ?: return GameTransitionOutcome.Rejected("NO_PENDING_REFILL")
        val reqSlot = current.pendingRefillSlot ?: return GameTransitionOutcome.Rejected("NO_PENDING_REFILL")
        if (cmd.tier != reqTier || cmd.slot != reqSlot) {
            return GameTransitionOutcome.Rejected("REFILL_SLOT_MISMATCH")
        }
        val card = KahrobaDeckCatalog.cardsById[cmd.drawnCardId]
            ?: return GameTransitionOutcome.Rejected("UNKNOWN_KAHROBA_CARD")
        if (card.tier != cmd.tier) return GameTransitionOutcome.Rejected("DRAWN_CARD_TIER_MISMATCH")
        val newBoard = current.boardByTier.toMutableMap()
        val row = newBoard[cmd.tier].orEmpty().toMutableList()
        while (row.size <= cmd.slot) row.add(null)
        row[cmd.slot] = card
        newBoard[cmd.tier] = row
        val newCounts = current.deckCountsByTier.toMutableMap()
        newCounts[cmd.tier] = (current.deckCount(cmd.tier) - 1).coerceAtLeast(0)
        val newHist = current.revealedDrawHistoryByTier.toMutableMap()
        newHist[cmd.tier] = newHist[cmd.tier].orEmpty() + cmd.drawnCardId
        internalState = current.copy(
            boardByTier = newBoard,
            deckCountsByTier = newCounts,
            revealedDrawHistoryByTier = newHist,
            pendingRefillTier = null,
            pendingRefillSlot = null,
            sequenceNumber = current.sequenceNumber + 1L,
            lastEventLogicalMs = logicalMs
        )
        return GameTransitionOutcome.Applied("market_refilled")
    }

    private fun handleRevealBlindReserveSealed(
        current: KahrobaMatchState,
        actor: PlayerId,
        cmd: KahrobaCommand.RevealBlindReserveSealed,
        logicalMs: Long
    ): GameTransitionOutcome {
        if (!current.isSealedDeckMode) return GameTransitionOutcome.Rejected("NOT_IN_SEALED_DECK_MODE")
        if (actor != current.dealerPlayerId && !com.example.game.bot.BotPlayerCatalog.isBotPlayerId(actor)) {
            return GameTransitionOutcome.Rejected("ONLY_DEALER_CAN_SEAL_RESERVE")
        }
        val target = current.pendingBlindReservePlayerId ?: return GameTransitionOutcome.Rejected("NO_PENDING_BLIND_RESERVE")
        val reqTier = current.pendingBlindReserveTier ?: return GameTransitionOutcome.Rejected("NO_PENDING_BLIND_RESERVE")
        if (target != cmd.targetPlayerId || reqTier != cmd.tier) {
            return GameTransitionOutcome.Rejected("BLIND_RESERVE_TARGET_MISMATCH")
        }
        val newSealed = current.sealedBlindReservesByPlayer.toMutableMap()
        newSealed[target] = newSealed[target].orEmpty() + cmd.sealedCardCiphertext.copyOf()
        val newCounts = current.deckCountsByTier.toMutableMap()
        newCounts[cmd.tier] = (current.deckCount(cmd.tier) - 1).coerceAtLeast(0)
        val newBank = current.bankTokens.toMutableMap()
        val goldGained = if ((newBank[KahrobaGem.GOLD] ?: 0) > 0) {
            newBank[KahrobaGem.GOLD] = (newBank[KahrobaGem.GOLD] ?: 0) - 1
            1
        } else 0
        val updatedPlayers = current.players.map { p ->
            if (p.playerId != target) p else {
                val tokens = p.tokens.toMutableMap()
                if (goldGained > 0) tokens[KahrobaGem.GOLD] = (tokens[KahrobaGem.GOLD] ?: 0) + 1
                p.copy(
                    tokens = tokens,
                    reservedCards = p.reservedCards + KahrobaReservedCard(
                        card = KahrobaCard.redactedPlaceholder(cmd.tier),
                        isBlindReserved = true
                    )
                )
            }
        }
        val activeIdx = (current.activeSeatIndex + 1) % current.players.size
        val nextTurn = if (activeIdx == 0) current.turnNumber + 1 else current.turnNumber
        internalState = current.copy(
            players = updatedPlayers,
            bankTokens = newBank,
            deckCountsByTier = newCounts,
            sealedBlindReservesByPlayer = newSealed,
            pendingBlindReservePlayerId = null,
            pendingBlindReserveTier = null,
            activeSeatIndex = activeIdx,
            turnNumber = nextTurn,
            sequenceNumber = current.sequenceNumber + 1L,
            lastEventLogicalMs = logicalMs
        )
        return GameTransitionOutcome.Applied("blind_reserve_sealed")
    }

    private fun handleVerifyFullDeckReveal(
        context: GameSessionContext?,
        current: KahrobaMatchState,
        cmd: KahrobaCommand.VerifyFullDeckReveal,
        logicalMs: Long
    ): GameTransitionOutcome {
        if (!current.isSealedDeckMode) return GameTransitionOutcome.Rejected("NOT_IN_SEALED_DECK_MODE")
        val dealer = current.dealerPlayerId ?: return GameTransitionOutcome.Rejected("MISSING_DEALER")
        val roomId = context?.roomId ?: com.example.governance.RoomId(current.matchId)
        val commitOk = com.example.game.core.HiddenStateCommitHelper.verifyScopedCommitment(
            expectedHash = current.deckCommitmentHash,
            roomId = roomId,
            gameId = gameId,
            matchId = current.matchId,
            roundNumber = 1,
            playerId = dealer,
            payload = KahrobaDeckDealer.encodeCanonicalTierDecks(cmd.tier1Order, cmd.tier2Order, cmd.tier3Order),
            salt = cmd.salt
        )
        val orderByTier = mapOf(1 to cmd.tier1Order, 2 to cmd.tier2Order, 3 to cmd.tier3Order)
        val historyOk = commitOk && (1..3).all { tier ->
            val revealed = current.revealedDrawHistoryByTier[tier].orEmpty()
            val fullOrder = orderByTier.getValue(tier)
            revealed.size <= fullOrder.size && revealed == fullOrder.take(revealed.size)
        }
        internalState = current.copy(
            deckIntegrityVerified = historyOk,
            sequenceNumber = current.sequenceNumber + 1L,
            lastEventLogicalMs = logicalMs
        )
        return if (historyOk) {
            GameTransitionOutcome.Applied("kahroba_deck_integrity_verified")
        } else {
            GameTransitionOutcome.Rejected("CHEATING_DETECTED:KAHROBA_DECK_COMMITMENT_MISMATCH")
        }
    }

    fun reset() {
        internalState = KahrobaRulesEngine.createInitialState(
            config = config,
            participants = initialParticipants,
            matchSeed = matchSeed,
            matchId = matchId
        )
    }

    private fun resolveActorFromActionId(
        actionId: ActionId,
        context: GameSessionContext
    ): PlayerId? {
        val raw = actionId.value
        val marker = "-actor:"
        val idx = raw.lastIndexOf(marker)
        val parsed = if (idx >= 0) {
            val start = idx + marker.length
            val end = raw.indexOf('|', start).takeIf { it > start } ?: raw.length
            val candidate = raw.substring(start, end).trim()
            if (candidate.isNotEmpty()) {
                val playerId = PlayerId(candidate)
                if (playerId in context.participants && internalState.isParticipant(playerId)) playerId else null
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
                proposer in context.participants && internalState.isParticipant(proposer) -> proposer
                else -> null
            }
        }
        return parsed
    }
}
