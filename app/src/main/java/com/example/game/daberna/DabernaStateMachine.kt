package com.example.game.daberna

import com.example.game.core.GameParticipantSnapshot
import com.example.game.core.GameSessionContext
import com.example.game.core.GameSessionStateMachine
import com.example.game.core.GameTransitionOutcome
import com.example.game.core.PlayerMatchStanding
import com.example.governance.ParticipantStatus
import com.example.governance.PlayerId
import com.example.raft.model.ActionId

/**
 * ماشین وضعیت قطعی بازی «دبرنا» منطبق بر قرارداد `GameSessionStateMachine`.
 */
class DabernaStateMachine(
    private val config: DabernaRulesConfig = DabernaRulesConfig(),
    private val initialParticipants: List<GameParticipantSnapshot>,
    private val matchSeed: ByteArray,
    private val matchId: String = "daberna"
) : GameSessionStateMachine<DabernaMatchState, DabernaCommand> {

    private var internalState: DabernaMatchState = DabernaRulesEngine.createInitialState(
        config = config,
        participants = initialParticipants,
        matchSeed = matchSeed,
        matchId = matchId
    )

    override val gameId: String = DabernaConstants.GAME_ID

    override val state: DabernaMatchState
        get() = internalState

    override val isMatchFinished: Boolean
        get() = internalState.phase == DabernaPhase.MATCH_FINISHED

    override val finalStandings: List<PlayerMatchStanding>
        get() = internalState.standings

    private val appliedActionIds = LinkedHashSet<ActionId>()

    override fun applyCommand(
        context: GameSessionContext,
        actionId: ActionId,
        command: DabernaCommand
    ): GameTransitionOutcome {
        if (actionId in appliedActionIds) {
            return GameTransitionOutcome.Rejected("فرمان تکراری رد شد.")
        }
        val actor = resolveActorFromActionId(actionId, context)
            ?: return GameTransitionOutcome.Rejected("فرستنده فرمان مشخص نیست.")
        val requiresHost = command is DabernaCommand.SelectVariant ||
            command is DabernaCommand.ToggleAutoDraw ||
            command is DabernaCommand.DrawNextTile
        if (requiresHost) {
            val activeIds = internalState.participants
                .filter { it.status == ParticipantStatus.ACTIVE }
                .map { it.playerId }
            val designatedHost = context.humanHostPlayerId
            val hostId = if (designatedHost != null && designatedHost in activeIds) {
                designatedHost
            } else {
                activeIds.firstOrNull()
                    ?: internalState.participants.firstOrNull {
                        it.status != ParticipantStatus.LEFT && it.status != ParticipantStatus.KICKED
                    }?.playerId
            }
            if (hostId != null && actor != hostId) {
                return GameTransitionOutcome.Rejected("فقط میزبان مجاز به اجرای این فرمان است.")
            }
        }
        val prevSeq = internalState.sequenceNumber
        appliedActionIds.add(actionId)
        val outcome = applyCommandForActor(actor, command, sessionContext = context)
        if (outcome is GameTransitionOutcome.Rejected && internalState.sequenceNumber == prevSeq) {
            appliedActionIds.remove(actionId)
        }
        return outcome
    }

    override fun onParticipantStatusChanged(
        context: GameSessionContext,
        playerId: PlayerId,
        newStatus: ParticipantStatus
    ): GameTransitionOutcome? {
        val current = internalState
        if (current.participants.none { it.playerId == playerId }) return null
        val updatedParticipants = current.participants.map { p ->
            if (p.playerId == playerId) p.copy(status = newStatus) else p
        }
        val updatedState = current.copy(participants = updatedParticipants)
        val isPermanentLeave = newStatus == ParticipantStatus.LEFT || newStatus == ParticipantStatus.KICKED
        if (!isPermanentLeave || current.phase == DabernaPhase.MATCH_FINISHED) {
            internalState = updatedState
            return null
        }

        val remainingActiveIds = updatedParticipants
            .filter { it.status != ParticipantStatus.LEFT && it.status != ParticipantStatus.KICKED }
            .map { it.playerId }
            .toSet()
        val departedIds = updatedParticipants
            .filter { it.status == ParticipantStatus.LEFT || it.status == ParticipantStatus.KICKED }
            .map { it.playerId }
            .toSet()
        if (!current.config.partyCallerMode && initialParticipants.size >= 2 && remainingActiveIds.size < 2) {
            val eligiblePlayers = updatedState.players.filter { it.playerId in remainingActiveIds }
            val topWinner = eligiblePlayers
                .minWithOrNull(
                    compareByDescending<DabernaPlayerState> { it.score }
                        .thenBy { it.closestRemainingToDaberna() }
                        .thenBy { it.seatIndex }
                )?.playerId
            internalState = updatedState.copy(
                phase = DabernaPhase.MATCH_FINISHED,
                autoDrawEnabled = false,
                winnerPlayerId = topWinner,
                standings = DabernaRulesEngine.buildStandings(
                    players = updatedState.players,
                    winnerPlayerId = topWinner,
                    departedPlayerIds = departedIds
                ),
                lastActionEventFa = "تعداد بازیکنان فعال برای ادامه «دبرنا» کافی نیست.",
                sequenceNumber = current.sequenceNumber + 1L,
                lastEventLogicalMs = current.lastEventLogicalMs + 1L
            )
            return GameTransitionOutcome.Applied(summary = "match_finished_insufficient_players")
        }

        internalState = updatedState.copy(
            standings = DabernaRulesEngine.buildStandings(
                players = updatedState.players,
                winnerPlayerId = updatedState.winnerPlayerId,
                departedPlayerIds = departedIds
            ),
            sequenceNumber = current.sequenceNumber + 1L,
            lastEventLogicalMs = current.lastEventLogicalMs + 1L
        )
        return GameTransitionOutcome.Applied(summary = "participant_left")
    }

    override fun onEarlyTermination(context: GameSessionContext): GameTransitionOutcome {
        val current = internalState
        if (current.phase == DabernaPhase.MATCH_FINISHED) {
            return GameTransitionOutcome.Applied(summary = "already_finished")
        }
        val departedIds = current.participants
            .filter { it.status == ParticipantStatus.LEFT || it.status == ParticipantStatus.KICKED }
            .map { it.playerId }
            .toSet()
        val eligiblePlayers = current.players.filter { it.playerId !in departedIds }.ifEmpty { current.players }
        val topWinner = eligiblePlayers
            .minWithOrNull(
                compareByDescending<DabernaPlayerState> { it.score }
                    .thenBy { it.closestRemainingToDaberna() }
                    .thenBy { it.seatIndex }
            )?.playerId
        internalState = current.copy(
            phase = DabernaPhase.MATCH_FINISHED,
            winnerPlayerId = topWinner,
            standings = DabernaRulesEngine.buildStandings(current.players, topWinner, departedIds),
            lastActionEventFa = "مسابقه زودتر از موعد به پایان رسید.",
            sequenceNumber = current.sequenceNumber + 1L
        )
        return GameTransitionOutcome.Applied(summary = "early_termination")
    }

    fun applyCommandForActor(
        actorPlayerId: PlayerId,
        command: DabernaCommand,
        sessionContext: GameSessionContext? = null
    ): GameTransitionOutcome {
        val current = internalState
        val logicalMs = maxOf(current.lastEventLogicalMs + 1L, command.nowLogicalMs)
        when (command) {
            is DabernaCommand.CommitSealedPool -> return handleCommitSealedPool(current, actorPlayerId, command, logicalMs)
            is DabernaCommand.DrawRevealedTile -> return handleDrawRevealedTile(current, actorPlayerId, command, logicalMs)
            is DabernaCommand.VerifyDrawPoolReveal -> return handleVerifyDrawPoolReveal(sessionContext, current, command, logicalMs)
            else -> Unit
        }
        if (command is DabernaCommand.DrawNextTile && (current.isSealedPoolMode || sessionContext?.proposerPlayerId != null)) {
            return GameTransitionOutcome.Rejected("SEALED_POOL_DRAW_REQUIRED_ON_NETWORK")
        }
        val result = when (command) {
            is DabernaCommand.DrawNextTile ->
                DabernaRulesEngine.drawNextTile(current, logicalMs)
            is DabernaCommand.MarkCell ->
                DabernaRulesEngine.markCell(
                    state = current,
                    actorPlayerId = actorPlayerId,
                    cardIndex = command.cardIndex,
                    row = command.row,
                    col = command.col,
                    logicalMs = logicalMs
                )
            is DabernaCommand.ClaimPrize ->
                DabernaRulesEngine.claimPrize(
                    state = current,
                    actorPlayerId = actorPlayerId,
                    prizeType = command.prizeType,
                    logicalMs = logicalMs
                )
            is DabernaCommand.ToggleAutoDraw ->
                DabernaRulesEngine.toggleAutoDraw(current, command.enabled, logicalMs)
            is DabernaCommand.SelectVariant ->
                DabernaRulesEngine.selectVariant(
                    state = current,
                    variant = command.variant,
                    cardsPerPlayer = command.cardsPerPlayer,
                    daubMode = command.daubMode,
                    matchSeed = matchSeed,
                    logicalMs = logicalMs
                )
            is DabernaCommand.CommitSealedPool,
            is DabernaCommand.DrawRevealedTile,
            is DabernaCommand.VerifyDrawPoolReveal -> error("Handled above")
        }

        return when (result) {
            is DabernaRulesEngine.TransitionResult.Ok -> {
                internalState = result.newState
                GameTransitionOutcome.Applied(summary = result.eventSummaryFa)
            }
            is DabernaRulesEngine.TransitionResult.Rejected -> {
                if (result.updatedState != null) {
                    internalState = result.updatedState
                }
                GameTransitionOutcome.Rejected(reason = result.reasonFa)
            }
        }
    }

    private fun handleCommitSealedPool(
        current: DabernaMatchState,
        actor: PlayerId,
        cmd: DabernaCommand.CommitSealedPool,
        logicalMs: Long
    ): GameTransitionOutcome {
        if (current.drawnNumbers.isNotEmpty() || current.isSealedPoolMode) {
            return GameTransitionOutcome.Rejected("تعهد کیسه مهره‌ها فقط در ابتدای مسابقه مجاز است.")
        }
        if (cmd.dealerPlayerId != actor && !com.example.game.bot.BotPlayerCatalog.isBotPlayerId(actor)) {
            return GameTransitionOutcome.Rejected("ONLY_DEALER_CAN_COMMIT_DABERNA_POOL")
        }
        if (cmd.totalTiles != current.variant.maxNumber ||
            cmd.poolCommitmentHash.size != com.example.game.core.HiddenStateCommitHelper.HASH_SIZE_BYTES ||
            cmd.dealerSealedPoolEnvelope.isEmpty()
        ) {
            return GameTransitionOutcome.Rejected("INVALID_DABERNA_POOL_COMMITMENT")
        }
        internalState = current.copy(
            isSealedPoolMode = true,
            dealerPlayerId = cmd.dealerPlayerId,
            drawPool = emptyList(),
            drawPoolCommitmentHash = cmd.poolCommitmentHash.copyOf(),
            dealerSealedPoolEnvelope = cmd.dealerSealedPoolEnvelope.copyOf(),
            remainingSealedCount = cmd.totalTiles,
            poolIntegrityVerified = null,
            sequenceNumber = current.sequenceNumber + 1L,
            lastEventLogicalMs = logicalMs,
            lastActionEventFa = "کیسه مهره‌های دبرنا با تعهد SHA-256 و رمزنگاری HPKE قفل شد."
        )
        return GameTransitionOutcome.Applied("daberna_sealed_pool_committed")
    }

    private fun handleDrawRevealedTile(
        current: DabernaMatchState,
        actor: PlayerId,
        cmd: DabernaCommand.DrawRevealedTile,
        logicalMs: Long
    ): GameTransitionOutcome {
        if (!current.isSealedPoolMode) return GameTransitionOutcome.Rejected("NOT_IN_SEALED_POOL_MODE")
        if (current.phase == DabernaPhase.MATCH_FINISHED) return GameTransitionOutcome.Rejected("مسابقه به پایان رسیده است.")
        if (actor != current.dealerPlayerId && !com.example.game.bot.BotPlayerCatalog.isBotPlayerId(actor)) {
            return GameTransitionOutcome.Rejected("ONLY_DEALER_CAN_DRAW_REVEALED_TILE")
        }
        if (cmd.drawIndex != current.drawnNumbers.size) {
            return GameTransitionOutcome.Rejected("DRAW_INDEX_MISMATCH")
        }
        if (cmd.tileNumber !in 1..current.variant.maxNumber || cmd.tileNumber in current.drawnNumbers) {
            return GameTransitionOutcome.Rejected("INVALID_OR_DUPLICATE_TILE")
        }
        val singlePoolState = current.copy(drawPool = listOf(cmd.tileNumber))
        val res = DabernaRulesEngine.drawNextTile(singlePoolState, logicalMs)
        return when (res) {
            is DabernaRulesEngine.TransitionResult.Ok -> {
                internalState = res.newState.copy(
                    drawPool = emptyList(),
                    remainingSealedCount = (current.remainingSealedCount - 1).coerceAtLeast(0)
                )
                GameTransitionOutcome.Applied(res.eventSummaryFa)
            }
            is DabernaRulesEngine.TransitionResult.Rejected -> GameTransitionOutcome.Rejected(res.reasonFa)
        }
    }

    private fun handleVerifyDrawPoolReveal(
        context: GameSessionContext?,
        current: DabernaMatchState,
        cmd: DabernaCommand.VerifyDrawPoolReveal,
        logicalMs: Long
    ): GameTransitionOutcome {
        if (!current.isSealedPoolMode) return GameTransitionOutcome.Rejected("NOT_IN_SEALED_POOL_MODE")
        val dealer = current.dealerPlayerId ?: return GameTransitionOutcome.Rejected("MISSING_DEALER")
        val roomId = context?.roomId ?: com.example.governance.RoomId(current.matchId)
        val commitOk = com.example.game.core.HiddenStateCommitHelper.verifyScopedCommitment(
            expectedHash = current.drawPoolCommitmentHash,
            roomId = roomId,
            gameId = gameId,
            matchId = current.matchId,
            roundNumber = 1,
            playerId = dealer,
            payload = DabernaDeckDealer.encodeCanonicalDrawOrder(cmd.fullDrawOrder),
            salt = cmd.salt
        )
        val validPermutation = cmd.fullDrawOrder.size == current.variant.maxNumber &&
            cmd.fullDrawOrder.toSet() == (1..current.variant.maxNumber).toSet()
        val prefixOk = current.drawnNumbers.size <= cmd.fullDrawOrder.size &&
            cmd.fullDrawOrder.take(current.drawnNumbers.size) == current.drawnNumbers
        val verified = commitOk && validPermutation && prefixOk
        internalState = current.copy(
            poolIntegrityVerified = verified,
            cheatingDetected = !verified,
            sequenceNumber = current.sequenceNumber + 1L,
            lastEventLogicalMs = logicalMs
        )
        return if (verified) {
            GameTransitionOutcome.Applied("daberna_pool_integrity_verified")
        } else {
            GameTransitionOutcome.Rejected("CHEATING_DETECTED:DABERNA_POOL_COMMITMENT_MISMATCH")
        }
    }

    fun reset() {
        appliedActionIds.clear()
        internalState = DabernaRulesEngine.createInitialState(
            config = config,
            participants = initialParticipants,
            matchSeed = matchSeed,
            matchId = matchId
        )
    }

    fun toDeterministicSnapshotString(): String = buildString {
        val st = internalState
        append("daberna|v=${st.variant.wireCode}")
        append("|p=${st.phase.name}")
        append("|seq=${st.sequenceNumber}")
        append("|drawn=${st.drawnNumbers.joinToString(",")}")
        append("|prizes=${st.prizes.entries.sortedBy { it.key.ordinal }.joinToString(",") { "${it.key.wireCode}:${it.value.winnerPlayerId.value}" }}")
        append("|scores=${st.players.joinToString(",") { "${it.playerId.value}=${it.score}" }}")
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
                val pid = PlayerId(candidate)
                if (pid in context.participants || internalState.participants.any { it.playerId == pid }) pid else null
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
                proposer in context.participants || internalState.participants.any { it.playerId == proposer } -> proposer
                else -> null
            }
        }
        return parsed
    }
}
