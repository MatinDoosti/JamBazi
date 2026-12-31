package com.example.game.takhtehgachi

import com.example.transport.relay.RelayProtocolCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sin

class TakhtehGachiStrokeCodecTest {

    @Test
    fun rdpSimplification_reducesCollinearSamplesSignificantly() {
        val raw = (0..100).map { i ->
            // Straight horizontal line with tiny wobble under epsilon=4
            ChalkPoint(x = i * 10, y = 500 + if (i % 2 == 0) 1 else -1)
        }
        val simplified = TakhtehGachiStrokeCodec.simplifyRdp(raw, epsilon = 4.0)
        assertTrue("Expected RDP to shrink 101 collinear points dramatically, got ${simplified.size}", simplified.size <= 4)
        assertEquals(ChalkPoint(0, 501), simplified.first())
        assertEquals(ChalkPoint(1000, 501), simplified.last())
    }

    @Test
    fun singleStrokeAndBatch_roundtripIncludingLargeDeltaEscapes() {
        val pts = listOf(
            ChalkPoint(10, 20),
            ChalkPoint(45, 50),
            ChalkPoint(900, 880), // triggers -128 escape path
            ChalkPoint(120, 140), // triggers escape again
            ChalkPoint(130, 145)
        )
        val strokes = listOf(
            ChalkStroke(strokeSeq = 1, colorIndex = 3, widthIndex = 2, isEraser = false, points = pts),
            ChalkStroke(strokeSeq = 2, colorIndex = 0, widthIndex = 1, isEraser = true, points = listOf(ChalkPoint(500, 500)))
        )
        val encoded = TakhtehGachiStrokeCodec.encodeStrokeBatch(strokes)
        val decoded = TakhtehGachiStrokeCodec.decodeStrokeBatch(encoded)
        assertEquals(strokes, decoded)
    }

    @Test
    fun liveDeltaPayload_roundtripsEndFlagAndCapsAt24Points() {
        val many = (0 until 40).map { ChalkPoint(it * 20, (500 + 200 * sin(it * 0.3)).toInt()) }
        val payload = TakhtehGachiStrokeCodec.encodeLiveDeltaPoints(
            colorIndex = 5,
            widthIndex = 0,
            isEraser = false,
            points = many,
            isStrokeEnd = true
        )
        val (stroke, isEnd) = TakhtehGachiStrokeCodec.decodeLiveDeltaPayload(payload)
        assertTrue(isEnd)
        assertEquals(5, stroke.colorIndex)
        assertEquals(0, stroke.widthIndex)
        assertEquals(TakhtehGachiStrokeCodec.MAX_LIVE_DELTA_POINTS, stroke.points.size)
    }

    @Test
    fun full24TurnMatch_staysSafelyUnder512KiBRelayFrameCeiling() {
        val typicalStrokePoints = (0 until 20).map { i -> ChalkPoint(50 + i * 25, 200 + (i % 5) * 18) }
        val strokesPerTurn = (1..60).map { seq ->
            ChalkStroke(strokeSeq = seq, colorIndex = seq % 7, widthIndex = seq % 3, isEraser = false, points = typicalStrokePoints)
        }
        val turnBytes = TakhtehGachiStrokeCodec.encodedByteSize(strokesPerTurn)
        assertTrue("Single typical 60-stroke turn should be <= 8 KiB, got $turnBytes B", turnBytes <= TakhtehGachiStrokeCodec.MAX_TURN_BYTES)

        val worstCase24Turns = 24 * TakhtehGachiStrokeCodec.MAX_TURN_BYTES
        assertTrue(
            "Worst-case 24-turn match ($worstCase24Turns B) must stay safely under 512 KiB JBRL relay frame limit",
            worstCase24Turns < RelayProtocolCodec.MAX_FRAME_BYTES - 200_000
        )
        val typical24Turns = 24 * turnBytes
        assertTrue("Typical 24-turn match ($typical24Turns B) should be well under 150 KiB", typical24Turns < 150_000)
    }
}
