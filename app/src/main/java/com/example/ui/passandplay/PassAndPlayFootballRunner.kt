package com.example.ui.passandplay

import com.example.domain.model.BotDifficulty
import com.example.game.core.GameParticipantSnapshot
import com.example.game.core.GameTransitionOutcome
import com.example.game.football.FootballBotAi
import com.example.game.football.FootballCommand
import com.example.game.football.FootballMatchState
import com.example.game.football.FootballPhase
import com.example.game.football.FootballRulesConfig
import com.example.game.football.FootballStateMachine
import com.example.governance.PlayerId
import kotlin.random.Random

/**
 * اجرای آفلاین دو نفره روی یک گوشی (Pass-and-Play بدون پرده حریم خصوصی)
 * و تک‌نفره با هوش مصنوعی (Solo-AI) برای بازی #۱۹: «فوتبال انگشتی».
 */
internal class PassAndPlayFootballRunner(
    participantsList: List<GameParticipantSnapshot>,
    matchSeed: ByteArray,
    private val orderedPlayerIds: List<PlayerId>,
    val rulesConfig: FootballRulesConfig = FootballRulesConfig(),
    val botPlayerIds: Set<PlayerId> = emptySet(),
    val botDifficulty: BotDifficulty = BotDifficulty.MEDIUM,
    private val onOutcome: (GameTransitionOutcome) -> Unit
) {
    private val sm = FootballStateMachine(
        config = rulesConfig,
        initialParticipants = participantsList,
        matchSeed = matchSeed,
        matchId = if (botPlayerIds.isNotEmpty()) "solo-football" else "pnp-football"
    )

    val state: FootballMatchState
        get() = sm.state

    val isSoloMode: Boolean
        get() = botPlayerIds.isNotEmpty()

    val humanPlayerId: PlayerId?
        get() = if (isSoloMode) orderedPlayerIds.firstOrNull { it !in botPlayerIds } else null

    /**
     * هیچ پرده حریم خصوصی لازم نیست: هر دو بازیکن زمین زنده را می‌بینند
     * و به‌نوبت مهره‌های خود را از پایین/بالا شوت می‌کنند!
     */
    fun computeRouting(): PassAndPlayRunnerRouting {
        val st = sm.state
        if (st.phase == FootballPhase.MATCH_FINISHED) {
            return PassAndPlayRunnerRouting(
                activePlayerId = st.winnerPlayerId ?: st.activePlayerId,
                pendingPrivacyPlayerId = null,
                secretContextKey = null,
                modeLabelFa = "پایان مسابقه",
                isMatchFinished = true
            )
        }
        val activeId = st.activePlayerId
        val isBot = activeId in botPlayerIds
        return PassAndPlayRunnerRouting(
            activePlayerId = activeId,
            pendingPrivacyPlayerId = null,
            secretContextKey = null,
            modeLabelFa = when {
                isBot -> "ربات در حال نشانه گرفتن..."
                st.isKickoffTurn -> "ضربه شروع"
                st.isGoldenGoal -> "گل طلایی"
                else -> "نوبت شوت"
            },
            isMatchFinished = false
        )
    }

    fun flickShot(capIndex: Int, quantizedVx: Int, quantizedVy: Int): Boolean {
        val actor = sm.state.activePlayerId
        val outcome = sm.applyCommandForActor(
            actorPlayerId = actor,
            command = FootballCommand.FlickShot(
                capIndex = capIndex,
                quantizedVx = quantizedVx,
                quantizedVy = quantizedVy,
                nowLogicalMs = sm.state.lastEventLogicalMs + 1L
            )
        )
        onOutcome(outcome)
        return outcome is GameTransitionOutcome.Applied
    }

    fun tickClock(deltaMs: Long): Boolean = sm.tickClock(deltaMs)

    fun resign() {
        val st = sm.state
        val actor = if (isSoloMode) humanPlayerId ?: st.activePlayerId else st.activePlayerId
        onOutcome(
            sm.applyCommandForActor(
                actorPlayerId = actor,
                command = FootballCommand.Resign(st.lastEventLogicalMs + 1L)
            )
        )
    }

    fun computeBotShot(): com.example.game.football.FootballBotShot? {
        val st = sm.state
        if (st.phase != FootballPhase.PLAYING) return null
        val botId = st.activePlayerId.takeIf { it in botPlayerIds } ?: return null
        val botTeam = st.teamOf(botId) ?: return null
        val rng = Random(st.sequenceNumber * 131L xor botId.value.hashCode().toLong())
        return FootballBotAi.chooseShot(
            world = st.world,
            botTeam = botTeam,
            capsPerTeam = st.config.variant.capsPerTeam,
            isKickoffTurn = st.isKickoffTurn,
            difficulty = botDifficulty,
            rng = rng
        )
    }

    fun stepBotTurn(): Boolean {
        val shot = computeBotShot() ?: return false
        if (flickShot(shot.capIndex, shot.quantizedVx, shot.quantizedVy)) return true
        // Guaranteed safe fallback so the bot never stalls on a dead angle or rejected vector
        val st = sm.state
        val capsPerTeam = st.config.variant.capsPerTeam
        val team = st.teamOf(st.activePlayerId) ?: return false
        val fallbackCap = if (team == com.example.game.football.FootballTeam.BOTTOM_ONE) 0 else capsPerTeam
        val dirY = if (team == com.example.game.football.FootballTeam.BOTTOM_ONE) -600f else 600f
        val (qx, qy) = com.example.game.football.FootballPhysicsEngine.quantizeVelocity(320f, dirY)
        return flickShot(fallbackCap, qx, qy)
    }
}
