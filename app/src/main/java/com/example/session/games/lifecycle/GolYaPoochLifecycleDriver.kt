package com.example.session.games.lifecycle

import com.example.game.bot.BotPlayerCatalog
import com.example.game.core.HiddenStateCommitHelper
import com.example.game.golyapooch.GolYaPoochBotAi
import com.example.game.golyapooch.GolYaPoochBotGuessAction
import com.example.game.golyapooch.GolYaPoochCommand
import com.example.game.golyapooch.GolYaPoochMatchState
import com.example.game.golyapooch.GolYaPoochPhase
import com.example.game.golyapooch.GolYaPoochRulesEngine
import com.example.game.golyapooch.GolYaPoochWireCodec
import com.example.governance.PlayerId
import com.example.governance.RoomId
import com.example.governance.RoomPhase
import com.example.raft.model.ActionId
import com.example.raft.model.VersionedPayloadEnvelope
import com.example.session.games.SessionBotCoordinator
import com.example.ui.motion.GamePacingConfig
import kotlin.random.Random

/**
 * درایور چرخه حیات «گل یا پوچ» برای هماهنگی حرکات ربات‌ها و پیشرفت روان راندها در شبکه محلی (LAN).
 */
internal class GolYaPoochLifecycleDriver(
    private val botCoordinator: SessionBotCoordinator
) {
    private var lastObservedMatchKey: String? = null
    private val secretBotGolByRound = LinkedHashMap<String, Pair<Int, ByteArray>>()

    fun drive(
        roomId: RoomId,
        roomPhase: RoomPhase,
        completedMatchCount: Int,
        state: GolYaPoochMatchState?,
        isLeaderWithCommittedNoOp: Boolean,
        nowMs: Long,
        isActionPendingOrApplied: (ActionId) -> Boolean,
        enqueueCommand: (ActionId, VersionedPayloadEnvelope) -> Unit,
        onBotEmoteEvent: (
            eventKey: String,
            botPlayerId: PlayerId,
            candidateEmoteIds: List<String>,
            nowMs: Long
        ) -> Unit
    ) {
        if (state == null || roomPhase != RoomPhase.IN_MATCH || state.phase == GolYaPoochPhase.MATCH_FINISHED) {
            return
        }
        if (!isLeaderWithCommittedNoOp) return

        val matchKey = "${roomId.value}:$completedMatchCount"
        lastObservedMatchKey = matchKey
        val logicalMs = maxOf(state.lastEventLogicalMs + 1L, nowMs)

        when (state.phase) {
            GolYaPoochPhase.HIDING -> {
                val botHider = state.hiderPlayerId.takeIf { BotPlayerCatalog.isBotPlayerId(it) } ?: return
                val turnKey = "gp-hide:$matchKey:r${state.roundNumber}:s${state.sequenceNumber}"
                if (!botCoordinator.isTurnReady(turnKey, nowMs) {
                        GamePacingConfig.botBaseThinkDelayMs(botCoordinator.currentAnimationSpeed())
                    }
                ) return
                val actionId = ActionId(
                    "gp-hide-${roomId.value}-m$completedMatchCount-s${state.sequenceNumber}-actor:${botHider.value}|"
                )
                if (isActionPendingOrApplied(actionId)) return
                val safe = state.redactedForViewer(botHider)
                val handIdx = GolYaPoochBotAi.chooseHideHand(
                    redactedState = safe,
                    botPlayerId = botHider,
                    difficulty = botCoordinator.currentBotDifficulty(),
                    rng = Random(turnKey.hashCode().toLong())
                )
                val salt = HiddenStateCommitHelper.generateSalt()
                val commitment = GolYaPoochRulesEngine.buildGolCommitment(
                    roomId = roomId,
                    matchId = state.matchId,
                    roundNumber = state.roundNumber,
                    hiderPlayerId = botHider,
                    handIndex = handIdx,
                    isShahGol = state.isShahGolSituation,
                    salt = salt
                )
                secretBotGolByRound["$matchKey:r${state.roundNumber}:${botHider.value}"] = handIdx to salt
                enqueueCommand(actionId, GolYaPoochWireCodec.encodeToEnvelope(GolYaPoochCommand.CommitHideGol(commitment, logicalMs)))
            }

            GolYaPoochPhase.AWAITING_REVEAL -> {
                val botHider = state.hiderPlayerId.takeIf { BotPlayerCatalog.isBotPlayerId(it) } ?: run {
                    if (nowMs >= state.revealDeadlineLogicalMs && state.revealDeadlineLogicalMs > 0L) {
                        val leaderActor = state.seatOrder.firstOrNull() ?: return
                        val forfeitId = ActionId("gp-forfeit-${roomId.value}-m$completedMatchCount-s${state.sequenceNumber}-actor:${leaderActor.value}|")
                        if (!isActionPendingOrApplied(forfeitId)) {
                            enqueueCommand(forfeitId, GolYaPoochWireCodec.encodeToEnvelope(GolYaPoochCommand.ForfeitUnrevealedGol(logicalMs)))
                        }
                    }
                    return
                }
                val secret = secretBotGolByRound["$matchKey:r${state.roundNumber}:${botHider.value}"] ?: return
                val revId = ActionId("gp-rev-${roomId.value}-m$completedMatchCount-s${state.sequenceNumber}-actor:${botHider.value}|")
                if (isActionPendingOrApplied(revId)) return
                enqueueCommand(
                    revId,
                    GolYaPoochWireCodec.encodeToEnvelope(
                        GolYaPoochCommand.RevealGol(secret.first, state.isShahGolSituation, secret.second, logicalMs)
                    )
                )
            }

            GolYaPoochPhase.AWAITING_POOCH_CHECK -> {
                val botHider = state.hiderPlayerId.takeIf { BotPlayerCatalog.isBotPlayerId(it) } ?: run {
                    if (nowMs >= state.revealDeadlineLogicalMs && state.revealDeadlineLogicalMs > 0L) {
                        val leaderActor = state.seatOrder.firstOrNull() ?: return
                        val forfeitId = ActionId("gp-forfeit-${roomId.value}-m$completedMatchCount-s${state.sequenceNumber}-actor:${leaderActor.value}|")
                        if (!isActionPendingOrApplied(forfeitId)) {
                            enqueueCommand(forfeitId, GolYaPoochWireCodec.encodeToEnvelope(GolYaPoochCommand.ForfeitUnrevealedGol(logicalMs)))
                        }
                    }
                    return
                }
                val pendingIdx = state.pendingPoochHandIndex ?: return
                val secret = secretBotGolByRound["$matchKey:r${state.roundNumber}:${botHider.value}"] ?: return
                val chkId = ActionId("gp-pchk-${roomId.value}-m$completedMatchCount-s${state.sequenceNumber}-actor:${botHider.value}|")
                if (isActionPendingOrApplied(chkId)) return
                val containsGol = secret.first == pendingIdx
                enqueueCommand(
                    chkId,
                    GolYaPoochWireCodec.encodeToEnvelope(
                        GolYaPoochCommand.RespondPoochCheck(
                            handIndex = pendingIdx,
                            containsGol = containsGol,
                            isShahGol = state.isShahGolSituation,
                            saltIfGol = if (containsGol) secret.second else null,
                            nowLogicalMs = logicalMs
                        )
                    )
                )
            }

            GolYaPoochPhase.GUESSING -> {
                val botGuesser = state.guesserPlayerId.takeIf { BotPlayerCatalog.isBotPlayerId(it) } ?: return
                val turnKey = "gp-guess:$matchKey:r${state.roundNumber}:s${state.sequenceNumber}"
                if (!botCoordinator.isTurnReady(turnKey, nowMs) {
                        GamePacingConfig.botBaseThinkDelayMs(botCoordinator.currentAnimationSpeed())
                    }
                ) return
                val actionId = ActionId(
                    "gp-guess-${roomId.value}-m$completedMatchCount-s${state.sequenceNumber}-actor:${botGuesser.value}|"
                )
                if (isActionPendingOrApplied(actionId)) return
                // امنیت ضدتقلب: ربات حدس‌زننده صرفاً نمای سانسورشده بدون `hiddenGolHandIndex` دریافت می‌کند!
                val safe = state.redactedForViewer(botGuesser)
                val cmd = when (
                    val action = GolYaPoochBotAi.chooseGuessAction(
                        redactedState = safe,
                        botPlayerId = botGuesser,
                        difficulty = botCoordinator.currentBotDifficulty(),
                        rng = Random(turnKey.hashCode().toLong())
                    )
                ) {
                    is GolYaPoochBotGuessAction.GuessGol -> {
                        if (action.useTakZarb) {
                            onBotEmoteEvent("gp-emote:$matchKey:s${state.sequenceNumber}", botGuesser, listOf("fire", "cool"), nowMs)
                        }
                        GolYaPoochCommand.GuessGol(action.handIndex, action.useTakZarb, logicalMs)
                    }
                    is GolYaPoochBotGuessAction.EliminatePooch ->
                        GolYaPoochCommand.EliminatePooch(action.handIndex, logicalMs)
                }
                enqueueCommand(actionId, GolYaPoochWireCodec.encodeToEnvelope(cmd))
            }

            GolYaPoochPhase.REVEAL -> {
                val revealKey = "gp-next:$matchKey:s${state.sequenceNumber}"
                if (!botCoordinator.isTurnReady(revealKey, nowMs) {
                        if (GamePacingConfig.instantForTests) 0L else 2_400L
                    }
                ) return
                val leaderActor = state.seatOrder.firstOrNull() ?: return
                val actionId = ActionId(
                    "gp-next-${roomId.value}-m$completedMatchCount-s${state.sequenceNumber}-actor:${leaderActor.value}|"
                )
                if (isActionPendingOrApplied(actionId)) return
                enqueueCommand(actionId, GolYaPoochWireCodec.encodeToEnvelope(GolYaPoochCommand.NextRound(logicalMs)))
            }

            GolYaPoochPhase.MATCH_FINISHED -> Unit
        }
    }

    fun reset() {
        lastObservedMatchKey = null
        secretBotGolByRound.clear()
    }
}
