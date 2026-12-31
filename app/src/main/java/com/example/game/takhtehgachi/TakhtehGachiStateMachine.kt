package com.example.game.takhtehgachi

import com.example.game.core.FuzzyMatchResult
import com.example.game.core.GameParticipantSnapshot
import com.example.game.core.GameSessionContext
import com.example.game.core.GameSessionStateMachine
import com.example.game.core.GameTransitionOutcome
import com.example.game.core.PersianFuzzyMatcher
import com.example.game.core.PlayerMatchStanding
import com.example.game.esmfamil.PersianWordNormalizer
import com.example.governance.ParticipantStatus
import com.example.governance.PlayerId
import com.example.raft.model.ActionId
import java.util.UUID

/**
 * ماشین وضعیت خالص و قطعی بازی #۲۶: «تخته گچی» (`takhteh_gachi` / `JBTG`).
 */
class TakhtehGachiStateMachine(
    val config: TakhtehGachiConfig,
    initialParticipants: List<GameParticipantSnapshot>,
    matchSeed: ByteArray
) : GameSessionStateMachine<TakhtehGachiState, TakhtehGachiCommand> {

    override val gameId: String = TakhtehGachiConstants.GAME_ID

    private val orderedSeats: List<PlayerId> = initialParticipants
        .sortedBy { it.joinOrder }
        .map { it.playerId }

    private val initialTeamMap: Map<PlayerId, Int> = if (config.mode.isTeamMode) {
        orderedSeats.mapIndexed { idx, pid -> pid to (idx % 2) }.toMap()
    } else {
        emptyMap()
    }

    private var localWordChoices: List<TakhtehGachiWord> = emptyList()

    private var _state: TakhtehGachiState = TakhtehGachiState(
        matchId = "tg-" + UUID.nameUUIDFromBytes(matchSeed).toString().take(12),
        config = config,
        phase = TakhtehGachiPhase.WORD_CHOICES_PENDING,
        isSealedMode = false,
        seatOrder = orderedSeats,
        displayNames = initialParticipants.associate { it.playerId to it.displayName },
        teamByPlayer = initialTeamMap,
        totalTurnsPlanned = (orderedSeats.size * config.turnsPerPlayer).coerceAtLeast(1),
        turnNumber = 1,
        drawerPlayerId = orderedSeats.firstOrNull() ?: PlayerId("unknown"),
        dealerPlayerId = null,
        swapCount = 0,
        usedWordIds = emptySet(),
        wordChoices = emptyList(),
        sealedChoicesForDrawer = ByteArray(0),
        selectedChoiceIndex = null,
        activeDifficulty = null,
        activeCategory = null,
        sealedActiveWordForDrawer = ByteArray(0),
        activeWordCommitmentHash = ByteArray(0),
        activeWordLengthChars = 0,
        activeWordSpaceIndices = emptyList(),
        activeWordWordCount = 0,
        revealedHintIndices = emptyMap(),
        earlyHintApplied = false,
        hint30sApplied = false,
        activeWordPlaintextLocalOnly = "",
        activeWordSynonymsLocalOnly = emptyList(),
        turnSelectionStartedLogicalMs = 0L,
        drawStartedLogicalMs = 0L,
        drawDurationEffectiveMs = config.drawDurationMs,
        stealStartedLogicalMs = 0L,
        stealTeamIndex = null,
        stealGuessUsed = false,
        drawerDisconnectedAtLogicalMs = null,
        disconnectedPauseAccumMs = 0L,
        scoresByPlayer = orderedSeats.associateWith { 0 },
        teamScores = if (config.mode.isTeamMode) mapOf(0 to 0, 1 to 0) else emptyMap(),
        correctGuessersInOrder = emptyList(),
        cheatVotesByPlayer = emptySet(),
        strokes = emptyList(),
        strokeBytesThisTurn = 0,
        nextStrokeSeq = 1,
        clearBoardSeq = 0,
        feedEvents = emptyList(),
        nextFeedSeq = 1,
        lastTurnResult = null,
        drawPointsEarnedByPlayer = orderedSeats.associateWith { 0 },
        correctGuessesCountByPlayer = orderedSeats.associateWith { 0 },
        fastestGuessMsByPlayer = emptyMap(),
        dealerUnavailable = false,
        lastEventLogicalMs = 0L,
        disconnectedPlayers = emptySet(),
        winners = emptyList(),
        winningTeamIndex = null
    )

    override val state: TakhtehGachiState get() = _state

    override val isMatchFinished: Boolean get() = _state.phase == TakhtehGachiPhase.MATCH_FINISHED

    override val finalStandings: List<PlayerMatchStanding>
        get() {
            val ordered = _state.scoresByPlayer.entries
                .sortedWith(compareByDescending<Map.Entry<PlayerId, Int>> { it.value }.thenBy { it.key.value })
            val result = ArrayList<PlayerMatchStanding>(ordered.size)
            var currentRank = 1
            ordered.forEachIndexed { idx, entry ->
                if (idx > 0 && entry.value < ordered[idx - 1].value) {
                    currentRank = idx + 1
                }
                result += PlayerMatchStanding(entry.key, entry.value, currentRank)
            }
            return result
        }

    fun currentLocalChoices(): List<TakhtehGachiWord> = localWordChoices

    override fun applyCommand(
        context: GameSessionContext,
        actionId: ActionId,
        command: TakhtehGachiCommand
    ): GameTransitionOutcome {
        val st = _state
        if (st.phase == TakhtehGachiPhase.MATCH_FINISHED) {
            return GameTransitionOutcome.Rejected("Match already finished")
        }
        val logicalNow = maxOf(
            st.lastEventLogicalMs,
            context.consensusLogicalMs,
            when (command) {
                is TakhtehGachiCommand.CommitWordChoices -> command.nowLogicalMs
                is TakhtehGachiCommand.CommitLocalWordChoices -> command.nowLogicalMs
                is TakhtehGachiCommand.SelectWord -> command.nowLogicalMs
                is TakhtehGachiCommand.SwapWord -> command.nowLogicalMs
                is TakhtehGachiCommand.CommitStrokeBatch -> command.nowLogicalMs
                is TakhtehGachiCommand.UndoStroke -> command.nowLogicalMs
                is TakhtehGachiCommand.ClearBoard -> command.nowLogicalMs
                is TakhtehGachiCommand.SubmitGuess -> command.nowLogicalMs
                is TakhtehGachiCommand.RecordGuessOutcome -> command.nowLogicalMs
                is TakhtehGachiCommand.RevealHintLetter -> command.nowLogicalMs
                is TakhtehGachiCommand.TeamStealGuess -> command.nowLogicalMs
                is TakhtehGachiCommand.CastCheatVote -> command.nowLogicalMs
                is TakhtehGachiCommand.MarkTeamResult -> command.nowLogicalMs
                is TakhtehGachiCommand.TimeoutPhase -> command.nowLogicalMs
                is TakhtehGachiCommand.AdvanceTurn -> command.nowLogicalMs
                is TakhtehGachiCommand.DisconnectHandoff -> command.nowLogicalMs
                is TakhtehGachiCommand.CancelDealerUnavailable -> command.nowLogicalMs
            }
        )

        return when (command) {
            is TakhtehGachiCommand.CommitWordChoices -> handleCommitWordChoices(context, command, logicalNow)
            is TakhtehGachiCommand.CommitLocalWordChoices -> handleCommitLocalWordChoices(command, logicalNow)
            is TakhtehGachiCommand.SelectWord -> handleSelectWord(context, command, logicalNow)
            is TakhtehGachiCommand.SwapWord -> handleSwapWord(context, command, logicalNow)
            is TakhtehGachiCommand.CommitStrokeBatch -> handleCommitStrokeBatch(context, command, logicalNow)
            is TakhtehGachiCommand.UndoStroke -> handleUndoStroke(context, command, logicalNow)
            is TakhtehGachiCommand.ClearBoard -> handleClearBoard(context, command, logicalNow)
            is TakhtehGachiCommand.SubmitGuess -> handleSubmitGuess(context, command, logicalNow)
            is TakhtehGachiCommand.RecordGuessOutcome -> handleRecordGuessOutcome(context, command, logicalNow)
            is TakhtehGachiCommand.RevealHintLetter -> handleRevealHint(command, logicalNow)
            is TakhtehGachiCommand.TeamStealGuess -> handleTeamStealGuess(context, command, logicalNow)
            is TakhtehGachiCommand.CastCheatVote -> handleCastCheatVote(context, command, logicalNow)
            is TakhtehGachiCommand.MarkTeamResult -> handleMarkTeamResult(context, command, logicalNow)
            is TakhtehGachiCommand.TimeoutPhase -> handleTimeoutPhase(command, logicalNow)
            is TakhtehGachiCommand.AdvanceTurn -> handleAdvanceTurn(command, logicalNow)
            is TakhtehGachiCommand.DisconnectHandoff -> handleDisconnectHandoff(command, logicalNow)
            is TakhtehGachiCommand.CancelDealerUnavailable -> handleCancelDealerUnavailable(command, logicalNow)
        }
    }

    private fun handleCommitWordChoices(
        context: GameSessionContext,
        cmd: TakhtehGachiCommand.CommitWordChoices,
        nowMs: Long
    ): GameTransitionOutcome {
        val st = _state
        if (st.phase != TakhtehGachiPhase.WORD_CHOICES_PENDING) {
            return GameTransitionOutcome.Rejected("Not awaiting word choices")
        }
        if (cmd.turnNumber != st.turnNumber) {
            return GameTransitionOutcome.Rejected("Stale turnNumber")
        }
        if (context.proposerPlayerId != null && context.proposerPlayerId != cmd.dealerPlayerId) {
            return GameTransitionOutcome.Rejected("Dealer spoof rejected")
        }
        if (cmd.summaries.size != TakhtehGachiConstants.WORD_CHOICE_COUNT || cmd.sealedChoicesForDrawer.isEmpty()) {
            return GameTransitionOutcome.Rejected("Invalid sealed choice bundle")
        }
        localWordChoices = emptyList()
        _state = st.copy(
            phase = TakhtehGachiPhase.WORD_SELECTION,
            isSealedMode = true,
            dealerPlayerId = cmd.dealerPlayerId,
            wordChoices = cmd.summaries,
            sealedChoicesForDrawer = cmd.sealedChoicesForDrawer,
            turnSelectionStartedLogicalMs = nowMs,
            lastEventLogicalMs = nowMs
        )
        return GameTransitionOutcome.Applied("Committed 3 HPKE-sealed word choices for turn ${st.turnNumber}")
    }

    private fun handleCommitLocalWordChoices(
        cmd: TakhtehGachiCommand.CommitLocalWordChoices,
        nowMs: Long
    ): GameTransitionOutcome {
        val st = _state
        if (st.phase != TakhtehGachiPhase.WORD_CHOICES_PENDING || cmd.turnNumber != st.turnNumber) {
            return GameTransitionOutcome.Rejected("Not awaiting local word choices")
        }
        if (cmd.choices.size != TakhtehGachiConstants.WORD_CHOICE_COUNT) {
            return GameTransitionOutcome.Rejected("Exactly 3 choices required")
        }
        localWordChoices = cmd.choices
        val summaries = cmd.choices.mapIndexed { idx, w ->
            TakhtehGachiWordChoiceSummary(
                choiceIndex = idx,
                difficulty = w.difficulty,
                category = w.category,
                commitmentHash = ByteArray(0)
            )
        }
        _state = st.copy(
            phase = TakhtehGachiPhase.WORD_SELECTION,
            isSealedMode = false,
            dealerPlayerId = null,
            wordChoices = summaries,
            sealedChoicesForDrawer = ByteArray(0),
            turnSelectionStartedLogicalMs = nowMs,
            lastEventLogicalMs = nowMs
        )
        return GameTransitionOutcome.Applied("Committed 3 local word choices")
    }

    private fun handleSelectWord(
        context: GameSessionContext,
        cmd: TakhtehGachiCommand.SelectWord,
        nowMs: Long
    ): GameTransitionOutcome {
        val st = _state
        if (st.phase != TakhtehGachiPhase.WORD_SELECTION || cmd.turnNumber != st.turnNumber) {
            return GameTransitionOutcome.Rejected("Not in word selection phase")
        }
        if (cmd.drawerPlayerId != st.drawerPlayerId) {
            return GameTransitionOutcome.Rejected("Only active drawer may select word")
        }
        if (context.proposerPlayerId != null &&
            context.proposerPlayerId != st.drawerPlayerId &&
            context.proposerPlayerId != st.dealerPlayerId
        ) {
            return GameTransitionOutcome.Rejected("Unauthorized word selection")
        }
        if (cmd.choiceIndex !in 0 until TakhtehGachiConstants.WORD_CHOICE_COUNT) {
            return GameTransitionOutcome.Rejected("Choice index out of bounds")
        }

        val chosenLocal = if (!st.isSealedMode) localWordChoices.getOrNull(cmd.choiceIndex) else null
        val (normLen, spaces, words) = if (chosenLocal != null) {
            TakhtehGachiWordSealer.computeMaskMetadata(chosenLocal.textFa)
        } else {
            Triple(cmd.normalizedLength.coerceAtLeast(1), cmd.spaceIndices, cmd.wordCount.coerceAtLeast(1))
        }
        val drawerName = st.displayNames[st.drawerPlayerId] ?: "نقاش"
        val used = if (chosenLocal != null) st.usedWordIds + chosenLocal.id else st.usedWordIds

        _state = st.copy(
            phase = TakhtehGachiPhase.DRAWING,
            selectedChoiceIndex = cmd.choiceIndex,
            activeDifficulty = chosenLocal?.difficulty ?: cmd.difficulty,
            activeCategory = chosenLocal?.category ?: cmd.category,
            sealedActiveWordForDrawer = cmd.sealedActiveWordForDrawer,
            activeWordCommitmentHash = cmd.activeWordCommitmentHash,
            activeWordLengthChars = normLen,
            activeWordSpaceIndices = spaces,
            activeWordWordCount = words,
            activeWordPlaintextLocalOnly = chosenLocal?.textFa ?: "",
            activeWordSynonymsLocalOnly = chosenLocal?.synonymsFa ?: emptyList(),
            usedWordIds = used,
            drawStartedLogicalMs = nowMs,
            drawDurationEffectiveMs = st.config.drawDurationMs,
            revealedHintIndices = emptyMap(),
            earlyHintApplied = false,
            hint30sApplied = false,
            strokes = emptyList(),
            strokeBytesThisTurn = 0,
            correctGuessersInOrder = emptyList(),
            cheatVotesByPlayer = emptySet(),
            stealTeamIndex = null,
            stealGuessUsed = false,
            lastEventLogicalMs = nowMs
        ).appendFeed(
            "$drawerName در حال کشیدن یک واژه ${(chosenLocal?.difficulty ?: cmd.difficulty).titleFa} است!",
            TakhtehGachiFeedEvent.Kind.INFO
        )
        return GameTransitionOutcome.Applied("Drawer selected word choice ${cmd.choiceIndex}")
    }

    private fun handleSwapWord(
        context: GameSessionContext,
        cmd: TakhtehGachiCommand.SwapWord,
        nowMs: Long
    ): GameTransitionOutcome {
        val st = _state
        if (st.phase != TakhtehGachiPhase.DRAWING || cmd.turnNumber != st.turnNumber) {
            return GameTransitionOutcome.Rejected("Word swap only allowed while drawing")
        }
        if (st.swapCount >= TakhtehGachiConstants.MAX_SWAPS_PER_TURN) {
            return GameTransitionOutcome.Rejected("Word swap already used this turn")
        }
        if (cmd.requesterPlayerId != st.drawerPlayerId && cmd.requesterPlayerId != st.dealerPlayerId) {
            return GameTransitionOutcome.Rejected("Only active drawer may swap word")
        }
        if (context.proposerPlayerId != null &&
            context.proposerPlayerId != st.drawerPlayerId &&
            context.proposerPlayerId != st.dealerPlayerId
        ) {
            return GameTransitionOutcome.Rejected("Unauthorized swap requester")
        }

        val replacement = cmd.localReplacementWord
        val (normLen, spaces, words) = if (replacement != null && !st.isSealedMode) {
            TakhtehGachiWordSealer.computeMaskMetadata(replacement.textFa)
        } else {
            Triple(cmd.newNormalizedLength.coerceAtLeast(1), cmd.newSpaceIndices, cmd.newWordCount.coerceAtLeast(1))
        }
        val penalizedDuration = (st.drawDurationEffectiveMs - TakhtehGachiConstants.WORD_SWAP_PENALTY_MS)
            .coerceAtLeast(15_000L)
        val used = if (replacement != null) st.usedWordIds + replacement.id else st.usedWordIds

        _state = st.copy(
            swapCount = st.swapCount + 1,
            activeDifficulty = replacement?.difficulty ?: cmd.newDifficulty,
            activeCategory = replacement?.category ?: cmd.newCategory,
            sealedActiveWordForDrawer = cmd.newSealedActiveWordForDrawer,
            activeWordCommitmentHash = cmd.newWordCommitmentHash,
            activeWordLengthChars = normLen,
            activeWordSpaceIndices = spaces,
            activeWordWordCount = words,
            activeWordPlaintextLocalOnly = if (!st.isSealedMode) (replacement?.textFa ?: "") else "",
            activeWordSynonymsLocalOnly = if (!st.isSealedMode) (replacement?.synonymsFa ?: emptyList()) else emptyList(),
            usedWordIds = used,
            drawDurationEffectiveMs = penalizedDuration,
            revealedHintIndices = emptyMap(),
            earlyHintApplied = false,
            hint30sApplied = false,
            strokes = emptyList(),
            strokeBytesThisTurn = 0,
            clearBoardSeq = st.clearBoardSeq + 1,
            lastEventLogicalMs = nowMs
        ).appendFeed(
            "نقاش واژه را تعویض کرد! (۱۰ ثانیه جریمه زمان)",
            TakhtehGachiFeedEvent.Kind.SWAP_PENALTY
        )
        return GameTransitionOutcome.Applied("Swapped word with -10s penalty")
    }

    private fun handleCommitStrokeBatch(
        context: GameSessionContext,
        cmd: TakhtehGachiCommand.CommitStrokeBatch,
        nowMs: Long
    ): GameTransitionOutcome {
        val st = _state
        if (st.phase != TakhtehGachiPhase.DRAWING || cmd.turnNumber != st.turnNumber) {
            return GameTransitionOutcome.Rejected("Strokes only accepted during DRAWING")
        }
        if (cmd.drawerPlayerId != st.drawerPlayerId) {
            return GameTransitionOutcome.Rejected("Only active drawer may commit strokes")
        }
        if (context.proposerPlayerId != null && context.proposerPlayerId != st.drawerPlayerId) {
            return GameTransitionOutcome.Rejected("Stroke proposer mismatch")
        }
        if (cmd.strokes.isEmpty()) {
            return GameTransitionOutcome.Rejected("Empty stroke batch")
        }
        if (st.strokes.size + cmd.strokes.size > TakhtehGachiStrokeCodec.MAX_TURN_STROKES) {
            return GameTransitionOutcome.Rejected("Turn stroke limit (${TakhtehGachiStrokeCodec.MAX_TURN_STROKES}) reached")
        }
        val addedBytes = TakhtehGachiStrokeCodec.encodedByteSize(cmd.strokes)
        if (st.strokeBytesThisTurn + addedBytes > TakhtehGachiStrokeCodec.MAX_TURN_BYTES) {
            return GameTransitionOutcome.Rejected("Turn stroke byte cap (8 KiB) exceeded")
        }

        var seq = st.nextStrokeSeq
        val normalized = cmd.strokes.map { raw ->
            ChalkStroke(
                strokeSeq = if (raw.strokeSeq > 0) raw.strokeSeq else seq++,
                colorIndex = raw.colorIndex.coerceIn(0, TakhtehGachiStrokeCodec.MAX_COLOR_INDEX),
                widthIndex = raw.widthIndex.coerceIn(0, TakhtehGachiStrokeCodec.MAX_WIDTH_INDEX),
                isEraser = raw.isEraser,
                points = raw.points.take(TakhtehGachiStrokeCodec.MAX_POINTS_PER_STROKE)
                    .map(TakhtehGachiStrokeCodec::clampNormalized)
            ).also { assigned ->
                if (assigned.strokeSeq >= seq) seq = assigned.strokeSeq + 1
            }
        }
        val updated = st.strokes + normalized
        _state = st.copy(
            strokes = updated,
            strokeBytesThisTurn = st.strokeBytesThisTurn + addedBytes,
            nextStrokeSeq = seq,
            lastEventLogicalMs = nowMs
        )
        return GameTransitionOutcome.Applied("Committed ${normalized.size} chalk strokes ($addedBytes B)")
    }

    private fun handleUndoStroke(
        context: GameSessionContext,
        cmd: TakhtehGachiCommand.UndoStroke,
        nowMs: Long
    ): GameTransitionOutcome {
        val st = _state
        if (st.phase != TakhtehGachiPhase.DRAWING || cmd.turnNumber != st.turnNumber) {
            return GameTransitionOutcome.Rejected("Undo only allowed while drawing")
        }
        if (cmd.drawerPlayerId != st.drawerPlayerId) {
            return GameTransitionOutcome.Rejected("Only drawer may undo")
        }
        if (context.proposerPlayerId != null && context.proposerPlayerId != st.drawerPlayerId) {
            return GameTransitionOutcome.Rejected("Undo proposer mismatch")
        }
        if (st.strokes.isEmpty()) {
            return GameTransitionOutcome.Rejected("Nothing to undo")
        }
        val targetIdx = if (cmd.expectedStrokeSeq > 0) {
            st.strokes.indexOfLast { it.strokeSeq == cmd.expectedStrokeSeq }
        } else {
            st.strokes.lastIndex
        }
        if (targetIdx < 0) return GameTransitionOutcome.Rejected("Stroke sequence not found")
        val updated = st.strokes.toMutableList().apply { removeAt(targetIdx) }
        val newBytes = TakhtehGachiStrokeCodec.encodedByteSize(updated)
        _state = st.copy(
            strokes = updated,
            strokeBytesThisTurn = newBytes,
            lastEventLogicalMs = nowMs
        )
        return GameTransitionOutcome.Applied("Undid chalk stroke")
    }

    private fun handleClearBoard(
        context: GameSessionContext,
        cmd: TakhtehGachiCommand.ClearBoard,
        nowMs: Long
    ): GameTransitionOutcome {
        val st = _state
        if (st.phase != TakhtehGachiPhase.DRAWING || cmd.turnNumber != st.turnNumber) {
            return GameTransitionOutcome.Rejected("Clear only allowed while drawing")
        }
        if (cmd.drawerPlayerId != st.drawerPlayerId) {
            return GameTransitionOutcome.Rejected("Only drawer may clear board")
        }
        if (context.proposerPlayerId != null && context.proposerPlayerId != st.drawerPlayerId) {
            return GameTransitionOutcome.Rejected("Clear proposer mismatch")
        }
        _state = st.copy(
            strokes = emptyList(),
            strokeBytesThisTurn = 0,
            clearBoardSeq = st.clearBoardSeq + 1,
            lastEventLogicalMs = nowMs
        )
        return GameTransitionOutcome.Applied("Cleared chalkboard")
    }

    private fun handleSubmitGuess(
        context: GameSessionContext,
        cmd: TakhtehGachiCommand.SubmitGuess,
        nowMs: Long
    ): GameTransitionOutcome {
        val st = _state
        if (st.phase != TakhtehGachiPhase.DRAWING || cmd.turnNumber != st.turnNumber) {
            return GameTransitionOutcome.Rejected("Guesses only accepted during DRAWING")
        }
        if (cmd.guesserPlayerId == st.drawerPlayerId) {
            return GameTransitionOutcome.Rejected("Drawer cannot guess")
        }
        if (context.proposerPlayerId != null && context.proposerPlayerId != cmd.guesserPlayerId) {
            return GameTransitionOutcome.Rejected("Guess proposer mismatch")
        }
        if (cmd.guesserPlayerId in st.correctGuessersInOrder) {
            return GameTransitionOutcome.Rejected("Player already guessed correctly")
        }
        val clean = PersianWordNormalizer.normalize(cmd.guessText)
        if (clean.isEmpty()) {
            return GameTransitionOutcome.Rejected("Blank guess")
        }
        if (st.isSealedMode) {
            // در حالت مهروموم‌شده، متن خام حدس هرگز وارد فید عمومی نمی‌شود (بررسی از طریق پخش‌کننده و RecordGuessOutcome).
            return GameTransitionOutcome.Rejected("Sealed mode requires dealer verification via RecordGuessOutcome")
        }

        val outcome = when (
            PersianFuzzyMatcher.match(
                guessRaw = cmd.guessText,
                targetRaw = st.activeWordPlaintextLocalOnly,
                synonymsRaw = st.activeWordSynonymsLocalOnly
            )
        ) {
            FuzzyMatchResult.EXACT -> TakhtehGachiGuessOutcome.CORRECT
            FuzzyMatchResult.CLOSE -> TakhtehGachiGuessOutcome.CLOSE_PRIVATE
            FuzzyMatchResult.NONE -> TakhtehGachiGuessOutcome.WRONG
        }
        return applyGuessOutcomeInternal(
            guesserId = cmd.guesserPlayerId,
            outcome = outcome,
            publicWrongLabel = if (outcome == TakhtehGachiGuessOutcome.WRONG) cmd.guessText.trim() else "",
            nowMs = nowMs
        )
    }

    private fun handleRecordGuessOutcome(
        context: GameSessionContext,
        cmd: TakhtehGachiCommand.RecordGuessOutcome,
        nowMs: Long
    ): GameTransitionOutcome {
        val st = _state
        if (st.phase != TakhtehGachiPhase.DRAWING || cmd.turnNumber != st.turnNumber) {
            return GameTransitionOutcome.Rejected("Guesses only accepted during DRAWING")
        }
        if (st.isSealedMode && st.dealerPlayerId != null && cmd.dealerPlayerId != st.dealerPlayerId) {
            return GameTransitionOutcome.Rejected("Only dealer may commit guess outcome")
        }
        if (context.proposerPlayerId != null && context.proposerPlayerId != cmd.dealerPlayerId) {
            return GameTransitionOutcome.Rejected("Dealer proposer mismatch")
        }
        if (cmd.guesserPlayerId == st.drawerPlayerId || cmd.guesserPlayerId in st.correctGuessersInOrder) {
            return GameTransitionOutcome.Rejected("Invalid guesser")
        }
        return applyGuessOutcomeInternal(
            guesserId = cmd.guesserPlayerId,
            outcome = cmd.outcome,
            publicWrongLabel = if (cmd.outcome == TakhtehGachiGuessOutcome.WRONG) cmd.publicWrongGuessLabel else "",
            nowMs = nowMs
        )
    }

    private fun applyGuessOutcomeInternal(
        guesserId: PlayerId,
        outcome: TakhtehGachiGuessOutcome,
        publicWrongLabel: String,
        nowMs: Long
    ): GameTransitionOutcome {
        val st = _state
        val name = st.displayNames[guesserId] ?: "بازیکن"
        return when (outcome) {
            TakhtehGachiGuessOutcome.WRONG -> {
                val safeLabel = publicWrongLabel.trim().take(36)
                val updated = if (safeLabel.isNotEmpty()) {
                    st.appendFeed("$name: «$safeLabel»", TakhtehGachiFeedEvent.Kind.WRONG_GUESS_PUBLIC)
                } else {
                    st
                }
                _state = updated.copy(lastEventLogicalMs = nowMs)
                GameTransitionOutcome.Applied("Wrong guess recorded")
            }

            TakhtehGachiGuessOutcome.CLOSE_PRIVATE -> {
                // ضد نشت قطعی: هرگز در فید عمومی ثبت نمی‌شود! فقط رویداد خصوصی برای حدس‌زننده نمایش داده می‌شود.
                _state = st.copy(lastEventLogicalMs = nowMs)
                GameTransitionOutcome.Applied("CLOSE_PRIVATE:$guesserId")
            }

            TakhtehGachiGuessOutcome.CORRECT -> {
                val newOrder = st.correctGuessersInOrder + guesserId
                val elapsedMs = (nowMs - st.drawStartedLogicalMs - st.disconnectedPauseAccumMs).coerceAtLeast(100L)
                val prevFastest = st.fastestGuessMsByPlayer[guesserId]
                val updatedFastest = if (prevFastest == null || elapsedMs < prevFastest) {
                    st.fastestGuessMsByPlayer + (guesserId to elapsedMs)
                } else {
                    st.fastestGuessMsByPlayer
                }
                val updatedCorrectCount = st.correctGuessesCountByPlayer.toMutableMap().apply {
                    put(guesserId, (get(guesserId) ?: 0) + 1)
                }

                if (st.config.mode.isTeamMode) {
                    // در حالت تیمی، اولین حدس درست تیم نوبت امتیاز واژه را ثبت و دور را می‌بندد.
                    val teamIdx = st.teamByPlayer[st.drawerPlayerId] ?: 0
                    val pts = (st.activeDifficulty ?: TakhtehGachiDifficulty.MEDIUM).teamPoints
                    val newTeamScores = st.teamScores.toMutableMap().apply {
                        put(teamIdx, (get(teamIdx) ?: 0) + pts)
                    }
                    val playerDeltas = LinkedHashMap<PlayerId, Int>()
                    st.seatOrder.filter { st.teamByPlayer[it] == teamIdx }.forEach { playerDeltas[it] = pts }
                    val newPlayerScores = st.scoresByPlayer.toMutableMap().apply {
                        playerDeltas.forEach { (p, d) -> put(p, (get(p) ?: 0) + d) }
                    }
                    val newDrawPts = st.drawPointsEarnedByPlayer.toMutableMap().apply {
                        put(st.drawerPlayerId, (get(st.drawerPlayerId) ?: 0) + pts)
                    }
                    _state = st.copy(
                        phase = TakhtehGachiPhase.TURN_RESULTS,
                        scoresByPlayer = newPlayerScores,
                        teamScores = newTeamScores,
                        correctGuessersInOrder = newOrder,
                        correctGuessesCountByPlayer = updatedCorrectCount,
                        fastestGuessMsByPlayer = updatedFastest,
                        drawPointsEarnedByPlayer = newDrawPts,
                        lastTurnResult = TakhtehGachiTurnResult(
                            turnNumber = st.turnNumber,
                            drawerPlayerId = st.drawerPlayerId,
                            drawerTeamIndex = teamIdx,
                            revealedWordFa = st.activeWordPlaintextLocalOnly,
                            difficulty = st.activeDifficulty ?: TakhtehGachiDifficulty.MEDIUM,
                            endReason = TakhtehGachiTurnEndReason.TEAM_GUESSED,
                            pointsDeltaByPlayer = playerDeltas,
                            teamPointsDelta = mapOf(teamIdx to pts),
                            correctGuessersInOrder = newOrder,
                            stealingTeamIndex = null
                        ),
                        lastEventLogicalMs = nowMs
                    ).appendFeed(
                        "$name درست حدس زد! (+$pts امتیاز برای ${TakhtehGachiTeam.fromIndex(teamIdx).titleFa})",
                        TakhtehGachiFeedEvent.Kind.CORRECT_ANNOUNCEMENT
                    )
                    GameTransitionOutcome.Applied("Team guessed correctly (+$pts)")
                } else {
                    // حالت انفرادی تایپی: ۱۰ / ۸ / ۶ / ۵ به ترتیب حدس + ۲ امتیاز برای نقاش به‌ازای هر حدس درست
                    val finishIdx = newOrder.lastIndex
                    val ptsTable = TakhtehGachiConstants.INDIVIDUAL_FINISH_POINTS
                    val guesserPts = ptsTable[finishIdx.coerceAtMost(ptsTable.lastIndex)]
                    val drawerBonus = TakhtehGachiConstants.INDIVIDUAL_DRAWER_BONUS_PER_CORRECT
                    val newScores = st.scoresByPlayer.toMutableMap().apply {
                        put(guesserId, (get(guesserId) ?: 0) + guesserPts)
                        put(st.drawerPlayerId, (get(st.drawerPlayerId) ?: 0) + drawerBonus)
                    }
                    val newDrawPts = st.drawPointsEarnedByPlayer.toMutableMap().apply {
                        put(st.drawerPlayerId, (get(st.drawerPlayerId) ?: 0) + drawerBonus)
                    }
                    val updatedState = st.copy(
                        scoresByPlayer = newScores,
                        correctGuessersInOrder = newOrder,
                        correctGuessesCountByPlayer = updatedCorrectCount,
                        fastestGuessMsByPlayer = updatedFastest,
                        drawPointsEarnedByPlayer = newDrawPts,
                        lastEventLogicalMs = nowMs
                    ).appendFeed(
                        "$name درست حدس زد!",
                        TakhtehGachiFeedEvent.Kind.CORRECT_ANNOUNCEMENT
                    )
                    val allActiveGuessed = newOrder.size >= st.nonDrawerActiveCount()
                    _state = if (allActiveGuessed) {
                        val deltas = computeIndividualTurnDeltas(newOrder, st.drawerPlayerId)
                        updatedState.copy(
                            phase = TakhtehGachiPhase.TURN_RESULTS,
                            lastTurnResult = TakhtehGachiTurnResult(
                                turnNumber = st.turnNumber,
                                drawerPlayerId = st.drawerPlayerId,
                                drawerTeamIndex = null,
                                revealedWordFa = st.activeWordPlaintextLocalOnly,
                                difficulty = st.activeDifficulty ?: TakhtehGachiDifficulty.MEDIUM,
                                endReason = TakhtehGachiTurnEndReason.ALL_GUESSED,
                                pointsDeltaByPlayer = deltas,
                                teamPointsDelta = emptyMap(),
                                correctGuessersInOrder = newOrder,
                                stealingTeamIndex = null
                            )
                        )
                    } else {
                        updatedState
                    }
                    GameTransitionOutcome.Applied("CORRECT:$guesserId:+$guesserPts")
                }
            }
        }
    }

    private fun computeIndividualTurnDeltas(
        order: List<PlayerId>,
        drawerId: PlayerId
    ): Map<PlayerId, Int> {
        val deltas = LinkedHashMap<PlayerId, Int>()
        val pts = TakhtehGachiConstants.INDIVIDUAL_FINISH_POINTS
        order.forEachIndexed { idx, pid ->
            deltas[pid] = pts[idx.coerceAtMost(pts.lastIndex)]
        }
        if (order.isNotEmpty()) {
            deltas[drawerId] = order.size * TakhtehGachiConstants.INDIVIDUAL_DRAWER_BONUS_PER_CORRECT
        }
        return deltas
    }

    private fun handleRevealHint(
        cmd: TakhtehGachiCommand.RevealHintLetter,
        nowMs: Long
    ): GameTransitionOutcome {
        val st = _state
        if (st.phase != TakhtehGachiPhase.DRAWING || cmd.turnNumber != st.turnNumber || cmd.swapCount != st.swapCount) {
            return GameTransitionOutcome.Rejected("Hint reveal stale or wrong phase")
        }
        if (cmd.charIndex < 0 || cmd.charIndex >= st.activeWordLengthChars) {
            return GameTransitionOutcome.Rejected("Hint index out of range")
        }
        if (cmd.charIndex in st.activeWordSpaceIndices || cmd.charIndex in st.revealedHintIndices) {
            return GameTransitionOutcome.Rejected("Hint index invalid or already revealed")
        }
        _state = st.copy(
            revealedHintIndices = st.revealedHintIndices + (cmd.charIndex to cmd.charValue),
            earlyHintApplied = st.earlyHintApplied || cmd.isEarlyHint60s,
            hint30sApplied = st.hint30sApplied || !cmd.isEarlyHint60s,
            lastEventLogicalMs = nowMs
        ).appendFeed(
            "یک حرف راهنما روی تخته ظاهر شد: «${cmd.charValue}»",
            TakhtehGachiFeedEvent.Kind.HINT_REVEALED
        )
        return GameTransitionOutcome.Applied("Revealed hint letter")
    }

    private fun handleTeamStealGuess(
        context: GameSessionContext,
        cmd: TakhtehGachiCommand.TeamStealGuess,
        nowMs: Long
    ): GameTransitionOutcome {
        val st = _state
        if (st.phase != TakhtehGachiPhase.STEAL_WINDOW || cmd.turnNumber != st.turnNumber) {
            return GameTransitionOutcome.Rejected("Not in steal window")
        }
        if (st.stealGuessUsed) {
            return GameTransitionOutcome.Rejected("Steal guess already used")
        }
        val stealTeam = st.stealTeamIndex ?: return GameTransitionOutcome.Rejected("No steal team")
        if (context.proposerPlayerId != null &&
            context.proposerPlayerId != cmd.guesserPlayerId &&
            context.proposerPlayerId != st.dealerPlayerId &&
            context.proposerPlayerId != context.humanHostPlayerId
        ) {
            return GameTransitionOutcome.Rejected("Unauthorized steal guess")
        }
        val pts = (st.activeDifficulty ?: TakhtehGachiDifficulty.MEDIUM).teamPoints
        val newTeamScores = st.teamScores.toMutableMap()
        val playerDeltas = LinkedHashMap<PlayerId, Int>()
        val newScores = st.scoresByPlayer.toMutableMap()
        if (cmd.isCorrect) {
            newTeamScores[stealTeam] = (newTeamScores[stealTeam] ?: 0) + pts
            st.seatOrder.filter { st.teamByPlayer[it] == stealTeam }.forEach { pid ->
                playerDeltas[pid] = pts
                newScores[pid] = (newScores[pid] ?: 0) + pts
            }
        }
        val revealed = cmd.revealedWordFa.ifBlank { st.activeWordPlaintextLocalOnly }
        val teamLabel = TakhtehGachiTeam.fromIndex(stealTeam).titleFa
        _state = st.copy(
            phase = TakhtehGachiPhase.TURN_RESULTS,
            stealGuessUsed = true,
            teamScores = newTeamScores,
            scoresByPlayer = newScores,
            lastTurnResult = TakhtehGachiTurnResult(
                turnNumber = st.turnNumber,
                drawerPlayerId = st.drawerPlayerId,
                drawerTeamIndex = st.activeTeamIndex(),
                revealedWordFa = revealed,
                difficulty = st.activeDifficulty ?: TakhtehGachiDifficulty.MEDIUM,
                endReason = if (cmd.isCorrect) TakhtehGachiTurnEndReason.TEAM_STOLEN else TakhtehGachiTurnEndReason.STEAL_MISSED,
                pointsDeltaByPlayer = playerDeltas,
                teamPointsDelta = if (cmd.isCorrect) mapOf(stealTeam to pts) else emptyMap(),
                correctGuessersInOrder = st.correctGuessersInOrder,
                stealingTeamIndex = stealTeam
            ),
            lastEventLogicalMs = nowMs
        ).appendFeed(
            if (cmd.isCorrect) "سرقت موفق توسط $teamLabel! (+$pts امتیاز)" else "فرصت سرقت $teamLabel از دست رفت.",
            TakhtehGachiFeedEvent.Kind.INFO
        )
        return GameTransitionOutcome.Applied("Resolved steal window (correct=${cmd.isCorrect})")
    }

    private fun handleCastCheatVote(
        context: GameSessionContext,
        cmd: TakhtehGachiCommand.CastCheatVote,
        nowMs: Long
    ): GameTransitionOutcome {
        val st = _state
        if ((st.phase != TakhtehGachiPhase.DRAWING && st.phase != TakhtehGachiPhase.STEAL_WINDOW) ||
            cmd.turnNumber != st.turnNumber
        ) {
            return GameTransitionOutcome.Rejected("Cheat vote only valid during active turn")
        }
        if (cmd.voterPlayerId == st.drawerPlayerId) {
            return GameTransitionOutcome.Rejected("Drawer cannot vote cheat on self")
        }
        if (context.proposerPlayerId != null && context.proposerPlayerId != cmd.voterPlayerId) {
            return GameTransitionOutcome.Rejected("Cheat voter mismatch")
        }
        val votes = st.cheatVotesByPlayer + cmd.voterPlayerId
        val threshold = st.cheatVoteThreshold()
        val voterName = st.displayNames[cmd.voterPlayerId] ?: "بازیکن"
        if (votes.size >= threshold) {
            return annulTurnForCheat(
                votes = votes,
                revealedWordFa = cmd.revealedWordFa.ifBlank { st.activeWordPlaintextLocalOnly },
                nowMs = nowMs
            )
        }
        _state = st.copy(
            cheatVotesByPlayer = votes,
            lastEventLogicalMs = nowMs
        ).appendFeed(
            "$voterName رای تقلب داد (${votes.size}/$threshold)",
            TakhtehGachiFeedEvent.Kind.CHEAT_VOTE
        )
        return GameTransitionOutcome.Applied("Cheat vote ${votes.size}/$threshold")
    }

    private fun annulTurnForCheat(
        votes: Set<PlayerId>,
        revealedWordFa: String,
        nowMs: Long
    ): GameTransitionOutcome {
        val st = _state
        val newScores = st.scoresByPlayer.toMutableMap()
        val playerDeltas = LinkedHashMap<PlayerId, Int>()
        // در صورت داشتن امتیازهای جزئی قبل از ابطال، فقط بازیکنان همان دور صفر می‌شوند.
        if (st.config.cheatPenaltyMinusOne) {
            val prev = newScores[st.drawerPlayerId] ?: 0
            newScores[st.drawerPlayerId] = prev + TakhtehGachiConstants.CHEAT_PENALTY_PRO
            playerDeltas[st.drawerPlayerId] = TakhtehGachiConstants.CHEAT_PENALTY_PRO
        }
        _state = st.copy(
            phase = TakhtehGachiPhase.TURN_RESULTS,
            cheatVotesByPlayer = votes,
            strokes = emptyList(),
            strokeBytesThisTurn = 0,
            clearBoardSeq = st.clearBoardSeq + 1,
            scoresByPlayer = newScores,
            lastTurnResult = TakhtehGachiTurnResult(
                turnNumber = st.turnNumber,
                drawerPlayerId = st.drawerPlayerId,
                drawerTeamIndex = st.activeTeamIndex(),
                revealedWordFa = revealedWordFa,
                difficulty = st.activeDifficulty ?: TakhtehGachiDifficulty.MEDIUM,
                endReason = TakhtehGachiTurnEndReason.CHEAT_ANNULLED,
                pointsDeltaByPlayer = playerDeltas,
                teamPointsDelta = emptyMap(),
                correctGuessersInOrder = emptyList(),
                stealingTeamIndex = null
            ),
            lastEventLogicalMs = nowMs
        ).appendFeed(
            "دور با اکثریت آرا به‌دلیل تقلب باطل شد!",
            TakhtehGachiFeedEvent.Kind.CHEAT_VOTE
        )
        return GameTransitionOutcome.Applied("Turn annulled by majority cheat vote")
    }

    private fun handleMarkTeamResult(
        context: GameSessionContext,
        cmd: TakhtehGachiCommand.MarkTeamResult,
        nowMs: Long
    ): GameTransitionOutcome {
        val st = _state
        if (cmd.turnNumber != st.turnNumber || !st.config.mode.isTeamMode) {
            return GameTransitionOutcome.Rejected("Invalid team result command")
        }
        if (context.proposerPlayerId != null &&
            context.proposerPlayerId != cmd.actorPlayerId &&
            context.proposerPlayerId != context.humanHostPlayerId
        ) {
            return GameTransitionOutcome.Rejected("Unauthorized team result")
        }
        if (cmd.isCheatAnnul) {
            return annulTurnForCheat(setOf(cmd.actorPlayerId), cmd.revealedWordFa, nowMs)
        }
        return when (st.phase) {
            TakhtehGachiPhase.DRAWING -> {
                if (cmd.isCorrect) {
                    applyGuessOutcomeInternal(
                        guesserId = cmd.actorPlayerId,
                        outcome = TakhtehGachiGuessOutcome.CORRECT,
                        publicWrongLabel = "",
                        nowMs = nowMs
                    )
                } else {
                    enterStealWindowOrFinish(cmd.revealedWordFa, nowMs)
                }
            }
            TakhtehGachiPhase.STEAL_WINDOW -> handleTeamStealGuess(
                context = context,
                cmd = TakhtehGachiCommand.TeamStealGuess(
                    guesserPlayerId = cmd.actorPlayerId,
                    turnNumber = cmd.turnNumber,
                    isCorrect = cmd.isCorrect,
                    revealedWordFa = cmd.revealedWordFa,
                    nowLogicalMs = nowMs
                ),
                nowMs = nowMs
            )
            else -> GameTransitionOutcome.Rejected("Not in team active phase")
        }
    }

    private fun handleTimeoutPhase(
        cmd: TakhtehGachiCommand.TimeoutPhase,
        nowMs: Long
    ): GameTransitionOutcome {
        val st = _state
        if (cmd.turnNumber != st.turnNumber || st.phase.ordinal != cmd.expectedPhaseCode) {
            return GameTransitionOutcome.Rejected("Stale timeout phase")
        }
        return when (st.phase) {
            TakhtehGachiPhase.WORD_SELECTION -> {
                // انتخاب خودکار گزینه اول (آسان) تا بازی قفل نشود.
                val first = st.wordChoices.firstOrNull()
                    ?: return GameTransitionOutcome.Rejected("No choices")
                handleSelectWord(
                    context = dummyContext(),
                    cmd = TakhtehGachiCommand.SelectWord(
                        drawerPlayerId = st.drawerPlayerId,
                        turnNumber = st.turnNumber,
                        choiceIndex = first.choiceIndex,
                        difficulty = first.difficulty,
                        category = first.category,
                        nowLogicalMs = nowMs
                    ),
                    nowMs = nowMs
                )
            }
            TakhtehGachiPhase.DRAWING -> {
                if (st.config.mode.isTeamMode) {
                    enterStealWindowOrFinish(cmd.revealedWordFa, nowMs)
                } else {
                    val revealed = cmd.revealedWordFa.ifBlank { st.activeWordPlaintextLocalOnly }
                    _state = st.copy(
                        phase = TakhtehGachiPhase.TURN_RESULTS,
                        lastTurnResult = TakhtehGachiTurnResult(
                            turnNumber = st.turnNumber,
                            drawerPlayerId = st.drawerPlayerId,
                            drawerTeamIndex = null,
                            revealedWordFa = revealed,
                            difficulty = st.activeDifficulty ?: TakhtehGachiDifficulty.MEDIUM,
                            endReason = if (st.correctGuessersInOrder.isEmpty()) {
                                TakhtehGachiTurnEndReason.TIMEOUT
                            } else {
                                TakhtehGachiTurnEndReason.ALL_GUESSED
                            },
                            pointsDeltaByPlayer = computeIndividualTurnDeltas(st.correctGuessersInOrder, st.drawerPlayerId),
                            teamPointsDelta = emptyMap(),
                            correctGuessersInOrder = st.correctGuessersInOrder,
                            stealingTeamIndex = null
                        ),
                        lastEventLogicalMs = nowMs
                    ).appendFeed("زمان نقاشی به پایان رسید!", TakhtehGachiFeedEvent.Kind.INFO)
                    GameTransitionOutcome.Applied("Drawing timeout finished individual turn")
                }
            }
            TakhtehGachiPhase.STEAL_WINDOW -> {
                val revealed = cmd.revealedWordFa.ifBlank { st.activeWordPlaintextLocalOnly }
                _state = st.copy(
                    phase = TakhtehGachiPhase.TURN_RESULTS,
                    stealGuessUsed = true,
                    lastTurnResult = TakhtehGachiTurnResult(
                        turnNumber = st.turnNumber,
                        drawerPlayerId = st.drawerPlayerId,
                        drawerTeamIndex = st.activeTeamIndex(),
                        revealedWordFa = revealed,
                        difficulty = st.activeDifficulty ?: TakhtehGachiDifficulty.MEDIUM,
                        endReason = TakhtehGachiTurnEndReason.STEAL_MISSED,
                        pointsDeltaByPlayer = emptyMap(),
                        teamPointsDelta = emptyMap(),
                        correctGuessersInOrder = st.correctGuessersInOrder,
                        stealingTeamIndex = st.stealTeamIndex
                    ),
                    lastEventLogicalMs = nowMs
                ).appendFeed("مهلت سرقت ۱۰ ثانیه‌ای تمام شد!", TakhtehGachiFeedEvent.Kind.INFO)
                GameTransitionOutcome.Applied("Steal window timed out")
            }
            else -> GameTransitionOutcome.Rejected("Phase cannot time out")
        }
    }

    private fun enterStealWindowOrFinish(revealedWordFa: String, nowMs: Long): GameTransitionOutcome {
        val st = _state
        val drawerTeam = st.activeTeamIndex() ?: 0
        val stealTeam = TakhtehGachiTeam.fromIndex(drawerTeam).opposite().index
        _state = st.copy(
            phase = TakhtehGachiPhase.STEAL_WINDOW,
            stealStartedLogicalMs = nowMs,
            stealTeamIndex = stealTeam,
            stealGuessUsed = false,
            lastEventLogicalMs = nowMs
        ).appendFeed(
            "زمان تمام شد! فرصت سرقت ۱۰ ثانیه‌ای برای ${TakhtehGachiTeam.fromIndex(stealTeam).titleFa}!",
            TakhtehGachiFeedEvent.Kind.INFO
        )
        return GameTransitionOutcome.Applied("Entered 10s steal window for team $stealTeam")
    }

    private fun handleAdvanceTurn(
        cmd: TakhtehGachiCommand.AdvanceTurn,
        nowMs: Long
    ): GameTransitionOutcome {
        val st = _state
        if (st.phase != TakhtehGachiPhase.TURN_RESULTS || cmd.completedTurnNumber != st.turnNumber) {
            return GameTransitionOutcome.Rejected("Not ready to advance turn")
        }
        val activeSeats = st.seatOrder.filter { it !in st.disconnectedPlayers }.ifEmpty { st.seatOrder }
        if (st.turnNumber >= st.totalTurnsPlanned || activeSeats.size < 2) {
            return finishMatch(nowMs)
        }
        val nextTurn = st.turnNumber + 1
        val nextDrawer = pickNextActiveDrawer(st.seatOrder, st.disconnectedPlayers, st.turnNumber)
        localWordChoices = emptyList()
        _state = st.copy(
            phase = TakhtehGachiPhase.WORD_CHOICES_PENDING,
            turnNumber = nextTurn,
            drawerPlayerId = nextDrawer,
            swapCount = 0,
            wordChoices = emptyList(),
            sealedChoicesForDrawer = ByteArray(0),
            selectedChoiceIndex = null,
            activeDifficulty = null,
            activeCategory = null,
            sealedActiveWordForDrawer = ByteArray(0),
            activeWordCommitmentHash = ByteArray(0),
            activeWordLengthChars = 0,
            activeWordSpaceIndices = emptyList(),
            activeWordWordCount = 0,
            revealedHintIndices = emptyMap(),
            earlyHintApplied = false,
            hint30sApplied = false,
            activeWordPlaintextLocalOnly = "",
            activeWordSynonymsLocalOnly = emptyList(),
            stealTeamIndex = null,
            stealGuessUsed = false,
            drawerDisconnectedAtLogicalMs = null,
            disconnectedPauseAccumMs = 0L,
            correctGuessersInOrder = emptyList(),
            cheatVotesByPlayer = emptySet(),
            strokes = emptyList(),
            strokeBytesThisTurn = 0,
            clearBoardSeq = st.clearBoardSeq + 1,
            lastEventLogicalMs = nowMs
        )
        return GameTransitionOutcome.Applied("Advanced to turn $nextTurn (drawer=$nextDrawer)")
    }

    private fun handleDisconnectHandoff(
        cmd: TakhtehGachiCommand.DisconnectHandoff,
        nowMs: Long
    ): GameTransitionOutcome {
        val st = _state
        if (cmd.turnNumber != st.turnNumber || cmd.disconnectedDrawerId != st.drawerPlayerId) {
            return GameTransitionOutcome.Rejected("Stale disconnect handoff")
        }
        // امتیازهای جزئی که تا این لحظه در حالت انفرادی ثبت شده کاملاً حفظ می‌شود!
        val revealed = cmd.revealedWordFa.ifBlank { st.activeWordPlaintextLocalOnly }
        _state = st.copy(
            phase = TakhtehGachiPhase.TURN_RESULTS,
            drawerDisconnectedAtLogicalMs = null,
            strokes = emptyList(),
            strokeBytesThisTurn = 0,
            clearBoardSeq = st.clearBoardSeq + 1,
            lastTurnResult = TakhtehGachiTurnResult(
                turnNumber = st.turnNumber,
                drawerPlayerId = st.drawerPlayerId,
                drawerTeamIndex = st.activeTeamIndex(),
                revealedWordFa = revealed,
                difficulty = st.activeDifficulty ?: TakhtehGachiDifficulty.MEDIUM,
                endReason = TakhtehGachiTurnEndReason.DRAWER_DISCONNECTED,
                pointsDeltaByPlayer = if (st.config.mode.isTeamMode) {
                    emptyMap()
                } else {
                    computeIndividualTurnDeltas(st.correctGuessersInOrder, st.drawerPlayerId)
                },
                teamPointsDelta = emptyMap(),
                correctGuessersInOrder = st.correctGuessersInOrder,
                stealingTeamIndex = null
            ),
            lastEventLogicalMs = nowMs
        ).appendFeed(
            "نقاش برنگشت؛ امتیازهای کسب‌شده حفظ شد و نوبت به نفر بعدی منتقل می‌شود.",
            TakhtehGachiFeedEvent.Kind.DISCONNECT
        )
        return GameTransitionOutcome.Applied("Handled drawer disconnect handoff cleanly")
    }

    private fun handleCancelDealerUnavailable(
        cmd: TakhtehGachiCommand.CancelDealerUnavailable,
        nowMs: Long
    ): GameTransitionOutcome {
        val st = _state
        if (cmd.turnNumber != st.turnNumber) return GameTransitionOutcome.Rejected("Stale cancel")
        _state = st.copy(
            phase = TakhtehGachiPhase.TURN_RESULTS,
            dealerUnavailable = false,
            lastTurnResult = TakhtehGachiTurnResult(
                turnNumber = st.turnNumber,
                drawerPlayerId = st.drawerPlayerId,
                drawerTeamIndex = st.activeTeamIndex(),
                revealedWordFa = "",
                difficulty = st.activeDifficulty ?: TakhtehGachiDifficulty.MEDIUM,
                endReason = TakhtehGachiTurnEndReason.DEALER_UNAVAILABLE,
                pointsDeltaByPlayer = emptyMap(),
                teamPointsDelta = emptyMap(),
                correctGuessersInOrder = st.correctGuessersInOrder,
                stealingTeamIndex = null
            ),
            lastEventLogicalMs = nowMs
        )
        return GameTransitionOutcome.Applied("Cancelled turn because dealer disconnected")
    }

    private fun finishMatch(nowMs: Long): GameTransitionOutcome {
        val st = _state
        val winTeam = if (st.config.mode.isTeamMode) {
            val a = st.teamScores[0] ?: 0
            val b = st.teamScores[1] ?: 0
            when {
                a > b -> 0
                b > a -> 1
                else -> null
            }
        } else {
            null
        }
        val topScore = st.scoresByPlayer.values.maxOrNull() ?: 0
        val winners = if (winTeam != null) {
            st.seatOrder.filter { st.teamByPlayer[it] == winTeam }
        } else {
            st.scoresByPlayer.filterValues { it == topScore }.keys.toList()
        }
        _state = st.copy(
            phase = TakhtehGachiPhase.MATCH_FINISHED,
            winners = winners,
            winningTeamIndex = winTeam,
            lastEventLogicalMs = nowMs
        )
        return GameTransitionOutcome.Applied("TakhtehGachi match finished")
    }

    override fun onParticipantStatusChanged(
        context: GameSessionContext,
        playerId: PlayerId,
        newStatus: ParticipantStatus
    ): GameTransitionOutcome? {
        val st = _state
        if (st.phase == TakhtehGachiPhase.MATCH_FINISHED) return null
        val isLeft = newStatus != ParticipantStatus.ACTIVE
        val updatedDisconnected = if (isLeft) st.disconnectedPlayers + playerId else st.disconnectedPlayers - playerId
        val dealerGone = isLeft && st.isSealedMode && st.dealerPlayerId == playerId &&
            (st.phase == TakhtehGachiPhase.WORD_SELECTION || st.phase == TakhtehGachiPhase.DRAWING)

        var nextPauseStart = st.drawerDisconnectedAtLogicalMs
        var nextPauseAccum = st.disconnectedPauseAccumMs
        val nowMs = maxOf(st.lastEventLogicalMs, context.consensusLogicalMs)
        if (playerId == st.drawerPlayerId) {
            if (isLeft && nextPauseStart == null) {
                nextPauseStart = nowMs
            } else if (!isLeft && nextPauseStart != null) {
                nextPauseAccum += (nowMs - nextPauseStart).coerceAtLeast(0L)
                nextPauseStart = null
            }
        }
        val name = st.displayNames[playerId] ?: "بازیکن"
        _state = st.copy(
            disconnectedPlayers = updatedDisconnected,
            drawerDisconnectedAtLogicalMs = nextPauseStart,
            disconnectedPauseAccumMs = nextPauseAccum,
            dealerUnavailable = st.dealerUnavailable || dealerGone,
            lastEventLogicalMs = nowMs
        ).let {
            if (playerId == st.drawerPlayerId && isLeft) {
                it.appendFeed("اتصال نقاش ($name) قطع شد — منتظر بازگشت...", TakhtehGachiFeedEvent.Kind.DISCONNECT)
            } else if (playerId == st.drawerPlayerId && !isLeft) {
                it.appendFeed("نقاش ($name) دوباره متصل شد!", TakhtehGachiFeedEvent.Kind.INFO)
            } else {
                it
            }
        }
        return GameTransitionOutcome.Applied("Updated participant status for $playerId")
    }

    override fun onEarlyTermination(context: GameSessionContext): GameTransitionOutcome {
        return finishMatch(maxOf(_state.lastEventLogicalMs, context.consensusLogicalMs))
    }

    private fun TakhtehGachiState.appendFeed(textFa: String, kind: TakhtehGachiFeedEvent.Kind): TakhtehGachiState {
        val next = (feedEvents + TakhtehGachiFeedEvent(nextFeedSeq, textFa, kind)).takeLast(40)
        return copy(feedEvents = next, nextFeedSeq = nextFeedSeq + 1)
    }

    private fun dummyContext(): GameSessionContext = GameSessionContext(
        roomId = com.example.governance.RoomId("local"),
        governanceMode = com.example.governance.RoomGovernanceMode.PLAYER_HOST,
        humanHostPlayerId = null,
        participants = emptyMap(),
        logIndex = 0L,
        logTerm = 0L
    )

    companion object {
        fun pickNextActiveDrawer(
            seatOrder: List<PlayerId>,
            disconnected: Set<PlayerId>,
            completedTurnNumber: Int
        ): PlayerId {
            if (seatOrder.isEmpty()) return PlayerId("unknown")
            for (offset in 0 until seatOrder.size) {
                val idx = (completedTurnNumber + offset) % seatOrder.size
                val candidate = seatOrder[idx]
                if (candidate !in disconnected) return candidate
            }
            return seatOrder[completedTurnNumber % seatOrder.size]
        }
    }
}
