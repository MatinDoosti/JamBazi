package com.example.ui.motion

import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Unit tests for Phase 101 Step 3 (`SoundPool` WAV encoding and cooldown rate-limiter).
 */
class GameSfxSynthesizerTest {

    @Before
    fun setUp() {
        GameSfxSynthesizer.resetRateLimitsForTesting()
    }

    @Test
    fun encodeWavBytes_writesValid44ByteRiffWaveHeader() {
        val samples = ShortArray(100) { idx -> (idx * 100).toShort() }
        val sampleRate = 22_050
        val wav = GameSfxSynthesizer.encodeWavBytes(samples, sampleRate)

        assertEquals(44 + samples.size * 2, wav.size)
        assertEquals("RIFF", String(wav, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(wav, 8, 4, Charsets.US_ASCII))
        assertEquals("fmt ", String(wav, 12, 4, Charsets.US_ASCII))
        assertEquals("data", String(wav, 36, 4, Charsets.US_ASCII))

        val buf = ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(36 + samples.size * 2, buf.getInt(4))
        assertEquals(16, buf.getInt(16)) // PCM chunk size
        assertEquals(1.toShort(), buf.getShort(20)) // PCM format
        assertEquals(1.toShort(), buf.getShort(22)) // mono
        assertEquals(sampleRate, buf.getInt(24))
        assertEquals(sampleRate * 2, buf.getInt(28))
        assertEquals(2.toShort(), buf.getShort(32)) // block align
        assertEquals(16.toShort(), buf.getShort(34)) // bits per sample
        assertEquals(samples.size * 2, buf.getInt(40))
    }

    @Test
    fun shouldAllowPlayNow_enforcesCooldownPerCueAndHigherCardDealCooldown() {
        assertTrue(GameSfxSynthesizer.shouldAllowPlayNow(GameSfxCue.BUTTON_TAP, 1_000L))
        assertFalse(GameSfxSynthesizer.shouldAllowPlayNow(GameSfxCue.BUTTON_TAP, 1_020L))
        assertFalse(GameSfxSynthesizer.shouldAllowPlayNow(GameSfxCue.BUTTON_TAP, 1_034L))
        assertTrue(GameSfxSynthesizer.shouldAllowPlayNow(GameSfxCue.BUTTON_TAP, 1_035L))

        // Different cue is independent (polyphonic).
        assertTrue(GameSfxSynthesizer.shouldAllowPlayNow(GameSfxCue.DICE_ROLL, 1_036L))

        // CARD_DEAL_SOFT uses the longer 55ms cooldown.
        assertTrue(GameSfxSynthesizer.shouldAllowPlayNow(GameSfxCue.CARD_DEAL_SOFT, 2_000L))
        assertFalse(GameSfxSynthesizer.shouldAllowPlayNow(GameSfxCue.CARD_DEAL_SOFT, 2_040L))
        assertFalse(GameSfxSynthesizer.shouldAllowPlayNow(GameSfxCue.CARD_DEAL_SOFT, 2_054L))
        assertTrue(GameSfxSynthesizer.shouldAllowPlayNow(GameSfxCue.CARD_DEAL_SOFT, 2_055L))

        // CHALK_SCRATCH is rate-limited to >= 120ms so continuous strokes stay pleasant.
        assertTrue(GameSfxSynthesizer.shouldAllowPlayNow(GameSfxCue.CHALK_SCRATCH, 3_000L))
        assertFalse(GameSfxSynthesizer.shouldAllowPlayNow(GameSfxCue.CHALK_SCRATCH, 3_080L))
        assertFalse(GameSfxSynthesizer.shouldAllowPlayNow(GameSfxCue.CHALK_SCRATCH, 3_119L))
        assertTrue(GameSfxSynthesizer.shouldAllowPlayNow(GameSfxCue.CHALK_SCRATCH, 3_120L))
    }

    @Test
    fun all41SfxCues_generateNonEmptyValidPcmAndWavPayloads() {
        assertEquals(41, GameSfxCue.entries.size)
        val expectedNewCues = listOf(
            GameSfxCue.SLAP_THUD,
            GameSfxCue.HAND_BUZZER,
            GameSfxCue.CARD_PASS_WHOOSH,
            GameSfxCue.BLUFF_EXPOSE_STING,
            GameSfxCue.WRONG_BUZZ,
            GameSfxCue.CHALK_SCRATCH,
            GameSfxCue.CHALK_ERASE,
            GameSfxCue.GUESS_CORRECT_DING,
            GameSfxCue.CLOSE_GUESS_PING,
            GameSfxCue.STREAK_UP,
            GameSfxCue.TIMER_TICK_SOFT,
            GameSfxCue.TIMER_TICK_URGENT,
            GameSfxCue.EMOTE_POP,
            GameSfxCue.AWARD_STAMP
        )
        assertTrue(GameSfxCue.entries.containsAll(expectedNewCues))

        for (cue in GameSfxCue.entries) {
            val pcm = GameSfxSynthesizer.generatePcm(cue)
            assertTrue("Cue $cue generated empty PCM", pcm.isNotEmpty())
            assertTrue("Cue $cue generated silent PCM", pcm.any { it.toInt() != 0 })
            val wav = GameSfxSynthesizer.encodeWavBytes(pcm)
            assertEquals("WAV length mismatch for $cue", 44 + pcm.size * 2, wav.size)
        }
    }
}
