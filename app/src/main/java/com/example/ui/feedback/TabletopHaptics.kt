package com.example.ui.feedback

import android.os.Build
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import com.example.ui.session.LocalTabletopHapticsEnabled

/**
 * Tactile haptic helper for tabletop interactions, strictly honoring the user's haptics toggle
 * and guarding Android View/Compose haptic APIs so Robolectric tests remain safe.
 */
@Stable
class TabletopHaptics(
    private val enabled: Boolean,
    private val hapticFeedback: HapticFeedback,
    private val view: View?
) {
    private var lastChalkTickMs: Long = 0L

    /**
     * Subtle click for selecting a card, tapping a combo suggestion, or drawing a line segment.
     */
    fun lightTap() {
        if (!enabled) return
        runCatching {
            val performed = view?.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) == true
            if (!performed) {
                hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }

    /**
     * Pronounced celebratory pulse for Sur, Jack Sur, capturing a box, calling UNO, or winning.
     */
    fun accentPulse() {
        if (!enabled) return
        runCatching {
            val performed = view?.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) == true
            if (!performed) {
                hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
            }
        }
    }

    /**
     * Sharp, tactile hand-slap impact for DastehJoor slap race, Bluff stamp slam, or buzzer press.
     */
    fun slapImpact() {
        if (!enabled) return
        runCatching {
            val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.CONFIRM
            } else {
                HapticFeedbackConstants.LONG_PRESS
            }
            val performed = view?.performHapticFeedback(constant) == true
            if (!performed) {
                hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
            }
        }
    }

    /**
     * Ultra-light micro-tick for continuous chalkboard strokes, rate-limited so drawing stays silky.
     */
    fun chalkMicroTick(minIntervalMs: Long = CHALK_TICK_MIN_INTERVAL_MS) {
        if (!enabled) return
        val nowMs = runCatching { SystemClock.elapsedRealtime() }.getOrDefault(0L)
        if (nowMs > 0L && lastChalkTickMs > 0L && (nowMs - lastChalkTickMs) < minIntervalMs) return
        lastChalkTickMs = nowMs
        runCatching {
            val performed = view?.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) == true
            if (!performed) {
                hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }

    /**
     * Suspenseful double-beat heartbeat pulse for GolYaPooch fist-open reveals or sudden-death tension.
     */
    fun revealHeartbeat() {
        if (!enabled) return
        runCatching {
            val targetView = view
            val performedFirst = targetView?.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY) == true
            if (!performedFirst) {
                hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
            } else {
                targetView.postDelayed({
                    if (!enabled) return@postDelayed
                    runCatching {
                        targetView.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    }
                }, HEARTBEAT_SECOND_BEAT_DELAY_MS)
            }
        }
    }

    /**
     * Distinct muted error thud for wrong guesses, false slaps, or rejected actions.
     */
    fun wrongThud() {
        if (!enabled) return
        runCatching {
            val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.REJECT
            } else {
                HapticFeedbackConstants.LONG_PRESS
            }
            val performed = view?.performHapticFeedback(constant) == true
            if (!performed) {
                hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
            }
        }
    }

    /**
     * Celebratory burst pulse for podium wins, Sur streaks, and exact-guess victories.
     */
    fun celebrationBurst() {
        if (!enabled) return
        runCatching {
            val targetView = view
            val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.CONFIRM
            } else {
                HapticFeedbackConstants.LONG_PRESS
            }
            val performedFirst = targetView?.performHapticFeedback(constant) == true
            if (!performedFirst) {
                hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
            } else {
                targetView.postDelayed({
                    if (!enabled) return@postDelayed
                    runCatching {
                        targetView.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    }
                }, CELEBRATION_SECOND_PULSE_DELAY_MS)
            }
        }
    }

    companion object {
        internal const val CHALK_TICK_MIN_INTERVAL_MS = 65L
        internal const val HEARTBEAT_SECOND_BEAT_DELAY_MS = 140L
        internal const val CELEBRATION_SECOND_PULSE_DELAY_MS = 110L
    }
}

@Composable
fun rememberTabletopHaptics(
    enabled: Boolean = LocalTabletopHapticsEnabled.current
): TabletopHaptics {
    val hapticFeedback = LocalHapticFeedback.current
    val view = LocalView.current
    return remember(enabled, hapticFeedback, view) {
        TabletopHaptics(
            enabled = enabled,
            hapticFeedback = hapticFeedback,
            view = view
        )
    }
}
