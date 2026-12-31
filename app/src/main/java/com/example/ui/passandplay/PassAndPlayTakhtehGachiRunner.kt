package com.example.ui.passandplay

import com.example.game.core.GameParticipantSnapshot
import com.example.game.core.GameSessionContext
import com.example.game.takhtehgachi.ChalkStroke
import com.example.game.takhtehgachi.TakhtehGachiCommand
import com.example.game.takhtehgachi.TakhtehGachiConfig
import com.example.game.takhtehgachi.TakhtehGachiConstants
import com.example.game.takhtehgachi.TakhtehGachiMode
import com.example.game.takhtehgachi.TakhtehGachiPhase
import com.example.game.takhtehgachi.TakhtehGachiState
import com.example.game.takhtehgachi.TakhtehGachiStateMachine
import com.example.game.takhtehgachi.TakhtehGachiWord
import com.example.game.takhtehgachi.TakhtehGachiWordBank
import com.example.governance.ParticipantStatus
import com.example.governance.PlayerId
import com.example.governance.RoomGovernanceMode
import com.example.governance.RoomId
import com.example.raft.model.ActionId
import java.nio.ByteBuffer

/**
 * اجراکننده محلی حالت یک‌گوشی «تخته گچی» (`TEAM_PASS_AND_PLAY` با ۴ تا ۱۲ بازیکن در ۲ تیم).
 * طراحی‌شده برای نگه داشتن گوشی توسط نقاش رو به تیم، بدون نیاز به تایپ،
 * با انتخاب واژه محرمانه (آسان ۱ / متوسط ۲ / سخت ۳)، تعویض ۱۰ ثانیه، فرصت سرقت ۱۰ ثانیه و ابطال تقلب!
 */
class PassAndPlayTakhtehGachiRunner(
    playerNames: List<String>,
    rawConfig: TakhtehGachiConfig = TakhtehGachiConfig(mode = TakhtehGachiMode.TEAM_PASS_AND_PLAY),
    private val seed: Long = System.nanoTime()
) {
    private val effectiveConfig = rawConfig.copy(mode = TakhtehGachiMode.TEAM_PASS_AND_PLAY)
    private val participants: List<GameParticipantSnapshot> = playerNames
        .map { it.trim().ifBlank { "بازیکن" } }
        .ifEmpty { listOf("آبی ۱", "طلایی ۱", "آبی ۲", "طلایی ۲") }
        .mapIndexed { idx, name ->
            GameParticipantSnapshot(
                playerId = PlayerId("tg_p${idx + 1}"),
                displayName = name,
                joinOrder = idx.toLong(),
                status = ParticipantStatus.ACTIVE
            )
        }

    private val machine: TakhtehGachiStateMachine = TakhtehGachiStateMachine(
        config = effectiveConfig,
        initialParticipants = participants,
        matchSeed = ByteBuffer.allocate(8).putLong(seed).array()
    )

    private var seq: Long = 1L
    private var logicalNowMs: Long = 1_000L

    init {
        prepareTurnChoices()
    }

    val state: TakhtehGachiState get() = machine.state
    val currentChoices: List<TakhtehGachiWord> get() = machine.currentLocalChoices()

    fun activeDrawerWord(): TakhtehGachiWord? {
        val idx = state.selectedChoiceIndex ?: return null
        return currentChoices.getOrNull(idx)
    }

    fun selectWord(choiceIndex: Int): Boolean {
        val chosen = currentChoices.getOrNull(choiceIndex) ?: return false
        logicalNowMs += 500L
        return apply(
            TakhtehGachiCommand.SelectWord(
                drawerPlayerId = state.drawerPlayerId,
                turnNumber = state.turnNumber,
                choiceIndex = choiceIndex,
                difficulty = chosen.difficulty,
                category = chosen.category,
                nowLogicalMs = logicalNowMs
            )
        )
    }

    fun swapWord(): Boolean {
        if (!state.canSwapWord()) return false
        logicalNowMs += 500L
        val replacement = TakhtehGachiWordBank.drawReplacementWord(
            config = effectiveConfig,
            preferredDifficulty = state.activeDifficulty ?: com.example.game.takhtehgachi.TakhtehGachiDifficulty.MEDIUM,
            usedWordIds = state.usedWordIds,
            seed = seed xor (state.turnNumber * 31L) xor 0x5A5AL
        )
        return apply(
            TakhtehGachiCommand.SwapWord(
                requesterPlayerId = state.drawerPlayerId,
                turnNumber = state.turnNumber,
                newDifficulty = replacement.difficulty,
                newCategory = replacement.category,
                localReplacementWord = replacement,
                nowLogicalMs = logicalNowMs
            )
        )
    }

    fun commitStroke(stroke: ChalkStroke): Boolean {
        logicalNowMs += 100L
        return apply(
            TakhtehGachiCommand.CommitStrokeBatch(
                drawerPlayerId = state.drawerPlayerId,
                turnNumber = state.turnNumber,
                strokes = listOf(stroke),
                nowLogicalMs = logicalNowMs
            )
        )
    }

    fun undoStroke(): Boolean {
        val lastSeq = state.strokes.lastOrNull()?.strokeSeq ?: return false
        logicalNowMs += 100L
        return apply(
            TakhtehGachiCommand.UndoStroke(
                drawerPlayerId = state.drawerPlayerId,
                turnNumber = state.turnNumber,
                expectedStrokeSeq = lastSeq,
                nowLogicalMs = logicalNowMs
            )
        )
    }

    fun clearBoard(): Boolean {
        logicalNowMs += 100L
        return apply(
            TakhtehGachiCommand.ClearBoard(
                drawerPlayerId = state.drawerPlayerId,
                turnNumber = state.turnNumber,
                nowLogicalMs = logicalNowMs
            )
        )
    }

    fun markTeamResult(isCorrect: Boolean, isCheatAnnul: Boolean = false): Boolean {
        logicalNowMs += 300L
        return apply(
            TakhtehGachiCommand.MarkTeamResult(
                actorPlayerId = state.drawerPlayerId,
                turnNumber = state.turnNumber,
                isCorrect = isCorrect,
                isCheatAnnul = isCheatAnnul,
                revealedWordFa = state.activeWordPlaintextLocalOnly,
                nowLogicalMs = logicalNowMs
            )
        )
    }

    fun submitStealGuess(isCorrect: Boolean): Boolean {
        logicalNowMs += 300L
        return apply(
            TakhtehGachiCommand.TeamStealGuess(
                guesserPlayerId = state.drawerPlayerId,
                turnNumber = state.turnNumber,
                isCorrect = isCorrect,
                revealedWordFa = state.activeWordPlaintextLocalOnly,
                nowLogicalMs = logicalNowMs
            )
        )
    }

    fun advanceToNextTurn(): Boolean {
        if (state.phase != TakhtehGachiPhase.TURN_RESULTS) return false
        logicalNowMs += 500L
        val ok = apply(
            TakhtehGachiCommand.AdvanceTurn(
                completedTurnNumber = state.turnNumber,
                nowLogicalMs = logicalNowMs
            )
        )
        if (ok && state.phase == TakhtehGachiPhase.WORD_CHOICES_PENDING) {
            prepareTurnChoices()
        }
        return ok
    }

    fun computeRouting(): Pair<PlayerId, String> {
        val drawer = state.drawerPlayerId
        return drawer to (state.displayNames[drawer] ?: "نقاش")
    }

    private fun prepareTurnChoices() {
        val choices = TakhtehGachiWordBank.drawThreeChoices(
            config = effectiveConfig,
            usedWordIds = state.usedWordIds,
            seed = seed xor (state.turnNumber * 1_337L)
        )
        logicalNowMs += 200L
        apply(
            TakhtehGachiCommand.CommitLocalWordChoices(
                turnNumber = state.turnNumber,
                choices = choices,
                nowLogicalMs = logicalNowMs
            )
        )
    }

    private fun apply(cmd: TakhtehGachiCommand): Boolean {
        val ctx = GameSessionContext(
            roomId = RoomId("local-pnp-takhteh-gachi"),
            governanceMode = RoomGovernanceMode.PLAYER_HOST,
            humanHostPlayerId = participants.firstOrNull()?.playerId,
            participants = participants.associateBy { it.playerId },
            logIndex = seq,
            logTerm = 1L,
            proposerPlayerId = null,
            consensusLogicalMs = logicalNowMs
        )
        val res = machine.applyCommand(ctx, ActionId("pnp-tg-${seq++}"), cmd)
        return res is com.example.game.core.GameTransitionOutcome.Applied
    }
}
