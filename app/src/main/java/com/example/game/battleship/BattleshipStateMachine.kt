package com.example.game.battleship

import com.example.core.util.PersianDigits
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
import kotlin.random.Random

/**
 * ماشین وضعیت قطعی و خالص بازی «نبرد دریایی».
 *
 * هر دو بازیکن به‌صورت هم‌زمان (در شبکه محلی) یا نوبتی با پرده حریم خصوصی (در دو نفره یک‌گوشی)
 * ناوگان خود را می‌چینند، سپس وارد فاز نبرد می‌شوند. در هر لحظه، متد `redactedForViewer`
 * تضمین می‌کند هیچ بازیکنی کشتی‌های غرق‌نشده حریف را مشاهده نکند.
 */
class BattleshipStateMachine(
    config: BattleshipRulesConfig = BattleshipRulesConfig(),
    initialParticipants: List<GameParticipantSnapshot>,
    matchSeed: ByteArray,
    private val matchId: String = "battleship-local"
) : GameSessionStateMachine<BattleshipMatchState, BattleshipCommand> {

    override val gameId: String = BattleshipConstants.GAME_ID

    private val seedLong: Long = deriveSeed(matchSeed)
    private var internalState: BattleshipMatchState

    init {
        val activeOrdered = initialParticipants
            .sortedWith(compareBy<GameParticipantSnapshot> { it.joinOrder }.thenBy { it.playerId.value })
        val p1 = activeOrdered.getOrNull(0)?.playerId ?: PlayerId("p1")
        val p2 = activeOrdered.getOrNull(1)?.playerId ?: PlayerId("p2")
        val rng = Random(seedLong)
        val firstShooter = if (rng.nextBoolean()) p1 else p2
        val initialSonar = config.variant.sonarCharges
        val initialBoards = mapOf(
            p1 to BattleshipBoardState(sonarChargesRemaining = initialSonar),
            p2 to BattleshipBoardState(sonarChargesRemaining = initialSonar)
        )
        internalState = BattleshipMatchState(
            participants = activeOrdered,
            config = config,
            phase = BattleshipPhase.PLACEMENT,
            playerOneId = p1,
            playerTwoId = p2,
            activePlayerId = firstShooter,
            boards = initialBoards,
            sequenceNumber = 0L,
            turnNumber = 1,
            matchId = matchId
        )
    }

    override val state: BattleshipMatchState
        get() = internalState

    override val isMatchFinished: Boolean
        get() = internalState.phase == BattleshipPhase.MATCH_FINISHED

    override val finalStandings: List<PlayerMatchStanding>
        get() = internalState.standings

    /**
     * اعمال فرمان برای بازیکن مشخص در حالت‌های آفلاین (تک‌نفره / دو نفره یک‌گوشی).
     */
    fun applyCommandForActor(
        actorPlayerId: PlayerId,
        command: BattleshipCommand,
        seqOverride: Long? = null
    ): GameTransitionOutcome {
        val seq = seqOverride ?: (internalState.sequenceNumber + 1L)
        val context = GameSessionContext(
            roomId = RoomId(matchId),
            governanceMode = RoomGovernanceMode.PLAYER_HOST,
            humanHostPlayerId = internalState.playerOneId,
            participants = internalState.participants.associateBy { it.playerId },
            logIndex = seq,
            logTerm = 1L
        )
        return applyCommand(
            context = context,
            actionId = ActionId("bs-$matchId-$seq-${actorPlayerId.value}"),
            command = command,
            explicitActor = actorPlayerId
        )
    }

    private val appliedActionIds = LinkedHashSet<ActionId>()

    override fun applyCommand(
        context: GameSessionContext,
        actionId: ActionId,
        command: BattleshipCommand
    ): GameTransitionOutcome {
        if (!appliedActionIds.add(actionId)) {
            return GameTransitionOutcome.Applied("DUPLICATE_ACTION_ID_IGNORED")
        }
        val actor = resolveActorFromActionId(actionId, context)
            ?: return GameTransitionOutcome.Rejected("فرستنده فرمان مشخص نیست.")
        return applyCommand(context, actionId, command, explicitActor = actor)
    }

    private fun applyCommand(
        context: GameSessionContext,
        actionId: ActionId,
        command: BattleshipCommand,
        explicitActor: PlayerId
    ): GameTransitionOutcome {
        val st = internalState
        if (st.phase == BattleshipPhase.MATCH_FINISHED && command !is BattleshipCommand.RevealFleet) {
            return GameTransitionOutcome.Rejected("مسابقه «نبرد دریایی» به پایان رسیده است.")
        }
        if (!st.isParticipant(explicitActor)) {
            return GameTransitionOutcome.Rejected("بازیکن عضو این مسابقه نبرد دریایی نیست.")
        }

        return when (command) {
            is BattleshipCommand.SelectVariant -> handleSelectVariant(context, explicitActor, command)
            is BattleshipCommand.SubmitPlacement -> {
                if (context.proposerPlayerId != null) {
                    GameTransitionOutcome.Rejected("COMMIT_PLACEMENT_REQUIRED_ON_NETWORK")
                } else {
                    handleSubmitPlacement(explicitActor, command)
                }
            }
            is BattleshipCommand.CommitPlacement -> handleCommitPlacement(explicitActor, command)
            is BattleshipCommand.FireShot -> handleFireShot(explicitActor, command)
            is BattleshipCommand.FireSalvo -> handleFireSalvo(explicitActor, command)
            is BattleshipCommand.UseSonar -> handleUseSonar(explicitActor, command)
            is BattleshipCommand.RespondShot -> handleRespondShot(explicitActor, command)
            is BattleshipCommand.RespondSonar -> handleRespondSonar(explicitActor, command)
            is BattleshipCommand.RevealFleet -> handleRevealFleet(context, explicitActor, command)
            is BattleshipCommand.Resign -> handleResign(explicitActor, command.nowLogicalMs)
        }
    }

    private fun handleSelectVariant(
        context: GameSessionContext,
        actor: PlayerId,
        cmd: BattleshipCommand.SelectVariant
    ): GameTransitionOutcome {
        val st = internalState
        if (st.phase != BattleshipPhase.PLACEMENT) {
            return GameTransitionOutcome.Rejected("تغییر گونه بازی فقط در مرحله چیدمان مجاز است.")
        }
        val hostId = context.humanHostPlayerId ?: st.playerOneId
        if (actor != hostId) {
            return GameTransitionOutcome.Rejected("فقط میزبان می‌تواند گونه بازی را تغییر دهد.")
        }
        if (st.boards.values.any { it.isReady }) {
            return GameTransitionOutcome.Rejected("پس از آماده شدن بازیکن نمی‌توان گونه بازی را تغییر داد.")
        }
        val sonar = cmd.variant.sonarCharges
        val newConfig = BattleshipRulesConfig(cmd.variant, cmd.noAdjacentShips)
        internalState = st.copy(
            config = newConfig,
            boards = st.boards.mapValues { BattleshipBoardState(sonarChargesRemaining = sonar) },
            sequenceNumber = st.sequenceNumber + 1L
        )
        return GameTransitionOutcome.Applied("گونه بازی به «${cmd.variant.titleFa}» تغییر یافت.")
    }

    private fun handleSubmitPlacement(
        actor: PlayerId,
        cmd: BattleshipCommand.SubmitPlacement
    ): GameTransitionOutcome {
        val st = internalState
        if (st.phase != BattleshipPhase.PLACEMENT) {
            return GameTransitionOutcome.Rejected("مرحله چیدمان کشتی‌ها به پایان رسیده است.")
        }
        val error = BattleshipRulesEngine.validateFleetPlacement(st.config, cmd.ships)
        if (error != null) {
            return GameTransitionOutcome.Rejected(error)
        }
        val currentBoard = st.boardOf(actor)
        if (currentBoard.isReady) {
            return GameTransitionOutcome.Rejected("چیدمان ناوگان شما قبلاً ثبت و قفل شده است.")
        }
        val updatedBoard = currentBoard.copy(
            ships = cmd.ships.sortedBy { it.id },
            isReady = true
        )
        val nextBoards = st.boards.toMutableMap().apply { put(actor, updatedBoard) }
        val bothReady = nextBoards[st.playerOneId]?.isReady == true && nextBoards[st.playerTwoId]?.isReady == true
        val nextPhase = if (bothReady) BattleshipPhase.BATTLE else BattleshipPhase.PLACEMENT
        val nextSeq = st.sequenceNumber + 1L
        val summary = if (bothReady) {
            "هر دو ناوگان آماده‌اند! نبرد آغاز شد؛ نوبت ${st.displayNameOf(st.activePlayerId)}."
        } else {
            "${st.displayNameOf(actor)} ناوگان خود را آماده کرد."
        }
        internalState = st.copy(
            phase = nextPhase,
            boards = nextBoards,
            sequenceNumber = nextSeq,
            lastEventLogicalMs = maxOf(st.lastEventLogicalMs, cmd.nowLogicalMs),
            lastEvent = BattleshipEventRecord(
                sequenceNumber = nextSeq,
                actorPlayerId = actor,
                targetPlayerId = st.opponentOf(actor) ?: actor,
                summaryFa = summary
            )
        )
        return GameTransitionOutcome.Applied(summary)
    }

    private fun handleFireShot(
        actor: PlayerId,
        cmd: BattleshipCommand.FireShot
    ): GameTransitionOutcome {
        val st = internalState
        if (st.phase != BattleshipPhase.BATTLE) {
            return GameTransitionOutcome.Rejected("هنوز نبرد آغاز نشده است.")
        }
        if (st.config.variant.isSalvo) {
            return GameTransitionOutcome.Rejected("در گونه رگباری باید تمام شلیک‌های نوبت را یکجا ارسال کنید.")
        }
        if (st.activePlayerId != actor) {
            return GameTransitionOutcome.Rejected("در حال حاضر نوبت شما نیست.")
        }
        val opponent = st.opponentOf(actor)
            ?: return GameTransitionOutcome.Rejected("حریف یافت نشد.")
        if (st.pendingDefenderPlayerId != null) {
            return GameTransitionOutcome.Rejected("در انتظار پاسخ مدافع به شلیک قبلی هستیم.")
        }
        val targetCell = GridCell(cmd.row, cmd.col)
        if (!targetCell.isInBounds(st.gridSize)) {
            return GameTransitionOutcome.Rejected("مختصات شلیک نامعتبر است.")
        }
        val oppBoard = st.boardOf(opponent)
        if (oppBoard.shotStateAt(targetCell, st.gridSize) != CellShotState.UNKNOWN) {
            return GameTransitionOutcome.Rejected("قبلاً به این خانه شلیک شده است.")
        }
        if (oppBoard.fleetCommitmentHash != null && oppBoard.ships.isEmpty()) {
            val nextSeq = st.sequenceNumber + 1L
            val summary = "شلیک به ${targetCell.coordLabelFa(st.gridSize)} ثبت شد؛ در انتظار پاسخ مدافع."
            internalState = st.copy(
                pendingShotCell = targetCell,
                pendingSalvoCells = emptyList(),
                pendingSonarCenter = null,
                pendingDefenderPlayerId = opponent,
                sequenceNumber = nextSeq,
                lastEventLogicalMs = maxOf(st.lastEventLogicalMs, cmd.nowLogicalMs),
                lastEvent = BattleshipEventRecord(
                    sequenceNumber = nextSeq,
                    actorPlayerId = actor,
                    targetPlayerId = opponent,
                    summaryFa = summary
                )
            )
            return GameTransitionOutcome.Applied(summary)
        }
        val resolution = BattleshipRulesEngine.resolveSingleShot(
            gridSize = st.gridSize,
            board = oppBoard,
            target = targetCell,
            noAdjacentShips = st.config.noAdjacentShips
        )
        when (resolution.outcome) {
            BattleshipShotOutcome.INVALID -> return GameTransitionOutcome.Rejected("مختصات شلیک نامعتبر است.")
            BattleshipShotOutcome.ALREADY_SHOT -> return GameTransitionOutcome.Rejected("قبلاً به این خانه شلیک شده است.")
            BattleshipShotOutcome.MISS, BattleshipShotOutcome.HIT, BattleshipShotOutcome.SUNK -> Unit
        }

        val nextBoards = st.boards.toMutableMap().apply { put(opponent, resolution.updatedBoard) }
        val isWin = BattleshipRulesEngine.isFleetDestroyed(st.config, resolution.updatedBoard)
        val bonusTurn = !isWin && (resolution.outcome == BattleshipShotOutcome.HIT || resolution.outcome == BattleshipShotOutcome.SUNK)
        val nextActive = if (isWin || bonusTurn) actor else opponent
        val nextSeq = st.sequenceNumber + 1L
        val nextTurn = if (bonusTurn || isWin) st.turnNumber else st.turnNumber + 1
        val coord = targetCell.coordLabelFa(st.gridSize)

        val summary = when {
            isWin -> "${resolution.sunkShip?.type?.titleFa ?: "آخرین کشتی"} غرق شد! ${st.displayNameOf(actor)} برنده شد!"
            resolution.outcome == BattleshipShotOutcome.SUNK ->
                "${resolution.sunkShip?.type?.titleFa ?: "کشتی"} حریف در $coord غرق شد! شلیک جایزه!"
            resolution.outcome == BattleshipShotOutcome.HIT ->
                "اصابت مستقیم به $coord! شلیک جایزه!"
            else ->
                "شلیک به $coord به آب خورد."
        }

        val event = BattleshipEventRecord(
            sequenceNumber = nextSeq,
            actorPlayerId = actor,
            targetPlayerId = opponent,
            shots = listOf(
                ShotOutcomeEntry(
                    cell = targetCell,
                    outcome = resolution.outcome,
                    sunkShipType = resolution.sunkShip?.type
                )
            ),
            bonusTurnGranted = bonusTurn,
            summaryFa = summary
        )

        internalState = if (isWin) {
            finishState(
                base = st.copy(boards = nextBoards, sequenceNumber = nextSeq, turnNumber = nextTurn, lastEvent = event),
                winnerId = actor,
                reasonFa = "تمام ناوگان حریف غرق شد!",
                nowLogicalMs = cmd.nowLogicalMs
            )
        } else {
            st.copy(
                boards = nextBoards,
                activePlayerId = nextActive,
                sequenceNumber = nextSeq,
                turnNumber = nextTurn,
                lastEvent = event,
                lastEventLogicalMs = maxOf(st.lastEventLogicalMs, cmd.nowLogicalMs)
            )
        }
        return GameTransitionOutcome.Applied(summary)
    }

    private fun handleFireSalvo(
        actor: PlayerId,
        cmd: BattleshipCommand.FireSalvo
    ): GameTransitionOutcome {
        val st = internalState
        if (st.phase != BattleshipPhase.BATTLE) {
            return GameTransitionOutcome.Rejected("هنوز نبرد آغاز نشده است.")
        }
        if (!st.config.variant.isSalvo) {
            return GameTransitionOutcome.Rejected("شلیک رگباری فقط در گونه Salvo فعال است.")
        }
        if (st.activePlayerId != actor) {
            return GameTransitionOutcome.Rejected("در حال حاضر نوبت شما نیست.")
        }
        val opponent = st.opponentOf(actor)
            ?: return GameTransitionOutcome.Rejected("حریف یافت نشد.")
        val expectedCount = st.currentSalvoCount(actor)
        val distinctTargets = cmd.targets.distinct()
        if (distinctTargets.size != cmd.targets.size) {
            return GameTransitionOutcome.Rejected("مختصات تکراری در رگبار مجاز نیست.")
        }
        if (distinctTargets.size != expectedCount || distinctTargets.isEmpty()) {
            return GameTransitionOutcome.Rejected("باید دقیقاً ${PersianDigits.format(expectedCount)} هدف برای رگبار انتخاب کنید.")
        }
        val oppBoard = st.boardOf(opponent)
        if (st.pendingDefenderPlayerId != null) {
            return GameTransitionOutcome.Rejected("در انتظار پاسخ مدافع به شلیک قبلی هستیم.")
        }
        if (distinctTargets.any { !it.isInBounds(st.gridSize) || oppBoard.shotStateAt(it, st.gridSize) != CellShotState.UNKNOWN }) {
            return GameTransitionOutcome.Rejected("یکی از اهداف رگبار نامعتبر یا تکراری است.")
        }
        if (oppBoard.fleetCommitmentHash != null && oppBoard.ships.isEmpty()) {
            val nextSeq = st.sequenceNumber + 1L
            val summary = "رگبار ثبت شد؛ در انتظار پاسخ مدافع."
            internalState = st.copy(
                pendingShotCell = null,
                pendingSalvoCells = distinctTargets,
                pendingSonarCenter = null,
                pendingDefenderPlayerId = opponent,
                sequenceNumber = nextSeq,
                lastEventLogicalMs = maxOf(st.lastEventLogicalMs, cmd.nowLogicalMs),
                lastEvent = BattleshipEventRecord(
                    sequenceNumber = nextSeq,
                    actorPlayerId = actor,
                    targetPlayerId = opponent,
                    summaryFa = summary
                )
            )
            return GameTransitionOutcome.Applied(summary)
        }

        val resolution = BattleshipRulesEngine.resolveSalvo(
            gridSize = st.gridSize,
            board = oppBoard,
            targets = distinctTargets,
            noAdjacentShips = st.config.noAdjacentShips
        )
        val nextBoards = st.boards.toMutableMap().apply { put(opponent, resolution.updatedBoard) }
        val isWin = BattleshipRulesEngine.isFleetDestroyed(st.config, resolution.updatedBoard)
        val hits = resolution.outcomes.count { it.outcome == BattleshipShotOutcome.HIT || it.outcome == BattleshipShotOutcome.SUNK }
        val sunkNames = resolution.outcomes.mapNotNull { it.sunkShipType?.titleFa }
        val nextSeq = st.sequenceNumber + 1L

        val summary = when {
            isWin -> "رگبار نهایی! تمام ناوگان حریف غرق شد!"
            sunkNames.isNotEmpty() ->
                "رگبار ${PersianDigits.format(hits)} اصابت و غرق شدن ${sunkNames.joinToString(" و ")}!"
            hits > 0 -> "رگبار ${PersianDigits.format(distinctTargets.size)} تایی: ${PersianDigits.format(hits)} اصابت موفق!"
            else -> "تمام ${PersianDigits.format(distinctTargets.size)} شلیک رگبار به آب خورد."
        }

        val event = BattleshipEventRecord(
            sequenceNumber = nextSeq,
            actorPlayerId = actor,
            targetPlayerId = opponent,
            shots = resolution.outcomes,
            bonusTurnGranted = false,
            summaryFa = summary
        )

        internalState = if (isWin) {
            finishState(
                base = st.copy(boards = nextBoards, sequenceNumber = nextSeq, lastEvent = event),
                winnerId = actor,
                reasonFa = "تمام ناوگان حریف با رگبار غرق شد!",
                nowLogicalMs = cmd.nowLogicalMs
            )
        } else {
            st.copy(
                boards = nextBoards,
                activePlayerId = opponent,
                sequenceNumber = nextSeq,
                turnNumber = st.turnNumber + 1,
                lastEvent = event,
                lastEventLogicalMs = maxOf(st.lastEventLogicalMs, cmd.nowLogicalMs)
            )
        }
        return GameTransitionOutcome.Applied(summary)
    }

    private fun handleUseSonar(
        actor: PlayerId,
        cmd: BattleshipCommand.UseSonar
    ): GameTransitionOutcome {
        val st = internalState
        if (st.phase != BattleshipPhase.BATTLE) {
            return GameTransitionOutcome.Rejected("اسکن رادار فقط در مرحله نبرد مجاز است.")
        }
        if (st.config.variant.sonarCharges <= 0) {
            return GameTransitionOutcome.Rejected("رادار سونار در این گونه بازی غیرفعال است.")
        }
        if (st.activePlayerId != actor) {
            return GameTransitionOutcome.Rejected("در حال حاضر نوبت شما نیست.")
        }
        val actorBoard = st.boardOf(actor)
        if (actorBoard.sonarChargesRemaining <= 0) {
            return GameTransitionOutcome.Rejected("شارژ رادار سونار شما تمام شده است.")
        }
        val center = GridCell(cmd.centerRow, cmd.centerCol)
        if (!center.isInBounds(st.gridSize)) {
            return GameTransitionOutcome.Rejected("مرکز اسکن رادار نامعتبر است.")
        }
        val opponent = st.opponentOf(actor)
            ?: return GameTransitionOutcome.Rejected("حریف یافت نشد.")
        if (st.pendingDefenderPlayerId != null) {
            return GameTransitionOutcome.Rejected("در انتظار پاسخ مدافع به درخواست قبلی هستیم.")
        }
        val oppBoard = st.boardOf(opponent)
        if (oppBoard.fleetCommitmentHash != null && oppBoard.ships.isEmpty()) {
            val nextBoards = st.boards.toMutableMap().apply {
                put(actor, actorBoard.copy(sonarChargesRemaining = actorBoard.sonarChargesRemaining - 1))
            }
            val nextSeq = st.sequenceNumber + 1L
            val summary = "درخواست سونار اطراف ${center.coordLabelFa(st.gridSize)} ثبت شد."
            internalState = st.copy(
                boards = nextBoards,
                pendingShotCell = null,
                pendingSalvoCells = emptyList(),
                pendingSonarCenter = center,
                pendingDefenderPlayerId = opponent,
                sequenceNumber = nextSeq,
                lastEventLogicalMs = maxOf(st.lastEventLogicalMs, cmd.nowLogicalMs),
                lastEvent = BattleshipEventRecord(
                    sequenceNumber = nextSeq,
                    actorPlayerId = actor,
                    targetPlayerId = opponent,
                    summaryFa = summary
                )
            )
            return GameTransitionOutcome.Applied(summary)
        }
        val ping = BattleshipRulesEngine.computeSonarPing(
            gridSize = st.gridSize,
            defenderBoard = oppBoard,
            centerRow = cmd.centerRow,
            centerCol = cmd.centerCol,
            turnNumber = st.turnNumber
        )

        val nextBoards = st.boards.toMutableMap().apply {
            put(actor, actorBoard.copy(sonarChargesRemaining = actorBoard.sonarChargesRemaining - 1))
            put(opponent, oppBoard.copy(sonarPings = oppBoard.sonarPings + ping))
        }
        val nextSeq = st.sequenceNumber + 1L
        val summary = "سونار اطراف ${center.coordLabelFa(st.gridSize)}: ${PersianDigits.format(ping.detectedShipCells)} خانه دارای کشتی شناسایی شد."

        internalState = st.copy(
            boards = nextBoards,
            sequenceNumber = nextSeq,
            lastEventLogicalMs = maxOf(st.lastEventLogicalMs, cmd.nowLogicalMs),
            lastEvent = BattleshipEventRecord(
                sequenceNumber = nextSeq,
                actorPlayerId = actor,
                targetPlayerId = opponent,
                sonarPing = ping,
                bonusTurnGranted = false,
                summaryFa = summary
            )
        )
        return GameTransitionOutcome.Applied(summary)
    }

    private fun handleCommitPlacement(
        actor: PlayerId,
        cmd: BattleshipCommand.CommitPlacement
    ): GameTransitionOutcome {
        val st = internalState
        if (st.phase != BattleshipPhase.PLACEMENT) {
            return GameTransitionOutcome.Rejected("مرحله چیدمان کشتی‌ها به پایان رسیده است.")
        }
        if (cmd.commitmentHash.size != com.example.game.core.HiddenStateCommitHelper.HASH_SIZE_BYTES) {
            return GameTransitionOutcome.Rejected("هش تعهد ناوگان نامعتبر است.")
        }
        val currentBoard = st.boardOf(actor)
        if (currentBoard.isReady) {
            return GameTransitionOutcome.Rejected("تعهد ناوگان شما قبلاً ثبت و قفل شده است.")
        }
        val updatedBoard = currentBoard.copy(
            ships = emptyList(),
            fleetCommitmentHash = cmd.commitmentHash.copyOf(),
            isReady = true
        )
        val nextBoards = st.boards.toMutableMap().apply { put(actor, updatedBoard) }
        val bothReady = nextBoards[st.playerOneId]?.isReady == true && nextBoards[st.playerTwoId]?.isReady == true
        val nextPhase = if (bothReady) BattleshipPhase.BATTLE else BattleshipPhase.PLACEMENT
        val nextSeq = st.sequenceNumber + 1L
        val summary = if (bothReady) {
            "هر دو تعهد رمزنگاری‌شده ناوگان ثبت شد؛ نبرد آغاز شد!"
        } else {
            "${st.displayNameOf(actor)} تعهد رمزنگاری‌شده ناوگان خود را ثبت کرد."
        }
        internalState = st.copy(
            phase = nextPhase,
            boards = nextBoards,
            isCommitRevealMode = true,
            sequenceNumber = nextSeq,
            lastEventLogicalMs = maxOf(st.lastEventLogicalMs, cmd.nowLogicalMs),
            lastEvent = BattleshipEventRecord(
                sequenceNumber = nextSeq,
                actorPlayerId = actor,
                targetPlayerId = st.opponentOf(actor) ?: actor,
                summaryFa = summary
            )
        )
        return GameTransitionOutcome.Applied(summary)
    }

    private fun handleRespondShot(
        defender: PlayerId,
        cmd: BattleshipCommand.RespondShot
    ): GameTransitionOutcome {
        val st = internalState
        if (st.phase != BattleshipPhase.BATTLE) {
            return GameTransitionOutcome.Rejected("در مرحله نبرد نیستیم.")
        }
        if (st.pendingDefenderPlayerId != defender) {
            return GameTransitionOutcome.Rejected("فقط مدافع مجاز به پاسخ این شلیک است.")
        }
        val expectedCells = when {
            st.pendingShotCell != null -> listOf(st.pendingShotCell)
            st.pendingSalvoCells.isNotEmpty() -> st.pendingSalvoCells
            else -> return GameTransitionOutcome.Rejected("شلیک منتظر پاسخی وجود ندارد.")
        }
        if (cmd.outcomes.map { it.cell } != expectedCells) {
            return GameTransitionOutcome.Rejected("مختصات پاسخ با شلیک در انتظار مطابقت ندارد.")
        }
        val attacker = st.opponentOf(defender) ?: return GameTransitionOutcome.Rejected("مهاجم یافت نشد.")
        val defBoard = st.boardOf(defender)
        val newShots = defBoard.incomingShots.toMutableMap()
        val newSunkShips = defBoard.sunkShips.toMutableList()
        val sunkByTypeAvailable = cmd.sunkShips.toMutableList()

        for (entry in cmd.outcomes) {
            val idx = entry.cell.toIndex(st.gridSize)
            when (entry.outcome) {
                BattleshipShotOutcome.MISS -> newShots[idx] = CellShotState.MISS
                BattleshipShotOutcome.HIT -> newShots[idx] = CellShotState.HIT
                BattleshipShotOutcome.SUNK -> {
                    val shipType = entry.sunkShipType
                        ?: return GameTransitionOutcome.Rejected("نوع کشتی غرق‌شده الزامی است.")
                    val matchedShip = sunkByTypeAvailable.firstOrNull { it.type == shipType && it.occupies(entry.cell) }
                        ?: return GameTransitionOutcome.Rejected("مختصات کشتی غرق‌شده در پاسخ یافت نشد.")
                    sunkByTypeAvailable.remove(matchedShip)
                    if (!matchedShip.isInBounds(st.gridSize)) {
                        return GameTransitionOutcome.Rejected("کشتی غرق‌شده خارج از محدوده است.")
                    }
                    if (newSunkShips.none { it.id == matchedShip.id }) {
                        newSunkShips += matchedShip
                    }
                    for (c in matchedShip.cells()) {
                        newShots[c.toIndex(st.gridSize)] = CellShotState.SUNK
                    }
                    if (st.config.noAdjacentShips) {
                        for (c in matchedShip.cells()) {
                            for (dr in -1..1) {
                                for (dc in -1..1) {
                                    val neighbor = GridCell(c.row + dr, c.col + dc)
                                    if (neighbor.isInBounds(st.gridSize)) {
                                        val nIdx = neighbor.toIndex(st.gridSize)
                                        if ((newShots[nIdx] ?: CellShotState.UNKNOWN) == CellShotState.UNKNOWN) {
                                            newShots[nIdx] = CellShotState.CLEARED
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                else -> return GameTransitionOutcome.Rejected("نتیجه شلیک نامعتبر است.")
            }
        }
        val updatedDefBoard = defBoard.copy(
            incomingShots = newShots,
            sunkShips = newSunkShips
        )
        val nextBoards = st.boards.toMutableMap().apply { put(defender, updatedDefBoard) }
        val nextHistory = st.shotHistoryByDefender.toMutableMap().apply {
            put(defender, (get(defender).orEmpty() + cmd.outcomes))
        }
        val isWin = BattleshipRulesEngine.isFleetDestroyed(st.config, updatedDefBoard)
        val anyHitOrSunk = cmd.outcomes.any { it.outcome == BattleshipShotOutcome.HIT || it.outcome == BattleshipShotOutcome.SUNK }
        val bonusTurn = !isWin && !st.config.variant.isSalvo && anyHitOrSunk
        val nextActive = if (isWin || bonusTurn) attacker else defender
        val nextTurn = if (bonusTurn || isWin) st.turnNumber else st.turnNumber + 1
        val nextSeq = st.sequenceNumber + 1L
        val summary = when {
            isWin -> "تمام ناوگان حریف غرق شد! در انتظار افشای رمزنگاری‌شده ناوگان."
            anyHitOrSunk -> "اصابت تأیید شد!"
            else -> "شلیک به آب خورد."
        }
        val event = BattleshipEventRecord(
            sequenceNumber = nextSeq,
            actorPlayerId = attacker,
            targetPlayerId = defender,
            shots = cmd.outcomes,
            bonusTurnGranted = bonusTurn,
            summaryFa = summary
        )
        val base = st.copy(
            boards = nextBoards,
            pendingShotCell = null,
            pendingSalvoCells = emptyList(),
            pendingSonarCenter = null,
            pendingDefenderPlayerId = null,
            shotHistoryByDefender = nextHistory,
            activePlayerId = nextActive,
            sequenceNumber = nextSeq,
            turnNumber = nextTurn,
            lastEvent = event,
            lastEventLogicalMs = maxOf(st.lastEventLogicalMs, cmd.nowLogicalMs)
        )
        internalState = if (isWin) {
            finishState(base, attacker, "تمام ناوگان حریف غرق شد!", cmd.nowLogicalMs)
        } else {
            base
        }
        return GameTransitionOutcome.Applied(summary)
    }

    private fun handleRespondSonar(
        defender: PlayerId,
        cmd: BattleshipCommand.RespondSonar
    ): GameTransitionOutcome {
        val st = internalState
        if (st.phase != BattleshipPhase.BATTLE) {
            return GameTransitionOutcome.Rejected("در مرحله نبرد نیستیم.")
        }
        if (st.pendingDefenderPlayerId != defender || st.pendingSonarCenter == null) {
            return GameTransitionOutcome.Rejected("درخواست سونار منتظر پاسخی وجود ندارد.")
        }
        val attacker = st.opponentOf(defender) ?: return GameTransitionOutcome.Rejected("مهاجم یافت نشد.")
        val center = st.pendingSonarCenter
        val defBoard = st.boardOf(defender)
        val shotCountAtPing = st.shotHistoryByDefender[defender].orEmpty().size
        val ping = SonarPingResult(
            centerRow = center.row,
            centerCol = center.col,
            detectedShipCells = cmd.detectedShipCells,
            turnNumber = st.turnNumber,
            shotCountBeforePing = shotCountAtPing
        )
        val nextBoards = st.boards.toMutableMap().apply {
            put(defender, defBoard.copy(sonarPings = defBoard.sonarPings + ping))
        }
        val nextSonarHist = st.sonarHistoryByDefender.toMutableMap().apply {
            put(defender, get(defender).orEmpty() + ping)
        }
        val nextSeq = st.sequenceNumber + 1L
        val summary = "سونار اطراف ${center.coordLabelFa(st.gridSize)}: ${PersianDigits.format(ping.detectedShipCells)} خانه دارای کشتی شناسایی شد."
        internalState = st.copy(
            boards = nextBoards,
            pendingSonarCenter = null,
            pendingDefenderPlayerId = null,
            sonarHistoryByDefender = nextSonarHist,
            sequenceNumber = nextSeq,
            lastEventLogicalMs = maxOf(st.lastEventLogicalMs, cmd.nowLogicalMs),
            lastEvent = BattleshipEventRecord(
                sequenceNumber = nextSeq,
                actorPlayerId = attacker,
                targetPlayerId = defender,
                sonarPing = ping,
                bonusTurnGranted = false,
                summaryFa = summary
            )
        )
        return GameTransitionOutcome.Applied(summary)
    }

    private fun handleRevealFleet(
        context: GameSessionContext,
        actor: PlayerId,
        cmd: BattleshipCommand.RevealFleet
    ): GameTransitionOutcome {
        val st = internalState
        if (st.phase != BattleshipPhase.MATCH_FINISHED) {
            return GameTransitionOutcome.Rejected("افشای ناوگان فقط پس از پایان مسابقه مجاز است.")
        }
        val board = st.boardOf(actor)
        val expectedHash = board.fleetCommitmentHash
            ?: return GameTransitionOutcome.Rejected("این ناوگان تعهد رمزنگاری‌شده ندارد.")
        if (board.revealedShipsVerified != null) {
            return GameTransitionOutcome.Rejected("ناوگان قبلاً بررسی شده است.")
        }
        val commitOk = com.example.game.core.HiddenStateCommitHelper.verifyScopedCommitment(
            expectedHash = expectedHash,
            roomId = context.roomId,
            gameId = gameId,
            matchId = st.matchId,
            roundNumber = 1,
            playerId = actor,
            payload = BattleshipRulesEngine.encodeCanonicalFleet(cmd.ships),
            salt = cmd.salt
        )
        val historyError = if (commitOk) {
            BattleshipRulesEngine.verifyRevealedFleetAgainstHistory(
                config = st.config,
                revealedShips = cmd.ships,
                shotHistory = st.shotHistoryByDefender[actor].orEmpty(),
                sonarHistory = st.sonarHistoryByDefender[actor].orEmpty()
            )
        } else {
            "FLEET_COMMITMENT_MISMATCH"
        }
        if (historyError != null) {
            val opponent = st.opponentOf(actor)
            val flagged = board.copy(revealedShipsVerified = false, cheatingDetected = true)
            val nextBoards = st.boards.toMutableMap().apply { put(actor, flagged) }
            val nextState = st.copy(
                boards = nextBoards,
                sequenceNumber = st.sequenceNumber + 1L,
                lastEventLogicalMs = maxOf(st.lastEventLogicalMs, cmd.nowLogicalMs)
            )
            internalState = if (opponent != null && !st.boardOf(opponent).cheatingDetected) {
                finishState(nextState, opponent, "تقلب در ناوگان حریف شناسایی شد ($historyError)!", cmd.nowLogicalMs)
            } else {
                nextState.copy(finishReasonFa = "تقلب شناسایی شد: $historyError")
            }
            return GameTransitionOutcome.Rejected("CHEATING_DETECTED:$historyError")
        }
        val verifiedBoard = board.copy(
            ships = cmd.ships.sortedBy { it.id },
            revealedShipsVerified = true
        )
        val nextBoards = st.boards.toMutableMap().apply { put(actor, verifiedBoard) }
        internalState = st.copy(
            boards = nextBoards,
            sequenceNumber = st.sequenceNumber + 1L,
            lastEventLogicalMs = maxOf(st.lastEventLogicalMs, cmd.nowLogicalMs)
        )
        return GameTransitionOutcome.Applied("ناوگان با موفقیت راستی‌آزمایی شد.")
    }

    private fun handleResign(actor: PlayerId, nowLogicalMs: Long): GameTransitionOutcome {
        val st = internalState
        val winner = st.opponentOf(actor)
            ?: return GameTransitionOutcome.Rejected("حریف یافت نشد.")
        val summary = "${st.displayNameOf(actor)} تسلیم شد؛ ${st.displayNameOf(winner)} پیروز نبرد شد."
        internalState = finishState(
            base = st.copy(sequenceNumber = st.sequenceNumber + 1L),
            winnerId = winner,
            reasonFa = summary,
            nowLogicalMs = nowLogicalMs
        )
        return GameTransitionOutcome.Applied(summary)
    }

    override fun onParticipantStatusChanged(
        context: GameSessionContext,
        playerId: PlayerId,
        newStatus: ParticipantStatus
    ): GameTransitionOutcome? {
        val st = internalState
        if (st.phase == BattleshipPhase.MATCH_FINISHED) return null
        if (!st.isParticipant(playerId)) return null
        if (newStatus == ParticipantStatus.LEFT || newStatus == ParticipantStatus.KICKED) {
            val winner = st.opponentOf(playerId) ?: return null
            val reason = "${st.displayNameOf(playerId)} بازی را ترک کرد."
            internalState = finishState(st, winner, reason, st.lastEventLogicalMs + 1L)
            return GameTransitionOutcome.Applied(reason)
        }
        return null
    }

    override fun onEarlyTermination(context: GameSessionContext): GameTransitionOutcome {
        val st = internalState
        if (st.phase == BattleshipPhase.MATCH_FINISHED) {
            return GameTransitionOutcome.Applied("مسابقه قبلاً به پایان رسیده است.")
        }
        val p1Remaining = st.remainingAliveShips(st.playerOneId)
        val p2Remaining = st.remainingAliveShips(st.playerTwoId)
        val winner = when {
            p1Remaining > p2Remaining -> st.playerOneId
            p2Remaining > p1Remaining -> st.playerTwoId
            else -> st.playerOneId
        }
        val reason = "مسابقه زودهنگام پایان یافت."
        internalState = finishState(st, winner, reason, st.lastEventLogicalMs + 1L)
        return GameTransitionOutcome.Applied(reason)
    }

    private fun finishState(
        base: BattleshipMatchState,
        winnerId: PlayerId,
        reasonFa: String,
        nowLogicalMs: Long
    ): BattleshipMatchState {
        val loserId = base.opponentOf(winnerId)
        val winnerScore = base.remainingAliveShips(winnerId) * 100 +
            (loserId?.let { base.boardOf(it).sunkShips.size * 50 } ?: 0)
        val loserScore = (loserId?.let { base.remainingAliveShips(it) * 100 } ?: 0) +
            base.boardOf(winnerId).sunkShips.size * 50
        val standings = buildList {
            add(PlayerMatchStanding(winnerId, winnerScore, 1))
            if (loserId != null) {
                add(PlayerMatchStanding(loserId, loserScore, 2))
            }
        }
        return base.copy(
            phase = BattleshipPhase.MATCH_FINISHED,
            winnerPlayerId = winnerId,
            finishReasonFa = reasonFa,
            standings = standings,
            lastEventLogicalMs = maxOf(base.lastEventLogicalMs, nowLogicalMs)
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
            val candidate = PlayerId(raw.substring(idx + marker.length).substringBefore("|"))
            if (internalState.isParticipant(candidate)) candidate else null
        } else {
            null
        }
        val proposer = context.proposerPlayerId
        if (proposer != null) {
            return when {
                parsed != null && com.example.game.bot.BotPlayerCatalog.isBotPlayerId(parsed) -> parsed
                parsed != null && parsed != proposer -> null
                internalState.isParticipant(proposer) -> proposer
                else -> null
            }
        }
        return parsed
    }

    companion object {
        private fun deriveSeed(bytes: ByteArray): Long {
            if (bytes.isEmpty()) return 0x4253_4849_5000_0001L
            val padded = ByteArray(8)
            for (i in bytes.indices) {
                padded[i % 8] = (padded[i % 8].toInt() xor bytes[i].toInt()).toByte()
            }
            return ByteBuffer.wrap(padded).long
        }
    }
}
