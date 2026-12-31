package com.example

import com.example.game.bluff.BluffCommand
import com.example.game.bluff.BluffRulesConfig
import com.example.game.bluff.BluffStateMachine
import com.example.game.chess.ChessCommand
import com.example.game.chess.ChessRulesConfig
import com.example.game.chess.ChessStateMachine
import com.example.game.core.GameParticipantSnapshot
import com.example.game.core.GameSessionContext
import com.example.game.core.GameTransitionOutcome
import com.example.game.golyapooch.GolYaPoochCommand
import com.example.game.golyapooch.GolYaPoochRulesConfig
import com.example.game.golyapooch.GolYaPoochStateMachine
import com.example.game.golyapooch.GolYaPoochVariant
import com.example.game.mafia.MafiaCommand
import com.example.game.mafia.MafiaConfig
import com.example.game.mafia.MafiaMorningReport
import com.example.game.mafia.MafiaRole
import com.example.game.mafia.MafiaStateMachine
import com.example.game.tajershahr.TajerRulesConfig
import com.example.game.tajershahr.TajerShahrCommand
import com.example.game.tajershahr.TajerShahrStateMachine
import com.example.governance.GovernanceTransitionOutcome
import com.example.governance.LobbySettings
import com.example.governance.ParticipantStatus
import com.example.governance.PlayerId
import com.example.governance.RoomGovernanceCommand
import com.example.governance.RoomGovernanceMode
import com.example.governance.RoomGovernanceStateMachine
import com.example.governance.RoomId
import com.example.raft.core.IdempotentActionExecutor
import com.example.raft.core.LogicalClock
import com.example.raft.core.RaftNode
import com.example.raft.core.RaftStateMachine
import com.example.raft.core.SeededRaftRandom
import com.example.raft.model.ActionId
import com.example.raft.model.RaftClusterConfig
import com.example.raft.model.RaftLogEntry
import com.example.raft.model.RaftLogEntryType
import com.example.raft.model.RaftMessage
import com.example.raft.model.RaftNodeId
import com.example.raft.model.VersionedPayloadEnvelope
import com.example.raft.storage.InMemoryRaftStorage
import com.example.raft.transport.RaftTransport
import com.example.security.IdentityKeyAlgorithm
import com.example.security.InMemoryIdentityStore
import com.example.security.InMemoryPeerTrustStore
import com.example.security.PeerId
import com.example.security.PeerVerificationStatus
import com.example.security.RaftRpcBinaryCodec
import com.example.security.SasCode
import com.example.security.SecurityConstants
import com.example.transport.LengthPrefixedFrameStream
import com.example.transport.relay.JamBaziRelayServer
import com.example.transport.relay.OnlineRelayPeerTransport
import com.example.transport.relay.RelayEndpointConfig
import com.example.transport.relay.RelayPacket
import com.example.transport.relay.RelayProtocolCodec
import com.example.transport.relay.RelayProtocolException
import com.example.transport.relay.parseRelayCliArgs
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class Batch2SecurityAndNetworkingTest {

    private fun snap(id: String, name: String, order: Long) = GameParticipantSnapshot(
        playerId = PlayerId(id),
        displayName = name,
        joinOrder = order,
        status = ParticipantStatus.ACTIVE
    )

    private fun ctx(
        roomId: String,
        host: PlayerId,
        participants: List<GameParticipantSnapshot>,
        proposer: PlayerId?,
        logIndex: Long = 1L,
        consensusMs: Long = 1_000L
    ) = GameSessionContext(
        roomId = RoomId(roomId),
        governanceMode = RoomGovernanceMode.PLAYER_HOST,
        humanHostPlayerId = host,
        participants = participants.associateBy { it.playerId },
        logIndex = logIndex,
        logTerm = 1L,
        proposerPlayerId = proposer,
        consensusLogicalMs = consensusMs
    )

    @Test
    fun chess_blocksNonParticipantAndUsesAuthenticatedProposerForResign() {
        val p1 = snap("p1", "سفید", 1L)
        val p2 = snap("p2", "سیاه", 2L)
        val outsider = PlayerId("outsider")
        val sm = ChessStateMachine(ChessRulesConfig(), listOf(p1, p2), ByteArray(8))

        val rejected = sm.applyCommand(
            ctx("r-chess", p1.playerId, listOf(p1, p2), proposer = outsider),
            ActionId("ch-1"),
            ChessCommand.Resign(nowLogicalMs = 100L)
        )
        assertTrue(rejected is GameTransitionOutcome.Rejected)
        assertEquals("CHESS_PROPOSER_NOT_PARTICIPANT", (rejected as GameTransitionOutcome.Rejected).reason)

        // When p2 resigns, p1 (white) must win — NOT p2 overriding white!
        val applied = sm.applyCommand(
            ctx("r-chess", p1.playerId, listOf(p1, p2), proposer = p2.playerId, logIndex = 2L),
            ActionId("ch-2"),
            ChessCommand.Resign(nowLogicalMs = 200L)
        )
        assertTrue(applied is GameTransitionOutcome.Applied)
        assertTrue(sm.isMatchFinished)
        assertEquals(p1.playerId, sm.state.winnerPlayerId)
    }

    @Test
    fun tajerShahr_blocksUnauthorizedProposerOnHumanTurn() {
        val p1 = snap("p1", "الف", 1L)
        val p2 = snap("p2", "ب", 2L)
        val sm = TajerShahrStateMachine(
            config = TajerRulesConfig(),
            initialParticipants = listOf(p1, p2),
            matchSeed = ByteArray(8),
            fixedDicePairs = listOf(2 to 3)
        )
        val activeId = sm.state.activePlayer!!.playerId
        val wrongActor = if (activeId == p1.playerId.value) p2.playerId else p1.playerId

        val rejected = sm.applyCommand(
            ctx("r-ts", p1.playerId, listOf(p1, p2), proposer = wrongActor),
            ActionId("ts-1"),
            TajerShahrCommand.RollDice
        )
        assertTrue(rejected is GameTransitionOutcome.Rejected)
        assertEquals("TS_UNAUTHORIZED_PROPOSER", (rejected as GameTransitionOutcome.Rejected).reason)
    }

    @Test
    fun mafia_rejectsNonDealerCommitDayAndNightResolutions() {
        val participants = (1..5).map { snap("p$it", "بازیکن $it", it.toLong()) }
        val p1 = participants[0].playerId
        val p2 = participants[1].playerId
        val sm = MafiaStateMachine(MafiaConfig(), participants, ByteArray(8))
        val dealCards = participants.associate { it.playerId to byteArrayOf(1, 2, 3) }
        val dealOutcome = sm.applyCommand(
            ctx("r-mafia", p1, participants, proposer = p1, logIndex = 1L),
            ActionId("mf-deal"),
            MafiaCommand.CommitSealedRoleDeal(
                dealerPlayerId = p1,
                sealedRoleCardsByPlayer = dealCards,
                dealerSealedRevealEnvelope = byteArrayOf(4, 5, 6),
                revealCommitmentHash = ByteArray(32) { 7 },
                nowLogicalMs = 1_000L
            )
        )
        assertTrue(dealOutcome is GameTransitionOutcome.Applied)

        val dayReject = sm.applyCommand(
            ctx("r-mafia", p1, participants, proposer = p2, logIndex = 2L),
            ActionId("mf-day-spoof"),
            MafiaCommand.CommitDayEliminationResult(
                dayRound = 1,
                eliminatedPlayerId = participants[2].playerId,
                revealedRole = MafiaRole.CITIZEN,
                nowLogicalMs = 2_000L
            )
        )
        assertEquals(
            GameTransitionOutcome.Rejected("ONLY_DEALER_CAN_COMMIT_DAY_ELIMINATION"),
            dayReject
        )

        val nightReject = sm.applyCommand(
            ctx("r-mafia", p1, participants, proposer = p2, logIndex = 3L),
            ActionId("mf-night-spoof"),
            MafiaCommand.CommitNightResolution(
                nightRound = 1,
                morningReport = MafiaMorningReport(roundNumber = 1, eliminatedPlayerIds = emptyList(), wasQuietNight = true),
                nowLogicalMs = 3_000L
            )
        )
        assertEquals(
            GameTransitionOutcome.Rejected("ONLY_DEALER_CAN_COMMIT_NIGHT_RESOLUTION"),
            nightReject
        )
    }

    @Test
    fun bluffAndGolYaPooch_preventActorTagSpoofingAndHostFallback() {
        val p1 = snap("p1", "اول", 1L)
        val p2 = snap("p2", "دوم", 2L)
        val bluff = BluffStateMachine(BluffRulesConfig(), listOf(p1, p2), ByteArray(8))

        val spoofBluff = bluff.applyCommand(
            ctx("r-bluff", p1.playerId, listOf(p1, p2), proposer = p2.playerId),
            ActionId("bluff-actor:${p1.playerId.value}|1"),
            BluffCommand.CallBluff()
        )
        assertTrue(spoofBluff is GameTransitionOutcome.Rejected)

        val gyp = GolYaPoochStateMachine(
            config = GolYaPoochRulesConfig(variant = GolYaPoochVariant.CLASSIC_DUEL_4),
            initialParticipants = listOf(p1, p2),
            matchSeed = ByteArray(8)
        )
        // Even with no -actor: tag and proposer = p2 (non-host), GolYaPooch must NOT fall back to host p1.
        val nonHostVariant = gyp.applyCommand(
            ctx("r-gyp", p1.playerId, listOf(p1, p2), proposer = p2.playerId),
            ActionId("gyp-no-actor-1"),
            GolYaPoochCommand.SelectVariant(GolYaPoochVariant.PRO_DUEL_7)
        )
        assertTrue(nonHostVariant is GameTransitionOutcome.Rejected)
        assertEquals(GolYaPoochVariant.CLASSIC_DUEL_4, gyp.state.config.variant)

        val spoofGyp = gyp.applyCommand(
            ctx("r-gyp", p1.playerId, listOf(p1, p2), proposer = p2.playerId),
            ActionId("gyp-actor:${p1.playerId.value}|2"),
            GolYaPoochCommand.SelectVariant(GolYaPoochVariant.PRO_DUEL_7)
        )
        assertTrue(spoofGyp is GameTransitionOutcome.Rejected)
        assertEquals(GolYaPoochVariant.CLASSIC_DUEL_4, gyp.state.config.variant)
    }

    @Test
    fun roomGovernance_enforcesUniqueNodeIdReconnectBindingRejoinOrderAndSaturatingClock() {
        val gov = RoomGovernanceStateMachine()
        val roomId = RoomId("room-gov-b2")
        val p1 = PlayerId("p1")
        val p2 = PlayerId("p2")
        val p3 = PlayerId("p3")
        val n1 = RaftNodeId("n1")
        val n2 = RaftNodeId("n2")
        val n3 = RaftNodeId("n3")
        val settings = LobbySettings(selectedGameId = "esm_famil", maxPlayers = 6, minPlayersToStart = 2)

        var st = gov.state
        val (s1, o1) = gov.reduce(
            st,
            RoomGovernanceCommand.CreateRoom(roomId, RoomGovernanceMode.PLAYER_HOST, p1, n1, "یک", settings),
            originPeerId = n1.value
        )
        assertTrue(o1 is GovernanceTransitionOutcome.Applied)
        st = s1

        // Duplicate nodeId among seated players must be rejected.
        val (_, dupNodeOut) = gov.reduce(
            st,
            RoomGovernanceCommand.JoinRoom(p2, n1, "جعلی"),
            originPeerId = n1.value
        )
        assertEquals(GovernanceTransitionOutcome.Rejected("NODE_ALREADY_SEATED"), dupNodeOut)

        val (s2, o2) = gov.reduce(st, RoomGovernanceCommand.JoinRoom(p2, n2, "دو"), originPeerId = n2.value)
        assertTrue(o2 is GovernanceTransitionOutcome.Applied)
        st = s2

        val (s3, o3) = gov.reduce(st, RoomGovernanceCommand.JoinRoom(p3, n3, "سه"), originPeerId = n3.value)
        assertTrue(o3 is GovernanceTransitionOutcome.Applied)
        st = s3

        // Disconnect p2, then reject hijack from unrelated nodeId n3.
        val (sDisc, _) = gov.reduce(st, RoomGovernanceCommand.MarkPlayerDisconnected(p2, permanentDeparture = false), originPeerId = n1.value)
        val (_, hijackOut) = gov.reduce(sDisc, RoomGovernanceCommand.ReconnectPlayer(p2, n3, "دو"), originPeerId = n3.value)
        assertTrue(hijackOut is GovernanceTransitionOutcome.Rejected)

        // Valid reconnect with matching nodeId succeeds.
        val (sReconn, reconnOut) = gov.reduce(sDisc, RoomGovernanceCommand.ReconnectPlayer(p2, n2, "دو"), originPeerId = n2.value)
        assertTrue(reconnOut is GovernanceTransitionOutcome.Applied)
        st = sReconn

        // p2 leaves then rejoins -> must receive fresh joinOrder (> p3.joinOrder) so it cannot jump host queue.
        val p3Order = st.participants.getValue(p3).joinOrder
        val (sLeft, _) = gov.reduce(st, RoomGovernanceCommand.LeaveRoom(p2), originPeerId = n2.value)
        val (sRejoined, rejoinOut) = gov.reduce(sLeft, RoomGovernanceCommand.JoinRoom(p2, n2, "دو"), originPeerId = n2.value)
        assertTrue(rejoinOut is GovernanceTransitionOutcome.Applied)
        assertTrue(sRejoined.participants.getValue(p2).joinOrder > p3Order)
        st = sRejoined

        // Mark all seated players ready to engage Ready-Lock before starting match.
        st = gov.reduce(st, RoomGovernanceCommand.SetPlayerReady(p1, true), originPeerId = n1.value).first
        st = gov.reduce(st, RoomGovernanceCommand.SetPlayerReady(p2, true), originPeerId = n2.value).first
        st = gov.reduce(st, RoomGovernanceCommand.SetPlayerReady(p3, true), originPeerId = n3.value).first

        // Start match and test ResolveEarlyTerminationTimeout requires active participant origin + saturating clock.
        val (sStarted, startOut) = gov.reduce(st, RoomGovernanceCommand.StartMatch(p1), originPeerId = n1.value)
        assertTrue(startOut is GovernanceTransitionOutcome.Applied)
        st = sStarted

        val nearMax = Long.MAX_VALUE - 5_000L
        val (sVote, voteOut) = gov.reduce(
            st,
            RoomGovernanceCommand.ProposeEarlyTermination(p1, "v-max", nowLogicalMs = 1L),
            originPeerId = n1.value,
            consensusLogicalMs = nearMax
        )
        assertTrue(voteOut is GovernanceTransitionOutcome.Applied)
        assertEquals(Long.MAX_VALUE, sVote.activeVote?.expiresAtLogicalMs)

        val (_, outsiderTimeout) = gov.reduce(
            sVote,
            RoomGovernanceCommand.ResolveEarlyTerminationTimeout("v-max", nowLogicalMs = Long.MAX_VALUE),
            originPeerId = "outsider-node",
            consensusLogicalMs = Long.MAX_VALUE
        )
        assertEquals(GovernanceTransitionOutcome.Rejected("ORIGIN_NOT_ACTIVE_PARTICIPANT"), outsiderTimeout)
    }

    @Test
    fun peerTrustStore_capsAndEvictsOnlyUnverifiedSasPendingEntries() {
        val idStore = InMemoryIdentityStore()
        val trustStore = InMemoryPeerTrustStore(maxPendingRecords = 2)
        val verifiedId = idStore.getOrCreateIdentity("verified", IdentityKeyAlgorithm.ED25519).publicIdentity
        val pA = idStore.getOrCreateIdentity("a", IdentityKeyAlgorithm.ED25519).publicIdentity
        val pB = idStore.getOrCreateIdentity("b", IdentityKeyAlgorithm.ED25519).publicIdentity
        val pC = idStore.getOrCreateIdentity("c", IdentityKeyAlgorithm.ED25519).publicIdentity

        trustStore.evaluateAndObservePeer(verifiedId)
        trustStore.markSasVerified(verifiedId.peerId, SasCode("123456", "cafebabe"), nowLogicalMs = 10L)

        trustStore.evaluateAndObservePeer(pA)
        trustStore.evaluateAndObservePeer(pB)
        trustStore.evaluateAndObservePeer(pC)

        // Verified pin must NEVER be evicted.
        assertEquals(PeerVerificationStatus.VERIFIED, trustStore.getRecord(verifiedId.peerId)?.status)
        // Oldest unverified SAS_PENDING (pA) must be evicted; pB and pC remain.
        assertNull(trustStore.getRecord(pA.peerId))
        assertEquals(PeerVerificationStatus.SAS_PENDING, trustStore.getRecord(pB.peerId)?.status)
        assertEquals(PeerVerificationStatus.SAS_PENDING, trustStore.getRecord(pC.peerId)?.status)
    }

    @Test
    fun raftRpcCodec_roundTripsV2OriginAndConsensusTime_andRejectsInvalidEntryBounds() {
        val entry = RaftLogEntry(
            index = 3L,
            term = 2L,
            type = RaftLogEntryType.COMMAND,
            actionId = ActionId("act-origin"),
            envelope = VersionedPayloadEnvelope.utf8Command("سلام"),
            originPeerId = "peer-alpha",
            consensusLogicalMs = 42_000L
        )
        val msg = RaftMessage.AppendEntriesRequest(
            term = 2L,
            leaderId = RaftNodeId("n1"),
            prevLogIndex = 2L,
            prevLogTerm = 2L,
            entries = listOf(entry),
            leaderCommit = 2L
        )
        val encoded = RaftRpcBinaryCodec.encode(msg)
        val decoded = RaftRpcBinaryCodec.decode(encoded) as RaftMessage.AppendEntriesRequest
        assertEquals("peer-alpha", decoded.entries.single().originPeerId)
        assertEquals(42_000L, decoded.entries.single().consensusLogicalMs)

        // Negative consensusLogicalMs must fail decoding cleanly.
        val bad = encoded.copyOf()
        val tail = ByteBuffer.wrap(bad, bad.size - 8, 8)
        tail.putLong(-5L)
        try {
            RaftRpcBinaryCodec.decode(bad)
            fail("Expected IllegalArgumentException for negative consensusLogicalMs")
        } catch (_: Exception) {
            // Expected fail-closed rejection
        }
    }

    @Test
    fun raftNode_rejectsNonContiguousAppendEntriesAndIgnoresUnknownHigherTermDoS() {
        val n1 = RaftNodeId("n1")
        val n2 = RaftNodeId("n2")
        val n3 = RaftNodeId("n3")
        val config = RaftClusterConfig.fixedVoters(listOf(n1, n2, n3))
        val storage = InMemoryRaftStorage()
        val sent = mutableListOf<Pair<RaftNodeId, RaftMessage>>()
        val transport = object : RaftTransport {
            override fun send(from: RaftNodeId, to: RaftNodeId, message: RaftMessage) {
                sent += to to message
            }
        }
        val clock = LogicalClock(0L)
        val node = RaftNode(n1, config, storage, transport, clock, SeededRaftRandom(7L))

        // Unknown peer sending higher-term AppendEntries must NOT bump term or step down.
        node.onMessage(
            from = RaftNodeId("attacker"),
            message = RaftMessage.AppendEntriesRequest(
                term = 99L,
                leaderId = RaftNodeId("attacker"),
                prevLogIndex = 0L,
                prevLogTerm = 0L,
                entries = emptyList(),
                leaderCommit = 0L
            )
        )
        assertEquals(0L, node.currentTerm)

        // Valid member sending non-contiguous entry index (prevLogIndex=0, entry.index=5) must be rejected.
        node.onMessage(
            from = n2,
            message = RaftMessage.AppendEntriesRequest(
                term = 1L,
                leaderId = n2,
                prevLogIndex = 0L,
                prevLogTerm = 0L,
                entries = listOf(
                    RaftLogEntry(5L, 1L, RaftLogEntryType.NO_OP, null, VersionedPayloadEnvelope.noOp())
                ),
                leaderCommit = 0L
            )
        )
        val resp = sent.lastOrNull()?.second as? RaftMessage.AppendEntriesResponse
        assertNotNull(resp)
        assertEquals(false, resp!!.success)
        assertNull(storage.loadEntry(5L))
    }

    @Test
    fun idempotentActionExecutor_doesNotPoisonInMemorySetWhenAtomicCommitThrows() {
        val backing = InMemoryRaftStorage()
        val shouldFail = AtomicBoolean(true)
        val storage = object : com.example.raft.storage.RaftStorage by backing {
            override fun runAtomically(block: () -> Unit) {
                if (shouldFail.get()) throw IllegalStateException("Simulated SQLite crash")
                backing.runAtomically(block)
            }
        }
        val applied = mutableListOf<ActionId>()
        val delegate = object : RaftStateMachine {
            override val isDurableStateMachine: Boolean = true
            override fun apply(entry: RaftLogEntry) {
                applied += entry.actionId!!
            }
        }
        val executor = IdempotentActionExecutor(delegate, storage)
        val entry = RaftLogEntry(1L, 1L, RaftLogEntryType.COMMAND, ActionId("a-rollback"), VersionedPayloadEnvelope.utf8Command("x"))

        try {
            executor.apply(entry)
            fail("Expected simulated crash exception")
        } catch (_: IllegalStateException) {
            // Expected
        }
        assertTrue(applied.isEmpty())

        // Retry after recovery must execute normally (not falsely skipped as duplicate).
        shouldFail.set(false)
        executor.apply(entry)
        assertEquals(listOf(ActionId("a-rollback")), applied)
        // Second replay is now skipped as duplicate.
        executor.apply(entry)
        assertEquals(listOf(ActionId("a-rollback")), applied)
    }

    @Test
    fun frameStreamReader_resumesCleanlyAfterMidFrameSocketTimeout() {
        val baos = ByteArrayOutputStream()
        val payload = "سلام-فریم-تست".toByteArray(Charsets.UTF_8)
        LengthPrefixedFrameStream.writeFrame(baos, payload)
        val fullWire = baos.toByteArray()

        // Split input so header returns 3 bytes, times out, returns remaining header, times out mid-body, then completes.
        var pos = 0
        var step = 0
        val chunks = intArrayOf(3, -1, 5, 4, -1, fullWire.size)
        val flakyStream = object : InputStream() {
            override fun read(): Int = throw UnsupportedOperationException()
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                if (pos >= fullWire.size) return -1
                val plan = if (step < chunks.size) chunks[step++] else fullWire.size
                if (plan == -1) throw SocketTimeoutException("Simulated mid-frame read timeout")
                val count = minOf(len, plan, fullWire.size - pos)
                System.arraycopy(fullWire, pos, b, off, count)
                pos += count
                return count
            }
        }

        val reader = LengthPrefixedFrameStream.FrameStreamReader()
        var decoded: ByteArray? = null
        var timeouts = 0
        while (decoded == null) {
            try {
                decoded = reader.readNextFrameOrNull(flakyStream)
            } catch (_: SocketTimeoutException) {
                timeouts++
            }
        }
        assertEquals(2, timeouts)
        assertArrayEquals(payload, decoded)
    }

    @Test
    fun relayHardening_enforcesPreAuthCapCliValidationReleaseTlsAndIdleRoomTtl() = runBlocking {
        // 1. CLI rejects unknown flags and invalid ints.
        try {
            parseRelayCliArgs(arrayOf("--bogus-flag"))
            fail("Expected IllegalArgumentException for unknown CLI flag")
        } catch (_: IllegalArgumentException) {
            // Expected
        }
        try {
            parseRelayCliArgs(arrayOf("--port", "not-a-number"))
            fail("Expected IllegalArgumentException for invalid integer")
        } catch (_: IllegalArgumentException) {
            // Expected
        }
        val parsed = parseRelayCliArgs(arrayOf("--host", "127.0.0.1", "--port", "9000", "--max-rooms", "10"))
        assertEquals("127.0.0.1", parsed.host)
        assertEquals(9000, parsed.port)
        assertEquals(10, parsed.maxRooms)

        // 2. Release policy rejects cleartext tcp:// on non-loopback host.
        val nonLoopbackTransport = OnlineRelayPeerTransport(
            config = RelayEndpointConfig(host = "relay.example.com", port = 8443, useTls = false),
            enforceTlsForNonLoopback = true
        )
        val connectRes = nonLoopbackTransport.startServer(null)
        assertTrue(connectRes.isFailure)
        assertTrue(connectRes.exceptionOrNull()?.message?.contains("TLS", ignoreCase = true) == true)
        nonLoopbackTransport.shutdown()

        // 3. Pre-auth 1 KiB cap rejects oversized frame before room binding.
        val oversized = ByteArray(RelayProtocolCodec.PRE_AUTH_MAX_FRAME_BYTES + 10) { 0x41 }
        val rawFrame = ByteArrayOutputStream().apply {
            val out = DataOutputStream(this)
            out.writeInt(RelayProtocolCodec.MAGIC)
            out.writeByte(RelayProtocolCodec.PROTOCOL_VERSION.toInt())
            out.writeByte(3) // JoinRoom
            out.writeInt(oversized.size)
            out.write(oversized)
        }.toByteArray()
        try {
            RelayProtocolCodec.readPacketOrNull(
                DataInputStream(ByteArrayInputStream(rawFrame)),
                maxBodyBytes = RelayProtocolCodec.PRE_AUTH_MAX_FRAME_BYTES
            )
            fail("Expected RelayProtocolException for oversized pre-auth frame")
        } catch (_: RelayProtocolException) {
            // Expected
        }

        // 4. Idle room TTL reaps inactive rooms cleanly.
        var fakeNow = 10_000L
        val server = JamBaziRelayServer(
            bindHost = "127.0.0.1",
            port = 0,
            maxRooms = 2,
            idleRoomTtlMs = 500L,
            clockMs = { fakeNow }
        )
        val port = server.start()
        try {
            Socket().use { socket ->
                socket.soTimeout = 3_000
                socket.connect(InetSocketAddress("127.0.0.1", port), 2_000)
                val out = DataOutputStream(BufferedOutputStream(socket.getOutputStream()))
                val input = DataInputStream(BufferedInputStream(socket.getInputStream()))
                RelayProtocolCodec.writePacket(out, RelayPacket.CreateRoom(maxPeers = 4))
                val created = RelayProtocolCodec.readPacket(input)
                assertTrue(created is RelayPacket.RoomCreated)
                assertEquals(1, server.stats().activeRooms)

                fakeNow += 1_000L
                val deadline = System.currentTimeMillis() + 3_000L
                while (server.stats().activeRooms > 0 && System.currentTimeMillis() < deadline) {
                    Thread.sleep(50L)
                }
                assertEquals(0, server.stats().activeRooms)
            }
        } finally {
            server.stop()
        }
    }

    @Test
    fun relayServer_dropsSlowConsumerWithoutStallingActivePeer_andEnforcesAtomicMaxRooms() = runBlocking {
        // 1. Slow-consumer outbound queue overflow drops stalled client while keeping fast peer responsive.
        val server = JamBaziRelayServer(
            bindHost = "127.0.0.1",
            port = 0,
            maxRooms = 3,
            maxTotalClients = 20,
            maxConnectionsPerIp = 20,
            maxCreateRoomsPerWindow = 50,
            maxOutboundQueueSize = 4
        )
        val port = server.start()
        try {
            val host = Socket("127.0.0.1", port).apply { soTimeout = 4_000 }
            val stalledGuest = Socket("127.0.0.1", port).apply { receiveBufferSize = 4_096; soTimeout = 2_000 }
            val fastGuest = Socket("127.0.0.1", port).apply { soTimeout = 4_000 }
            try {
                val hOut = DataOutputStream(BufferedOutputStream(host.getOutputStream()))
                val hIn = DataInputStream(BufferedInputStream(host.getInputStream()))
                val sOut = DataOutputStream(BufferedOutputStream(stalledGuest.getOutputStream()))
                val sIn = DataInputStream(BufferedInputStream(stalledGuest.getInputStream()))
                val fOut = DataOutputStream(BufferedOutputStream(fastGuest.getOutputStream()))
                val fIn = DataInputStream(BufferedInputStream(fastGuest.getInputStream()))

                RelayProtocolCodec.writePacket(hOut, RelayPacket.CreateRoom(maxPeers = 4))
                val created = RelayProtocolCodec.readPacket(hIn) as RelayPacket.RoomCreated

                RelayProtocolCodec.writePacket(sOut, RelayPacket.JoinRoom(created.roomCode))
                val stalledJoin = RelayProtocolCodec.readPacket(sIn) as RelayPacket.JoinAccepted
                RelayProtocolCodec.readPacket(hIn) // PeerJoined(stalled)

                RelayProtocolCodec.writePacket(fOut, RelayPacket.JoinRoom(created.roomCode))
                val fastJoin = RelayProtocolCodec.readPacket(fIn) as RelayPacket.JoinAccepted
                RelayProtocolCodec.readPacket(hIn) // PeerJoined(fast)

                // Flood stalled guest (which never reads!) with 256 KiB payloads so its bounded queue (4) overflows.
                val bigPayload = ByteArray(128 * 1024) { 0x55 }
                repeat(24) {
                    RelayProtocolCodec.writePacket(hOut, RelayPacket.RelayData(stalledJoin.peerSlotId, bigPayload))
                }
                // Wait briefly for slow-consumer drop + fast peer round-trip check.
                val pingPayload = byteArrayOf(1, 2, 3, 4)
                RelayProtocolCodec.writePacket(hOut, RelayPacket.RelayData(fastJoin.peerSlotId, pingPayload))
                val receivedByFast = RelayProtocolCodec.readPacket(fIn) as RelayPacket.RelayData
                assertArrayEquals(pingPayload, receivedByFast.payload)

                val deadline = System.currentTimeMillis() + 3_000L
                while (server.stats().activeClients >= 3 && System.currentTimeMillis() < deadline) {
                    Thread.sleep(25L)
                }
                assertTrue("Expected stalled consumer to be dropped (activeClients=${server.stats().activeClients})", server.stats().activeClients <= 2)
            } finally {
                runCatching { host.close() }
                runCatching { stalledGuest.close() }
                runCatching { fastGuest.close() }
            }
        } finally {
            server.stop()
        }

        // 2. Atomic maxRooms stress: 12 concurrent CreateRoom requests against maxRooms = 3 -> NEVER exceed 3!
        val capServer = JamBaziRelayServer(
            bindHost = "127.0.0.1",
            port = 0,
            maxRooms = 3,
            maxTotalClients = 32,
            maxConnectionsPerIp = 32,
            maxCreateRoomsPerWindow = 50
        )
        val capPort = capServer.start()
        val sockets = java.util.Collections.synchronizedList(mutableListOf<Socket>())
        val createdCount = java.util.concurrent.atomic.AtomicInteger(0)
        val rejectedCount = java.util.concurrent.atomic.AtomicInteger(0)
        val startGate = java.util.concurrent.CountDownLatch(1)
        val doneLatch = java.util.concurrent.CountDownLatch(12)
        try {
            repeat(12) {
                Thread {
                    try {
                        val s = Socket("127.0.0.1", capPort).apply { soTimeout = 4_000 }
                        sockets += s
                        val out = DataOutputStream(BufferedOutputStream(s.getOutputStream()))
                        val inp = DataInputStream(BufferedInputStream(s.getInputStream()))
                        startGate.await()
                        RelayProtocolCodec.writePacket(out, RelayPacket.CreateRoom(maxPeers = 4))
                        when (val resp = RelayProtocolCodec.readPacket(inp)) {
                            is RelayPacket.RoomCreated -> createdCount.incrementAndGet()
                            is RelayPacket.RelayError -> rejectedCount.incrementAndGet()
                            else -> Unit
                        }
                    } catch (_: Exception) {
                        rejectedCount.incrementAndGet()
                    } finally {
                        doneLatch.countDown()
                    }
                }.start()
            }
            startGate.countDown()
            assertTrue(doneLatch.await(10, java.util.concurrent.TimeUnit.SECONDS))
            assertEquals("Exactly 3 rooms must be created under concurrent cap=3", 3, createdCount.get())
            assertEquals("Remaining 9 concurrent creates must be rejected", 9, rejectedCount.get())
            assertTrue(capServer.stats().activeRooms <= 3)
        } finally {
            sockets.forEach { runCatching { it.close() } }
            capServer.stop()
        }
    }
}
