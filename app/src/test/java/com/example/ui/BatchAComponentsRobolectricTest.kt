package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.example.ui.components.BezierArcFlightOverlay
import com.example.ui.components.LocalTabletopAnimationsEnabled
import com.example.ui.components.ShockwaveRippleOverlay
import com.example.ui.components.VictoryCelebrationOverlay
import com.example.ui.components.evaluateQuadraticBezier
import com.example.ui.components.rememberTimerUrgencyPulse
import com.example.ui.components.screenRecoil
import com.example.ui.feedback.TabletopHaptics
import com.example.ui.motion.ConfettiCannonOverlay
import com.example.ui.motion.GamePacingConfig
import com.example.ui.session.shouldShowCardBackPicker
import com.example.ui.theme.GameSurfaceTheme
import com.example.ui.theme.GameTableBackground
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BatchAComponentsRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class RecordingHapticFeedback : HapticFeedback {
        val calls = mutableListOf<HapticFeedbackType>()
        override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
            calls += hapticFeedbackType
        }
    }

    @Test
    fun tabletopHaptics_semanticHelpersRespectEnabledToggle() {
        val disabledSpy = RecordingHapticFeedback()
        val disabled = TabletopHaptics(enabled = false, hapticFeedback = disabledSpy, view = null)
        disabled.slapImpact()
        disabled.chalkMicroTick(minIntervalMs = 0L)
        disabled.revealHeartbeat()
        disabled.wrongThud()
        disabled.celebrationBurst()
        assertTrue(disabledSpy.calls.isEmpty())

        val enabledSpy = RecordingHapticFeedback()
        val enabled = TabletopHaptics(enabled = true, hapticFeedback = enabledSpy, view = null)
        enabled.slapImpact()
        enabled.chalkMicroTick(minIntervalMs = 0L)
        enabled.revealHeartbeat()
        enabled.wrongThud()
        enabled.celebrationBurst()
        assertEquals(5, enabledSpy.calls.size)
        assertEquals(HapticFeedbackType.LongPress, enabledSpy.calls[0])
        assertEquals(HapticFeedbackType.TextHandleMove, enabledSpy.calls[1])
        assertEquals(HapticFeedbackType.LongPress, enabledSpy.calls[2])
        assertEquals(HapticFeedbackType.LongPress, enabledSpy.calls[3])
        assertEquals(HapticFeedbackType.LongPress, enabledSpy.calls[4])
    }

    @Test
    fun shouldShowCardBackPicker_includesKahrobaBluffAndDastehJoor() {
        assertTrue(shouldShowCardBackPicker(""))
        assertTrue(shouldShowCardBackPicker("chahar_barg"))
        assertTrue(shouldShowCardBackPicker("haft_khabis"))
        assertTrue(shouldShowCardBackPicker("hokm"))
        assertTrue(shouldShowCardBackPicker("uno"))
        assertTrue(shouldShowCardBackPicker("bluff"))
        assertTrue(shouldShowCardBackPicker("kahroba"))
        assertTrue(shouldShowCardBackPicker("dasteh_joor"))

        assertFalse(shouldShowCardBackPicker("chess"))
        assertFalse(shouldShowCardBackPicker("trivia"))
        assertFalse(shouldShowCardBackPicker("daberna"))
    }

    @Test
    fun evaluateQuadraticBezier_matchesEndpointsAndControlArch() {
        val start = Offset(0f, 100f)
        val control = Offset(50f, 0f)
        val end = Offset(100f, 100f)

        assertEquals(start, evaluateQuadraticBezier(start, control, end, 0f))
        assertEquals(end, evaluateQuadraticBezier(start, control, end, 1f))
        val mid = evaluateQuadraticBezier(start, control, end, 0.5f)
        assertEquals(50f, mid.x, 0.001f)
        assertEquals(50f, mid.y, 0.001f)
    }

    @Test
    fun confettiAndVictoryOverlays_honorReducedMotionGuard() {
        val prevInstant = GamePacingConfig.instantForTests
        GamePacingConfig.instantForTests = false
        try {
            composeRule.setContent {
                CompositionLocalProvider(LocalTabletopAnimationsEnabled provides false) {
                    Box(modifier = Modifier.size(300.dp)) {
                        ConfettiCannonOverlay(active = true)
                        VictoryCelebrationOverlay(visible = true)
                    }
                }
            }
            composeRule.onNodeWithTag("confetti_cannon_overlay").assertDoesNotExist()
            composeRule.onNodeWithTag("victory_celebration_overlay").assertDoesNotExist()
        } finally {
            GamePacingConfig.instantForTests = prevInstant
        }
    }

    @Test
    fun newGameSurfaceThemes_renderCleanlyInsideGameTableBackground() {
        composeRule.setContent {
            Column(modifier = Modifier.size(width = 360.dp, height = 640.dp)) {
                GameTableBackground(
                    theme = GameSurfaceTheme.CHALKBOARD_GREEN,
                    modifier = Modifier.fillMaxWidth().height(120.dp)
                ) {
                    Text("تخته سبز")
                }
                GameTableBackground(
                    theme = GameSurfaceTheme.CHALKBOARD_BLACK,
                    modifier = Modifier.fillMaxWidth().height(120.dp)
                ) {
                    Text("تخته مشکی")
                }
                GameTableBackground(
                    theme = GameSurfaceTheme.SLAP_FELT_EMERALD,
                    modifier = Modifier.fillMaxWidth().height(120.dp)
                ) {
                    Text("نمد دسته‌جور")
                }
                GameTableBackground(
                    theme = GameSurfaceTheme.NOIR_NIGHT,
                    modifier = Modifier.fillMaxWidth().height(120.dp)
                ) {
                    Text("شب نوآر")
                }
            }
        }
        composeRule.onNodeWithText("تخته سبز").assertIsDisplayed()
        composeRule.onNodeWithText("تخته مشکی").assertIsDisplayed()
        composeRule.onNodeWithText("نمد دسته‌جور").assertIsDisplayed()
        composeRule.onNodeWithText("شب نوآر").assertIsDisplayed()
    }

    @Test
    fun motionPrimitivesAndTimerUrgencyPulse_composeAndRespectReducedMotion() {
        val prevInstant = GamePacingConfig.instantForTests
        GamePacingConfig.instantForTests = false
        var trigger by mutableIntStateOf(0)
        var capturedUrgent = false
        var capturedPulseScale = 0f

        try {
            composeRule.setContent {
                CompositionLocalProvider(LocalTabletopAnimationsEnabled provides false) {
                    val urgency = rememberTimerUrgencyPulse(
                        phaseInstanceKey = "phase_1",
                        baseRemainingMs = 4_000L,
                        totalDurationMs = 15_000L,
                        isActive = true,
                        urgentThresholdSec = 10,
                        soundEffectsEnabled = false
                    )
                    capturedUrgent = urgency.isUrgent
                    capturedPulseScale = urgency.pulseScale.value

                    Box(
                        modifier = Modifier
                            .size(320.dp)
                            .screenRecoil(triggerKey = trigger, vignetteColor = Color.Red)
                            .graphicsLayer {
                                val s = urgency.pulseScale.value
                                scaleX = s
                                scaleY = s
                            }
                    ) {
                        ShockwaveRippleOverlay(triggerKey = trigger)
                        BezierArcFlightOverlay(
                            flightKey = null,
                            startFraction = Offset(0.1f, 0.8f),
                            endFraction = Offset(0.9f, 0.2f)
                        ) {
                            Text("کارت")
                        }
                        Text("آماده")
                    }
                }
            }

            composeRule.waitForIdle()
            assertTrue(capturedUrgent)
            assertEquals(1f, capturedPulseScale, 0.001f)
            composeRule.onNodeWithText("آماده").assertIsDisplayed()
            composeRule.onNodeWithTag("shockwave_ripple_overlay").assertExists()
            composeRule.onNodeWithTag("bezier_arc_flight_overlay").assertExists()

            composeRule.runOnIdle { trigger += 1 }
            composeRule.waitForIdle()
            composeRule.onNodeWithText("آماده").assertIsDisplayed()
        } finally {
            GamePacingConfig.instantForTests = prevInstant
        }
    }
}
