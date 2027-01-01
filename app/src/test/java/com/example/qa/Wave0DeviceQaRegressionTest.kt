package com.example.qa

import com.example.domain.model.BotDifficulty
import com.example.game.bot.BotPlayerCatalog
import com.example.game.football.FootballBotAi
import com.example.game.football.FootballConstants
import com.example.game.football.FootballPhysicsEngine
import com.example.game.football.FootballRulesConfig
import com.example.game.football.FootballTeam
import com.example.game.hokm.HokmConstants
import com.example.game.tajershahr.TajerShahrGamePlugin
import com.example.governance.GovernanceTransitionOutcome
import com.example.governance.LobbySettings
import com.example.governance.PlayerId
import com.example.governance.ReadyLockState
import com.example.governance.RoomGovernanceCommand
import com.example.governance.RoomGovernanceMode
import com.example.governance.RoomGovernanceStateMachine
import com.example.governance.RoomId
import com.example.governance.RoomPhase
import com.example.raft.model.RaftNodeId
import com.example.ui.home.SOLO_AI_GAME_OPTIONS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * Regression tests for Device QA Wave 0 (Real-device v1.6.0 bug sweep).
 */
class Wave0DeviceQaRegressionTest {

    @Test
    fun soloHostCanSeatReadyAndStartMatchWithBotsWithoutOriginMismatch() {
        val sm = RoomGovernanceStateMachine()
        val hostPlayer = PlayerId("human-host-1")
        val hostNode = RaftNodeId("human-host-1")
        val roomId = RoomId("solo-hokm-test")
        val bots = BotPlayerCatalog.catalog.take(3)

        var (state, createOutcome) = sm.reduce(
            current = sm.state,
            command = RoomGovernanceCommand.CreateRoom(
                roomId = roomId,
                mode = RoomGovernanceMode.PLAYER_HOST,
                creatorPlayerId = hostPlayer,
                creatorNodeId = hostNode,
                creatorDisplayName = "شما",
                settings = LobbySettings(
                    selectedGameId = HokmConstants.GAME_ID,
                    maxPlayers = 4,
                    minPlayersToStart = 4
                )
            ),
            originPeerId = hostNode.value
        )
        assertTrue(createOutcome is GovernanceTransitionOutcome.Applied)

        for (bot in bots) {
            val (next, joinOut) = sm.reduce(
                current = state,
                command = RoomGovernanceCommand.JoinRoom(
                    playerId = bot.playerId,
                    nodeId = bot.nodeId,
                    displayName = bot.displayNameFa
                ),
                originPeerId = hostNode.value
            )
            assertTrue("Expected bot join to succeed, got $joinOut", joinOut is GovernanceTransitionOutcome.Applied)
            state = next
        }

        // Still reject spoofing a human peer from the host's originPeerId
        val (_, humanSpoofOutcome) = sm.reduce(
            current = state,
            command = RoomGovernanceCommand.JoinRoom(
                playerId = PlayerId("human-other-2"),
                nodeId = RaftNodeId("human-other-2"),
                displayName = "متقلب"
            ),
            originPeerId = hostNode.value
        )
        assertEquals(GovernanceTransitionOutcome.Rejected("ORIGIN_PEER_MISMATCH"), humanSpoofOutcome)

        for (bot in bots) {
            val (next, readyOut) = sm.reduce(
                current = state,
                command = RoomGovernanceCommand.SetPlayerReady(playerId = bot.playerId, ready = true),
                originPeerId = hostNode.value
            )
            assertTrue("Expected bot ready to succeed, got $readyOut", readyOut is GovernanceTransitionOutcome.Applied)
            state = next
        }

        val (lockedState, hostReadyOut) = sm.reduce(
            current = state,
            command = RoomGovernanceCommand.SetPlayerReady(playerId = hostPlayer, ready = true),
            originPeerId = hostNode.value
        )
        assertTrue(hostReadyOut is GovernanceTransitionOutcome.Applied)
        assertEquals(ReadyLockState.LOCKED, lockedState.readyLockState)

        val (inMatchState, startOut) = sm.reduce(
            current = lockedState,
            command = RoomGovernanceCommand.StartMatch(actorPlayerId = hostPlayer),
            originPeerId = hostNode.value
        )
        assertTrue(startOut is GovernanceTransitionOutcome.Applied)
        assertEquals(RoomPhase.IN_MATCH, inMatchState.phase)
    }

    @Test
    fun botJoinWithMismatchedNodeIdIsStillRejected() {
        val sm = RoomGovernanceStateMachine()
        val hostPlayer = PlayerId("human-host-1")
        val hostNode = RaftNodeId("human-host-1")
        val (lobby, _) = sm.reduce(
            current = sm.state,
            command = RoomGovernanceCommand.CreateRoom(
                roomId = RoomId("solo-spoof-check"),
                mode = RoomGovernanceMode.PLAYER_HOST,
                creatorPlayerId = hostPlayer,
                creatorNodeId = hostNode,
                creatorDisplayName = "شما",
                settings = LobbySettings(selectedGameId = HokmConstants.GAME_ID, maxPlayers = 4, minPlayersToStart = 2)
            ),
            originPeerId = hostNode.value
        )

        val bot = BotPlayerCatalog.catalog.first()
        val (_, mismatch) = sm.reduce(
            current = lobby,
            command = RoomGovernanceCommand.JoinRoom(
                playerId = bot.playerId,
                nodeId = RaftNodeId("not-a-bot-node"),
                displayName = bot.displayNameFa
            ),
            originPeerId = hostNode.value
        )
        assertEquals(GovernanceTransitionOutcome.Rejected("ORIGIN_PEER_MISMATCH"), mismatch)
    }

    @Test
    fun footballBotProducesValidShotWhenBallIsNearTouchlines() {
        val rules = FootballRulesConfig()
        val baseWorld = FootballPhysicsEngine.createKickoffWorld(rules)
        listOf(35L, FootballConstants.PITCH_WIDTH.toLong() - 35L).forEach { edgeX ->
            val edgeWorld = baseWorld.copy(
                ball = baseWorld.ball.copy(
                    xFp = edgeX * FootballConstants.FP_SCALE,
                    yFp = FootballConstants.CENTER_Y.toLong() * FootballConstants.FP_SCALE,
                    vxFp = 0L,
                    vyFp = 0L
                )
            )
            val shot = FootballBotAi.chooseShot(
                world = edgeWorld,
                botTeam = FootballTeam.TOP_TWO,
                capsPerTeam = rules.variant.capsPerTeam,
                isKickoffTurn = false,
                difficulty = BotDifficulty.MEDIUM,
                rng = Random(42L)
            )
            assertTrue(
                "Bot must pick a valid shot magnitude near touchline x=$edgeX",
                FootballPhysicsEngine.isValidShotMagnitude(shot.quantizedVx, shot.quantizedVy)
            )
        }
    }

    @Test
    fun tajerShahrUsesPersianTitleEverywhere() {
        val plugin = TajerShahrGamePlugin()
        assertEquals("تاجر شهر", plugin.metadata.titleFa)
        val soloOpt = SOLO_AI_GAME_OPTIONS.first { it.gameId == plugin.metadata.id }
        assertEquals("تاجر شهر", soloOpt.titleFa)
    }
}
