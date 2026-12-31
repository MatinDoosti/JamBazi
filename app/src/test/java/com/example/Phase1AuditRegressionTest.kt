package com.example

import com.example.game.codenames.CodenamesCommand
import com.example.game.codenames.CodenamesConfig
import com.example.game.codenames.CodenamesStateMachine
import com.example.game.core.GameParticipantSnapshot
import com.example.game.core.GameSessionContext
import com.example.game.core.GameTransitionOutcome
import com.example.game.mafia.MafiaNightActionPayload
import com.example.game.mafia.MafiaNightActionPayloadCodec
import com.example.game.mafia.MafiaNightActionType
import com.example.game.mafia.MafiaPrivateRoleCard
import com.example.game.mafia.MafiaPrivateRoleCardCodec
import com.example.game.mafia.MafiaRole
import com.example.game.spy.SpyPrivateRoleCard
import com.example.game.spy.SpyPrivateRoleCardCodec
import com.example.game.spy.SpySecretRole
import com.example.game.spy.SpyVariantMode
import com.example.game.trivia.TriviaQuestionBank
import com.example.governance.ParticipantStatus
import com.example.governance.PlayerId
import com.example.governance.RoomGovernanceCodec
import com.example.governance.RoomGovernanceMode
import com.example.governance.RoomId
import com.example.raft.model.ActionId
import com.example.raft.model.PayloadEnvelopeCodecException
import com.example.raft.model.VersionedPayloadEnvelope
import com.example.session.games.SessionBotCoordinator
import com.example.transport.relay.RelayEndpointConfig
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regression tests for Phase 1 critical fixes identified in the complete project audit.
 */
class Phase1AuditRegressionTest {

    @Test(expected = PayloadEnvelopeCodecException::class)
    fun governanceCodec_rejectsUnboundedCustomOptionsCountWithoutOom() {
        val baos = ByteArrayOutputStream()
        DataOutputStream(baos).use { dos ->
            dos.writeInt(0x4A424731) // "JBG1"
            dos.writeInt(1) // schemaVersion
            dos.writeByte(7) // OP_UPDATE_LOBBY_SETTINGS
            writeUtf8(dos, "p1")
            writeUtf8(dos, "uno")
            dos.writeInt(4) // maxPlayers
            dos.writeInt(2) // minPlayersToStart
            dos.writeInt(Int.MAX_VALUE) // malicious customOptions count
        }
        val env = VersionedPayloadEnvelope(
            schemaVersion = RoomGovernanceCodec.SCHEMA_VERSION,
            contentType = VersionedPayloadEnvelope.CONTENT_TYPE_GOVERNANCE_COMMAND,
            payload = baos.toByteArray()
        )
        RoomGovernanceCodec.decodeFromEnvelope(env)
    }

    @Test
    fun mafiaPrivateCodecs_padToFixedLengthsAcrossRolesAndNightActions() {
        val citizen = MafiaPrivateRoleCard(role = MafiaRole.CITIZEN, mafiaTeammateIds = emptyList())
        val godfather = MafiaPrivateRoleCard(
            role = MafiaRole.GODFATHER,
            mafiaTeammateIds = listOf(PlayerId("peer-0001"), PlayerId("peer-0002"), PlayerId("peer-0003"))
        )
        val encCitizen = MafiaPrivateRoleCardCodec.encode(citizen)
        val encGodfather = MafiaPrivateRoleCardCodec.encode(godfather)
        assertEquals(encCitizen.size, encGodfather.size)
        assertEquals(citizen, MafiaPrivateRoleCardCodec.decode(encCitizen))
        assertEquals(godfather, MafiaPrivateRoleCardCodec.decode(encGodfather))

        val sleep = MafiaNightActionPayload(1, PlayerId("p1"), MafiaNightActionType.CITIZEN_SLEEP, null)
        val kill = MafiaNightActionPayload(1, PlayerId("p2"), MafiaNightActionType.MAFIA_VOTE_KILL, PlayerId("peer-long-target-99"))
        val encSleep = MafiaNightActionPayloadCodec.encode(sleep)
        val encKill = MafiaNightActionPayloadCodec.encode(kill)
        assertEquals(encSleep.size, encKill.size)
        assertEquals(sleep, MafiaNightActionPayloadCodec.decode(encSleep))
        assertEquals(kill, MafiaNightActionPayloadCodec.decode(encKill))
    }

    @Test
    fun spyPrivateRoleCardCodec_padsToFixedLengthAcrossAllRoles() {
        val citizen = SpyPrivateRoleCard(
            roundIndex = 1,
            isSpy = false,
            locationId = "loc_airport",
            locationNameFa = "فرودگاه بین‌المللی",
            locationCategoryFa = "سفر",
            roleNameFa = "خلبان ارشد",
            fellowSpyNamesFa = emptyList(),
            variantMode = SpyVariantMode.CLASSIC_ROLES,
            secretRole = SpySecretRole.CITIZEN
        )
        val spy = SpyPrivateRoleCard(
            roundIndex = 1,
            isSpy = true,
            locationId = null,
            locationNameFa = null,
            locationCategoryFa = null,
            roleNameFa = null,
            fellowSpyNamesFa = emptyList(),
            variantMode = SpyVariantMode.CLASSIC_ROLES,
            secretRole = SpySecretRole.SPY
        )
        val informant = SpyPrivateRoleCard(
            roundIndex = 1,
            isSpy = false,
            locationId = "loc_airport",
            locationNameFa = "فرودگاه بین‌المللی",
            locationCategoryFa = "سفر",
            roleNameFa = "مخبر",
            fellowSpyNamesFa = emptyList(),
            variantMode = SpyVariantMode.BLACK_SPY,
            secretRole = SpySecretRole.INFORMANT,
            knownSpyNamesFa = listOf("علی رضایی", "سارا محمدی")
        )
        val e1 = SpyPrivateRoleCardCodec.encode(citizen)
        val e2 = SpyPrivateRoleCardCodec.encode(spy)
        val e3 = SpyPrivateRoleCardCodec.encode(informant)
        assertEquals(e1.size, e2.size)
        assertEquals(e2.size, e3.size)
        assertEquals(citizen, SpyPrivateRoleCardCodec.decode(e1))
        assertEquals(spy, SpyPrivateRoleCardCodec.decode(e2))
        assertEquals(informant, SpyPrivateRoleCardCodec.decode(e3))
    }

    @Test
    fun triviaQuestionBank_shufflesOptionsUniformlyAcrossIndices() {
        val deck = TriviaQuestionBank.buildBalancedDeck(count = 200, seed = 42L)
        assertEquals(200, deck.size)
        val counts = IntArray(4)
        for (q in deck) {
            assertTrue(q.correctIndex in 0..3)
            counts[q.correctIndex]++
        }
        // Previously option 1 was ~64.7% and option 3 was ~0.3%; verify healthy distribution across all 4 slots.
        for (i in 0..3) {
            assertTrue("Expected index $i count >= 25 out of 200, got ${counts[i]}", counts[i] >= 25)
        }
    }

    @Test
    fun sessionBotCoordinator_tracksIndependentConcurrentTimers() {
        val coord = SessionBotCoordinator()
        // Bot A and Bot B both schedule at t=1000 with delay 500 -> ready at 1500
        assertFalse(coord.isTurnReady("botA", nowMs = 1_000L) { 500L })
        assertFalse(coord.isTurnReady("botB", nowMs = 1_000L) { 500L })
        // Polling both again at t=1200 must NOT reset each other's deadline
        assertFalse(coord.isTurnReady("botA", nowMs = 1_200L) { 500L })
        assertFalse(coord.isTurnReady("botB", nowMs = 1_200L) { 500L })
        // At t=1500 both become ready cleanly
        assertTrue(coord.isTurnReady("botA", nowMs = 1_500L) { 500L })
        assertTrue(coord.isTurnReady("botB", nowMs = 1_500L) { 500L })
    }

    @Test
    fun relayEndpointConfig_parsesBracketedIpv6Addresses() {
        val parsed = RelayEndpointConfig.parse("tls://[::1]:8443").getOrThrow()
        assertEquals("::1", parsed.host)
        assertEquals(8443, parsed.port)
        assertTrue(parsed.useTls)
        assertEquals("tls://[::1]:8443", parsed.toUriString())

        val defaultPort = RelayEndpointConfig.parse("tcp://[2001:db8::1]").getOrThrow()
        assertEquals("2001:db8::1", defaultPort.host)
        assertEquals(RelayEndpointConfig.DEFAULT_TLS_PORT, defaultPort.port)
        assertFalse(defaultPort.useTls)
    }

    @Test
    fun codenames_rejectsCancelWhenDealerIsStillAvailable() {
        val participants = listOf("p1", "p2", "p3", "p4").mapIndexed { idx, id ->
            GameParticipantSnapshot(
                playerId = PlayerId(id),
                displayName = "بازیکن ${idx + 1}",
                joinOrder = idx.toLong(),
                status = ParticipantStatus.ACTIVE
            )
        }
        val sm = CodenamesStateMachine(
            rawConfig = CodenamesConfig(),
            initialParticipants = participants,
            matchSeed = ByteArray(32) { it.toByte() }
        )
        val ctx = GameSessionContext(
            roomId = RoomId("room-cn-audit"),
            governanceMode = RoomGovernanceMode.PLAYER_HOST,
            humanHostPlayerId = PlayerId("p1"),
            participants = participants.associateBy { it.playerId },
            logIndex = 1L,
            logTerm = 1L
        )
        val outcome = sm.applyCommand(
            ctx,
            ActionId("cn-cancel-test"),
            CodenamesCommand.CancelRoundDealerUnavailable(nowLogicalMs = 1_000L)
        )
        assertTrue(outcome is GameTransitionOutcome.Rejected)
        assertEquals("DEALER_STILL_AVAILABLE", (outcome as GameTransitionOutcome.Rejected).reason)
    }

    private fun writeUtf8(dos: DataOutputStream, value: String) {
        val bytes = value.toByteArray(Charsets.UTF_8)
        dos.writeInt(bytes.size)
        dos.write(bytes)
    }
}
