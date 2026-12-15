package com.example.security

import com.example.governance.RoomId
import com.example.raft.core.LogicalClock
import com.example.raft.model.ActionId
import com.example.raft.model.PayloadEnvelopeCodecException
import com.example.raft.model.RaftLogEntry
import com.example.raft.model.RaftLogEntryType
import com.example.raft.model.RaftMessage
import com.example.raft.model.RaftNodeId
import com.example.raft.model.RaftSnapshotMetadata
import com.example.raft.model.VersionedPayloadEnvelope
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class SecureFrameAndReplayTest {

    private fun establishVerifiedPair(
        roomId: RoomId = RoomId("room-frames"),
        sessionId: SessionId = SessionId("sess-frames"),
        seed: Long = 1001L,
        maxMessagesPerSession: Long = SecurityConstants.DEFAULT_MAX_MESSAGES_PER_SESSION,
        replayWindowSize: Int = SecurityConstants.DEFAULT_REPLAY_WINDOW_SIZE
    ): Pair<SecureSessionChannel, SecureSessionChannel> {
        val clock = LogicalClock(1_000L)
        val random = DeterministicSecurityRandom(seed)
        val store = InMemoryIdentityStore(random)
        val alice = store.getOrCreateIdentity("alice", IdentityKeyAlgorithm.ED25519)
        val bob = store.getOrCreateIdentity("bob", IdentityKeyAlgorithm.ED25519)
        val aliceTrust = InMemoryPeerTrustStore()
        val bobTrust = InMemoryPeerTrustStore()

        val initHs = HandshakeSession(HandshakeRole.INITIATOR, roomId, sessionId, alice, aliceTrust, clock, random)
        val respHs = HandshakeSession(HandshakeRole.RESPONDER, roomId, sessionId, bob, bobTrust, clock, random)
        val ch = (initHs.createClientHello() as HandshakeStepResult.Success).value
        val sh = (respHs.handleClientHello(ch) as HandshakeStepResult.Success).value
        val cf = (initHs.handleServerHello(sh) as HandshakeStepResult.Success).value
        respHs.handleClientFinish(cf)
        val initChan = (initHs.confirmSasMatch(maxMessagesPerSession, replayWindowSize) as HandshakeStepResult.Success).value
        val respChan = (respHs.confirmSasMatch(maxMessagesPerSession, replayWindowSize) as HandshakeStepResult.Success).value
        return initChan to respChan
    }

    @Test
    fun tamperingMalformedOversizedAndTrailingBytes_rejectedWithoutAdvancingReplayWindow() {
        val (aliceChan, bobChan) = establishVerifiedPair()

        val valid1 = (aliceChan.seal("msg-1".toByteArray()) as FrameSealResult.Sealed)
        assertTrue(bobChan.open(valid1.frameBytes) is FrameOpenResult.Opened)
        assertEquals(1L, bobChan.highestAcceptedInboundSequence)

        val valid2 = (aliceChan.seal("msg-2".toByteArray()) as FrameSealResult.Sealed)

        // 1. Bit-flip in ciphertext -> AUTHENTICATION_TAG_FAILED, replay window NOT advanced
        val flippedCt = valid2.frameBytes.copyOf().also {
            it[it.lastIndex - 1] = (it[it.lastIndex - 1].toInt() xor 0x01).toByte()
        }
        val rCt = bobChan.open(flippedCt) as FrameOpenResult.Rejected
        assertEquals(SecurityRejectionReason.AUTHENTICATION_TAG_FAILED, rCt.reason)
        assertEquals(1L, bobChan.highestAcceptedInboundSequence)

        // 2. Forged frame claiming huge sequenceNumber=999_999 with bogus ciphertext -> MUST NOT poison window!
        val parsed2 = (SecureFrameCodec.parseFrame(valid2.frameBytes) as FrameParseResult.Valid).frame
        val forgedAad = SecureFrameCodec.encodeHeaderAad(
            protocolVersion = SecurityConstants.PROTOCOL_VERSION,
            direction = parsed2.direction,
            roomId = parsed2.roomId,
            sessionId = parsed2.sessionId,
            senderPeerId = parsed2.senderPeerId,
            receiverPeerId = parsed2.receiverPeerId,
            sequenceNumber = 999_999L
        )
        val forgedHighSeqFrame = SecureFrameCodec.encodeFrame(forgedAad, parsed2.ciphertext)
        val rForged = bobChan.open(forgedHighSeqFrame) as FrameOpenResult.Rejected
        assertEquals(SecurityRejectionReason.AUTHENTICATION_TAG_FAILED, rForged.reason)
        assertEquals("Forged high-sequence frame MUST NOT advance replay window", 1L, bobChan.highestAcceptedInboundSequence)

        // Valid msg-2 MUST still succeed cleanly after all forged attempts!
        val opened2 = bobChan.open(valid2.frameBytes) as FrameOpenResult.Opened
        assertEquals("msg-2", String(opened2.plaintext))
        assertEquals(2L, bobChan.highestAcceptedInboundSequence)

        // 3. Truncated frame -> MALFORMED_FRAME
        val truncated = valid2.frameBytes.copyOf(valid2.frameBytes.size - 10)
        assertEquals(SecurityRejectionReason.MALFORMED_FRAME, (bobChan.open(truncated) as FrameOpenResult.Rejected).reason)

        // 4. Trailing garbage bytes -> MALFORMED_FRAME
        val trailing = valid2.frameBytes + byteArrayOf(0x00, 0x01)
        assertEquals(SecurityRejectionReason.MALFORMED_FRAME, (bobChan.open(trailing) as FrameOpenResult.Rejected).reason)

        // 5. Unknown protocol version (99) -> UNSUPPORTED_PROTOCOL_VERSION
        val badVersion = valid2.frameBytes.copyOf().also {
            it[4] = 0
            it[5] = 99
        }
        assertEquals(SecurityRejectionReason.UNSUPPORTED_PROTOCOL_VERSION, (bobChan.open(badVersion) as FrameOpenResult.Rejected).reason)

        // 6. Oversized frame (> 1 MiB) -> FRAME_TOO_LARGE
        val oversized = ByteArray(SecurityConstants.MAX_FRAME_SIZE_BYTES + 1)
        assertEquals(SecurityRejectionReason.FRAME_TOO_LARGE, (bobChan.open(oversized) as FrameOpenResult.Rejected).reason)

        aliceChan.closeAndZeroize()
        bobChan.closeAndZeroize()
    }

    @Test
    fun slidingWindowAntiReplay_acceptsReorderedWithinWindowRejectsDuplicatesAndStale() {
        val windowSize = 32
        val (aliceChan, bobChan) = establishVerifiedPair(replayWindowSize = windowSize)

        val frames = (1..40).map { idx ->
            (aliceChan.seal("packet-$idx".toByteArray()) as FrameSealResult.Sealed)
        }

        // Deliver packet 5 first, then out-of-order 3, 4, 2, 1
        assertTrue(bobChan.open(frames[4].frameBytes) is FrameOpenResult.Opened)
        assertEquals(5L, bobChan.highestAcceptedInboundSequence)
        for (i in listOf(2, 3, 1, 0)) {
            val res = bobChan.open(frames[i].frameBytes) as FrameOpenResult.Opened
            assertEquals("packet-${i + 1}", String(res.plaintext))
        }

        // Replay of packet 3 MUST be rejected as REPLAY_DETECTED
        val dup = bobChan.open(frames[2].frameBytes) as FrameOpenResult.Rejected
        assertEquals(SecurityRejectionReason.REPLAY_DETECTED, dup.reason)

        // Advance to packet 40 (highest=40, window=32 covers [9..40])
        assertTrue(bobChan.open(frames[39].frameBytes) is FrameOpenResult.Opened)
        assertEquals(40L, bobChan.highestAcceptedInboundSequence)

        // Unseen packet 6 is now outside the 32-packet window (40 - 6 = 34 >= 32) -> STALE_SEQUENCE_OUTSIDE_WINDOW
        val stale = bobChan.open(frames[5].frameBytes) as FrameOpenResult.Rejected
        assertEquals(SecurityRejectionReason.STALE_SEQUENCE_OUTSIDE_WINDOW, stale.reason)

        // Unseen packet 10 is inside the window (40 - 10 = 30 < 32) -> accepted once, then rejected on replay
        val inWindow = bobChan.open(frames[9].frameBytes) as FrameOpenResult.Opened
        assertEquals("packet-10", String(inWindow.plaintext))
        val replayInWindow = bobChan.open(frames[9].frameBytes) as FrameOpenResult.Rejected
        assertEquals(SecurityRejectionReason.REPLAY_DETECTED, replayInWindow.reason)

        aliceChan.closeAndZeroize()
        bobChan.closeAndZeroize()
    }

    @Test
    fun reflectionAndCrossSessionAndCrossRoomIsolation_strictlyEnforced() {
        val (aliceA, bobA) = establishVerifiedPair(RoomId("room-A"), SessionId("sess-A"), seed = 1101L)
        val (aliceB, bobB) = establishVerifiedPair(RoomId("room-B"), SessionId("sess-B"), seed = 1102L)

        // 1. Reflection attack: Alice's own outbound frame bounced back to Alice -> INVALID_DIRECTION
        val aliceFrame = (aliceA.seal("to-bob".toByteArray()) as FrameSealResult.Sealed).frameBytes
        val reflected = aliceA.open(aliceFrame) as FrameOpenResult.Rejected
        assertEquals(SecurityRejectionReason.INVALID_DIRECTION, reflected.reason)

        // 2. Cross-room / cross-session replay: Room A / Session A frame replayed into Room B / Session B -> ROOM_OR_SESSION_MISMATCH
        val crossRoom = bobB.open(aliceFrame) as FrameOpenResult.Rejected
        assertEquals(SecurityRejectionReason.ROOM_OR_SESSION_MISMATCH, crossRoom.reason)

        // Legitimate receiver in Session A still opens cleanly
        val ok = bobA.open(aliceFrame) as FrameOpenResult.Opened
        assertEquals("to-bob", String(ok.plaintext))

        aliceA.closeAndZeroize()
        bobA.closeAndZeroize()
        aliceB.closeAndZeroize()
        bobB.closeAndZeroize()
    }

    @Test
    fun nonceExhaustionLimit_triggersRekeyRequiredAndBlocksFurtherSealing() {
        val (aliceChan, bobChan) = establishVerifiedPair(maxMessagesPerSession = 5L)

        repeat(5) { idx ->
            val res = aliceChan.seal("m-$idx".toByteArray())
            assertTrue(res is FrameSealResult.Sealed)
            val opened = bobChan.open((res as FrameSealResult.Sealed).frameBytes)
            assertTrue(opened is FrameOpenResult.Opened)
        }
        assertTrue(aliceChan.isRekeyRequired())

        val sixth = aliceChan.seal("m-6".toByteArray())
        assertTrue(sixth is FrameSealResult.RekeyRequired)
        val rekey = sixth as FrameSealResult.RekeyRequired
        assertEquals(5L, rekey.messagesSent)
        assertEquals(5L, rekey.maxMessagesPerSession)

        // Closed channel rejects both seal and open
        aliceChan.closeAndZeroize()
        assertEquals(SecurityRejectionReason.SESSION_CLOSED, (aliceChan.seal("after-close".toByteArray()) as FrameSealResult.Rejected).reason)
        bobChan.closeAndZeroize()
        assertEquals(SecurityRejectionReason.SESSION_CLOSED, (bobChan.open(ByteArray(32)) as FrameOpenResult.Rejected).reason)
    }

    @Test
    fun raftRpcBinaryCodec_roundTripsAllTenMessageSubtypesAndRejectsCorruption() {
        val persianEnvelope = VersionedPayloadEnvelope(
            schemaVersion = 1,
            contentType = VersionedPayloadEnvelope.CONTENT_TYPE_GOVERNANCE_COMMAND,
            payload = "سلام دنیای جمع‌بازی".toByteArray(Charsets.UTF_8)
        )
        val entry = RaftLogEntry(
            index = 7L,
            term = 3L,
            type = RaftLogEntryType.COMMAND,
            actionId = ActionId("act-42"),
            envelope = persianEnvelope
        )
        val messages: List<RaftMessage> = listOf(
            RaftMessage.PreVoteRequest(2L, RaftNodeId("n1"), 5L, 1L),
            RaftMessage.PreVoteResponse(2L, RaftNodeId("n2"), true),
            RaftMessage.RequestVoteRequest(3L, RaftNodeId("n1"), 6L, 2L, isLeadershipTransfer = true),
            RaftMessage.RequestVoteResponse(3L, RaftNodeId("n2"), false),
            RaftMessage.AppendEntriesRequest(3L, RaftNodeId("n1"), 6L, 2L, listOf(entry), 6L),
            RaftMessage.AppendEntriesResponse(3L, RaftNodeId("n2"), true, 7L, conflictTerm = 2L, conflictIndex = 4L),
            RaftMessage.TimeoutNowRequest(3L, RaftNodeId("n1")),
            RaftMessage.TimeoutNowResponse(3L, RaftNodeId("n2"), true, reason = null),
            RaftMessage.InstallSnapshotRequest(
                term = 3L,
                leaderId = RaftNodeId("n1"),
                metadata = RaftSnapshotMetadata(10L, 3L, "cfg-v1"),
                offset = 0L,
                data = byteArrayOf(1, 2, 3, 4),
                done = true
            ),
            RaftMessage.InstallSnapshotResponse(3L, RaftNodeId("n2"), false, "not-enabled")
        )

        for (msg in messages) {
            val encoded = RaftRpcBinaryCodec.encode(msg)
            val decoded = RaftRpcBinaryCodec.decode(encoded)
            assertEquals("Round-trip mismatch for ${msg::class.simpleName}", msg, decoded)
            // Determinism check
            assertArrayEquals(encoded, RaftRpcBinaryCodec.encode(decoded))
        }

        // Corrupt magic and truncated payload MUST throw PayloadEnvelopeCodecException cleanly
        val sample = RaftRpcBinaryCodec.encode(messages.first())
        val badMagic = sample.copyOf().also { it[0] = 'X'.code.toByte() }
        try {
            RaftRpcBinaryCodec.decode(badMagic)
            fail("Expected PayloadEnvelopeCodecException for invalid magic")
        } catch (_: PayloadEnvelopeCodecException) {
            // Expected
        }
        try {
            RaftRpcBinaryCodec.decode(sample.copyOf(5))
            fail("Expected PayloadEnvelopeCodecException for truncated payload")
        } catch (_: PayloadEnvelopeCodecException) {
            // Expected
        }
    }
}
