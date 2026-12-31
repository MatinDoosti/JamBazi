package com.example.game.dastehjoor

import com.example.game.carddeck.DeckSlotRef
import com.example.game.carddeck.SecretCardSlotEntry
import com.example.governance.PlayerId
import com.example.raft.model.PayloadEnvelopeCodecException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class DastehJoorWireCodecTest {

    @Test
    fun roundtrip_allWireOpcodes() {
        val salt = ByteArray(16) { it.toByte() }
        val hash = ByteArray(32) { (it + 1).toByte() }
        val cmds = listOf(
            DastehJoorCommand.CommitInitialDeal(
                dealerPlayerId = PlayerId("p0"),
                roundIndex = 1,
                deckEpoch = 1,
                redealAttempt = 2,
                seatOrder = listOf(PlayerId("p0"), PlayerId("p1"), PlayerId("p2")),
                activeCategoryIds = listOf("animals", "fruits", "jobs"),
                slotCommitments = List(12) { hash },
                fullDeckCommitmentHash = hash,
                dealerSealedDeckEnvelope = byteArrayOf(1, 2, 3, 4),
                sealedInitialHandsByPlayer = mapOf(
                    PlayerId("p0") to byteArrayOf(9, 8),
                    PlayerId("p1") to byteArrayOf(7, 6),
                    PlayerId("p2") to byteArrayOf(5, 4)
                ),
                initialHandSlotRefsByPlayer = mapOf(
                    PlayerId("p0") to listOf(DeckSlotRef(1, 0), DeckSlotRef(1, 3), DeckSlotRef(1, 6), DeckSlotRef(1, 9)),
                    PlayerId("p1") to listOf(DeckSlotRef(1, 1), DeckSlotRef(1, 4), DeckSlotRef(1, 7), DeckSlotRef(1, 10)),
                    PlayerId("p2") to listOf(DeckSlotRef(1, 2), DeckSlotRef(1, 5), DeckSlotRef(1, 8), DeckSlotRef(1, 11))
                ),
                nowLogicalMs = 1234L
            ),
            DastehJoorCommand.PassCard(PlayerId("p0"), 1, 0, DeckSlotRef(1, 0), byteArrayOf(1, 2, 3), 2000L),
            DastehJoorCommand.SubmitSimultaneousPass(PlayerId("p1"), 1, 0, DeckSlotRef(1, 1), byteArrayOf(4, 5, 6), 2100L),
            DastehJoorCommand.AutoPassOnTimeout(2, 12000L, mapOf(PlayerId("p0") to byteArrayOf(7, 8))),
            DastehJoorCommand.ClaimHand(
                claimantPlayerId = PlayerId("p0"),
                roundIndex = 1,
                revealedEntries = listOf(SecretCardSlotEntry(1, 0, "animals:0", salt)),
                isBluffDeclaration = true,
                nowLogicalMs = 3000L
            ),
            DastehJoorCommand.SlapHand(PlayerId("p1"), 1, 412L, 3412L, 3420L),
            DastehJoorCommand.ResolveSlapRace(1, 9000L),
            DastehJoorCommand.ResumeAfterBluffReveal(1, 9500L),
            DastehJoorCommand.AdvanceNextRound(1, 10000L),
            DastehJoorCommand.CancelDealerUnavailable(1, 11000L)
        )
        for (cmd in cmds) {
            val encoded = DastehJoorWireCodec.encodePayload(cmd)
            val decoded = DastehJoorWireCodec.decodePayload(encoded)
            assertEquals(cmd.javaClass, decoded.javaClass)
        }
    }

    @Test
    fun localOnlyDeal_andFuzzedFrames_areRejected() {
        assertThrows(PayloadEnvelopeCodecException::class.java) {
            DastehJoorWireCodec.encodePayload(
                DastehJoorCommand.CommitLocalDeal(1, 1, 0, listOf(PlayerId("p0")), emptyList(), emptyMap())
            )
        }
        assertThrows(PayloadEnvelopeCodecException::class.java) {
            DastehJoorWireCodec.decodePayload(byteArrayOf(0, 1, 2))
        }
        val badMagic = ByteArray(16) { 0x55 }
        assertThrows(PayloadEnvelopeCodecException::class.java) {
            DastehJoorWireCodec.decodePayload(badMagic)
        }
        val valid = DastehJoorWireCodec.encodePayload(DastehJoorCommand.ResolveSlapRace(1, 10L))
        assertThrows(PayloadEnvelopeCodecException::class.java) {
            DastehJoorWireCodec.decodePayload(valid + byteArrayOf(0x7F))
        }
    }
}
