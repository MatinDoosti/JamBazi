package com.example.ui.feedback

import android.content.Context
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.R
import com.example.ui.motion.GameSfxSynthesizer
import java.util.EnumMap

/**
 * افکت‌های صوتی کوتاه و سبک گیم‌پلی «جمع‌بازی».
 */
enum class JamBaziSoundEffect {
    CARD_DEAL_FLICK,
    CARD_PLAY_DROP,
    CARD_CAPTURE_SWEEP,
    SUR_CELEBRATION,
    UNO_SHOUT,
    LINE_DRAW_TICK,
    BOX_CLAIM_POP,
    DICE_ROLL,
    TURN_CHIME,
    MATCH_VICTORY,
    PENALTY;

    companion object {
        val CARD_PLAY: JamBaziSoundEffect get() = CARD_PLAY_DROP
        val CARD_FLICK: JamBaziSoundEffect get() = CARD_DEAL_FLICK
        val TURN_ALERT: JamBaziSoundEffect get() = TURN_CHIME
        val WIN: JamBaziSoundEffect get() = MATCH_VICTORY
    }
}

/**
 * کنترلر سبک صدا (متصل به `SoundPool` مشترک [GameSfxSynthesizer]) و بازخورد لمسی (`Haptics`)
 * که مستقیماً به ترجیحات `soundEffectsEnabled` و `hapticsEnabled` در DataStore متصل است.
 */
class JamBaziFeedbackController(context: Context) {
    private val appContext = context.applicationContext

    @Volatile
    var soundEnabled: Boolean = true
        set(value) {
            field = value
            GameSfxSynthesizer.isEnabled = value
        }

    @Volatile
    var hapticsEnabled: Boolean = true

    private val lastPlayedMs = EnumMap<JamBaziSoundEffect, Long>(JamBaziSoundEffect::class.java)

    private fun rawResFor(effect: JamBaziSoundEffect): Int = when (effect) {
        JamBaziSoundEffect.CARD_DEAL_FLICK -> R.raw.sfx_card_flick
        JamBaziSoundEffect.CARD_PLAY_DROP -> R.raw.sfx_card_play
        JamBaziSoundEffect.CARD_CAPTURE_SWEEP -> R.raw.sfx_card_capture
        JamBaziSoundEffect.SUR_CELEBRATION -> R.raw.sfx_sur_celebration
        JamBaziSoundEffect.UNO_SHOUT -> R.raw.sfx_uno_shout
        JamBaziSoundEffect.LINE_DRAW_TICK -> R.raw.sfx_line_draw_tick
        JamBaziSoundEffect.BOX_CLAIM_POP -> R.raw.sfx_box_claim_pop
        JamBaziSoundEffect.DICE_ROLL -> R.raw.sfx_dice_roll
        JamBaziSoundEffect.TURN_CHIME -> R.raw.sfx_turn_alert
        JamBaziSoundEffect.MATCH_VICTORY -> R.raw.sfx_win
        JamBaziSoundEffect.PENALTY -> R.raw.sfx_penalty
    }

    fun playCue(
        effect: JamBaziSoundEffect,
        view: View? = null,
        strongHaptic: Boolean = false
    ) {
        if (soundEnabled) {
            val nowMs = System.currentTimeMillis()
            val prevMs = synchronized(lastPlayedMs) { lastPlayedMs[effect] ?: 0L }
            val cooldownMs = when (effect) {
                JamBaziSoundEffect.CARD_DEAL_FLICK -> 110L
                JamBaziSoundEffect.CARD_PLAY_DROP -> 75L
                else -> 60L
            }
            if (nowMs - prevMs >= cooldownMs) {
                synchronized(lastPlayedMs) { lastPlayedMs[effect] = nowMs }
                val vol = when (effect) {
                    JamBaziSoundEffect.CARD_DEAL_FLICK -> 0.28f
                    JamBaziSoundEffect.TURN_CHIME -> 0.50f
                    else -> 0.62f
                }
                GameSfxSynthesizer.playRawResource(
                    context = appContext,
                    rawResId = rawResFor(effect),
                    gainMultiplier = vol
                )
            }
        }
        if (hapticsEnabled && view != null) {
            runCatching {
                val flag = if (strongHaptic) {
                    HapticFeedbackConstants.LONG_PRESS
                } else {
                    HapticFeedbackConstants.KEYBOARD_TAP
                }
                view.performHapticFeedback(flag)
            }
        }
    }

    fun triggerHapticOnly(view: View?, strong: Boolean = false) {
        if (!hapticsEnabled || view == null) return
        runCatching {
            val flag = if (strong) {
                HapticFeedbackConstants.LONG_PRESS
            } else {
                HapticFeedbackConstants.KEYBOARD_TAP
            }
            view.performHapticFeedback(flag)
        }
    }

    fun release() {
        GameSfxSynthesizer.release()
    }
}

val LocalJamBaziFeedback = staticCompositionLocalOf<JamBaziFeedbackController?> { null }
