package com.example.governance

import com.example.raft.model.PayloadEnvelopeCodec
import com.example.raft.model.PayloadEnvelopeCodecException
import com.example.raft.model.RaftNodeId
import com.example.raft.model.VersionedPayloadEnvelope
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class NextGameVoteTest {

    @Test
    fun governanceCodec_v2_roundTripsOpcodes15To17_andDecodesLegacyV1Frames() {
        val commands = listOf(
            RoomGovernanceCommand.ProposeNextGameVote(
                proposerId = PlayerId("p1"),
                voteId = "ngv-1",
                candidateGameIds = listOf("hokm", "chahar_barg", "uno", "spy"),
                nowLogicalMs = 123_456L
            ),
            RoomGovernanceCommand.CastNextGameVote(
                voterId = PlayerId("p2"),
                voteId = "ngv-1",
                selectedGameId = "chahar_barg",
                nowLogicalMs = 125_000L
            ),
            RoomGovernanceCommand.ResolveNextGameVote(
                voteId = "ngv-1",
                nowLogicalMs = 155_000L
            )
        )

        for (cmd in commands) {
            val env = RoomGovernanceCodec.encodeToEnvelope(cmd)
            assertEquals(RoomGovernanceCodec.SCHEMA_VERSION, env.schemaVersion)
            val wire = PayloadEnvelopeCodec.encode(env)
            val decoded = RoomGovernanceCodec.decodeFromEnvelope(PayloadEnvelopeCodec.decode(wire))
            assertEquals(cmd, decoded)
        }

        // Backward compatibility: v1 frame for an old opcode (SetPlayerReady = 8) still decodes
        val v1Cmd = RoomGovernanceCommand.SetPlayerReady(PlayerId("p1"), ready = true)
        val v2Payload = RoomGovernanceCodec.encodePayload(v1Cmd)
        val v1Payload = v2Payload.copyOf().also { bytes ->
            ByteBuffer.wrap(bytes, 4, 4).order(ByteOrder.BIG_ENDIAN).putInt(1)
        }
        val v1Env = VersionedPayloadEnvelope(
            schemaVersion = 1,
            contentType = VersionedPayloadEnvelope.CONTENT_TYPE_GOVERNANCE_COMMAND,
            payload = v1Payload
        )
        assertEquals(v1Cmd, RoomGovernanceCodec.decodeFromEnvelope(v1Env))

        // Reject unsupported schema version 3
        val v3Env = v1Env.copy(schemaVersion = 3)
        try {
            RoomGovernanceCodec.decodeFromEnvelope(v3Env)
            fail("Expected version 3 to be rejected")
        } catch (_: PayloadEnvelopeCodecException) {
            // expected
        }

        // Reject v2-only opcode encoded with schema version 1
        val proposeV2Payload = RoomGovernanceCodec.encodePayload(commands.first())
        val proposeDowngraded = proposeV2Payload.copyOf().also { bytes ->
            ByteBuffer.wrap(bytes, 4, 4).order(ByteOrder.BIG_ENDIAN).putInt(1)
        }
        try {
            RoomGovernanceCodec.decodePayload(proposeDowngraded)
            fail("Expected opcode 15 under version 1 to be rejected")
        } catch (_: PayloadEnvelopeCodecException) {
            // expected
        }
    }

    @Test
    fun nextGameVote_fullCycle_autoResolvesWhenAllVote_withoutDisconnectingPeers() {
        val sm = RoomGovernanceStateMachine()
        val p1 = PlayerId("p1")
        val p2 = PlayerId("p2")
        val p3 = PlayerId("p3")
        var state = createLobbyWithPlayers(sm, listOf(p1, p2, p3), initialGameId = "hokm")

        // Propose ballot with 3 candidates
        val (afterPropose, propOutcome) = sm.reduce(
            current = state,
            command = RoomGovernanceCommand.ProposeNextGameVote(
                proposerId = p1,
                voteId = "ballot-1",
                candidateGameIds = listOf("uno", "chahar_barg", "spy"),
                nowLogicalMs = 1_000L
            ),
            originPeerId = "n1",
            consensusLogicalMs = 1_000L
        )
        assertTrue(propOutcome is GovernanceTransitionOutcome.Applied)
        assertNotNull(afterPropose.activeNextGameVote)
        state = afterPropose

        // Origin mismatch rejected
        val (_, mismatch) = sm.reduce(
            current = state,
            command = RoomGovernanceCommand.CastNextGameVote(p2, "ballot-1", "uno", 1_500L),
            originPeerId = "n3",
            consensusLogicalMs = 1_500L
        )
        assertEquals(GovernanceTransitionOutcome.Rejected("ORIGIN_PEER_MISMATCH"), mismatch)

        // Invalid candidate rejected
        val (_, badGame) = sm.reduce(
            current = state,
            command = RoomGovernanceCommand.CastNextGameVote(p2, "ballot-1", "chess", 1_500L),
            originPeerId = "n2",
            consensusLogicalMs = 1_500L
        )
        assertEquals(GovernanceTransitionOutcome.Rejected("INVALID_SELECTED_GAME"), badGame)

        // p1 -> uno, p2 -> spy
        state = sm.reduce(state, RoomGovernanceCommand.CastNextGameVote(p1, "ballot-1", "uno", 2_000L), "n1", 2_000L).first
        state = sm.reduce(state, RoomGovernanceCommand.CastNextGameVote(p2, "ballot-1", "spy", 2_100L), "n2", 2_100L).first

        // Duplicate vote by p1 rejected
        val (_, dupVote) = sm.reduce(
            state,
            RoomGovernanceCommand.CastNextGameVote(p1, "ballot-1", "spy", 2_200L),
            "n1",
            2_200L
        )
        assertEquals(GovernanceTransitionOutcome.Rejected("DUPLICATE_PLAYER_VOTE"), dupVote)

        // Final vote p3 -> spy auto-resolves immediately and switches game in place!
        val (resolvedState, resolveOutcome) = sm.reduce(
            state,
            RoomGovernanceCommand.CastNextGameVote(p3, "ballot-1", "spy", 2_300L),
            "n3",
            2_300L
        )
        assertTrue(resolveOutcome is GovernanceTransitionOutcome.Applied)
        assertNull(resolvedState.activeNextGameVote)
        assertEquals(NextGameVoteResolution.PASSED, resolvedState.lastCompletedNextGameVote?.resolution)
        assertEquals("spy", resolvedState.lastCompletedNextGameVote?.winningGameId)
        assertEquals("spy", resolvedState.settings?.selectedGameId)
        assertEquals(2L, resolvedState.settingsVersion)
        assertEquals(ReadyLockState.UNLOCKED, resolvedState.readyLockState)
        assertEquals(3, resolvedState.activeParticipants.size)
        assertEquals(RoomId("room-ngv"), resolvedState.roomId)
    }

    @Test
    fun nextGameVote_tieBreakIsDeterministic_andDepartureShrinksElectorate() {
        val sm = RoomGovernanceStateMachine()
        val p1 = PlayerId("p1")
        val p2 = PlayerId("p2")
        val p3 = PlayerId("p3")
        val base = createLobbyWithPlayers(sm, listOf(p1, p2, p3), initialGameId = "hokm")

        var state = sm.reduce(
            base,
            RoomGovernanceCommand.ProposeNextGameVote(p1, "tie-1", listOf("uno", "spy"), 10_000L),
            "n1",
            10_000L
        ).first
        state = sm.reduce(state, RoomGovernanceCommand.CastNextGameVote(p1, "tie-1", "uno", 11_000L), "n1", 11_000L).first
        state = sm.reduce(state, RoomGovernanceCommand.CastNextGameVote(p2, "tie-1", "spy", 12_000L), "n2", 12_000L).first

        // Early resolve before timeout rejected
        val (_, earlyErr) = sm.reduce(state, RoomGovernanceCommand.ResolveNextGameVote("tie-1", 15_000L), "n1", 15_000L)
        assertEquals(GovernanceTransitionOutcome.Rejected("NEXT_GAME_VOTE_NOT_READY_TO_RESOLVE"), earlyErr)

        // Resolve at expiry picks deterministic winner via SHA-256
        val expectedWinner = RoomGovernanceStateMachine.pickDeterministicNextGameWinner(
            roomId = "room-ngv",
            voteId = "tie-1",
            completedMatchCount = state.completedMatchCount,
            vote = state.activeNextGameVote!!
        )
        val (resolved1, _) = sm.reduce(state, RoomGovernanceCommand.ResolveNextGameVote("tie-1", 40_000L), "n1", 40_000L)
        val (resolved2, _) = sm.reduce(state, RoomGovernanceCommand.ResolveNextGameVote("tie-1", 40_000L), "n2", 40_000L)
        assertEquals(expectedWinner, resolved1.settings?.selectedGameId)
        assertEquals(resolved1.settings?.selectedGameId, resolved2.settings?.selectedGameId)

        // Departure shrinks electorate and auto-resolves when all remaining voted
        val (afterLeave, _) = sm.reduce(state, RoomGovernanceCommand.LeaveRoom(p3), "n3", 13_000L)
        assertNull(afterLeave.activeNextGameVote)
        assertEquals(NextGameVoteResolution.PASSED, afterLeave.lastCompletedNextGameVote?.resolution)
        assertEquals(expectedWinner, afterLeave.settings?.selectedGameId)
    }

    private fun createLobbyWithPlayers(
        sm: RoomGovernanceStateMachine,
        players: List<PlayerId>,
        initialGameId: String
    ): RoomState {
        var state = RoomState()
        val settings = LobbySettings(selectedGameId = initialGameId, maxPlayers = 8, minPlayersToStart = 2)
        players.forEachIndexed { idx, pid ->
            val nodeId = RaftNodeId("n${idx + 1}")
            val cmd = if (idx == 0) {
                RoomGovernanceCommand.CreateRoom(
                    roomId = RoomId("room-ngv"),
                    mode = RoomGovernanceMode.PLAYER_HOST,
                    creatorPlayerId = pid,
                    creatorNodeId = nodeId,
                    creatorDisplayName = "بازیکن ${idx + 1}",
                    settings = settings
                )
            } else {
                RoomGovernanceCommand.JoinRoom(pid, nodeId, "بازیکن ${idx + 1}")
            }
            state = sm.reduce(state, cmd, nodeId.value, (idx + 1) * 100L).first
        }
        return state
    }
}
