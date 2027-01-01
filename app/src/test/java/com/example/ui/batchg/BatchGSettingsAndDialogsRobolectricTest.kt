package com.example.ui.batchg

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.game.bluff.BluffRulesConfig
import com.example.game.bluff.BluffVariant
import com.example.game.golyapooch.GolYaPoochRulesConfig
import com.example.game.golyapooch.GolYaPoochVariant
import com.example.game.mafia.narrator.MafiaNarratorConfig
import com.example.game.mafia.narrator.MafiaNarratorEngine
import com.example.ui.bluff.BluffSettingsSheet
import com.example.ui.golyapooch.GolYaPoochSettingsSheet
import com.example.ui.khafashi.SoloKhafashiPracticeDialog
import com.example.ui.mafia.narrator.MafiaNarratorScreen
import com.example.ui.theme.JamBaziTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Robolectric UI tests verifying Batch G settings sheets, SoloKhafashiPracticeDialog,
 * and the overhauled MafiaNarratorScreen with audio-chime controls.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class BatchGSettingsAndDialogsRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun bluffSettingsSheetAppliesSelectedVariant() {
        var applied: BluffRulesConfig? = null
        composeRule.setContent {
            JamBaziTheme {
                BluffSettingsSheet(
                    currentConfig = BluffRulesConfig(),
                    onApply = { applied = it },
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithTag("bluff_settings_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("bluff_variant_FAST_32_DECK").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bluff_settings_apply").performClick()
        composeRule.waitForIdle()

        assertNotNull(applied)
        assertEquals(BluffVariant.FAST_32_DECK, applied?.variant)
    }

    @Test
    fun golYaPoochSettingsSheetAppliesTeamVariantAndSize() {
        var applied: GolYaPoochRulesConfig? = null
        composeRule.setContent {
            JamBaziTheme {
                GolYaPoochSettingsSheet(
                    currentConfig = GolYaPoochRulesConfig(),
                    onApply = { applied = it },
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithTag("golyapooch_settings_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("golyapooch_variant_IRANIAN_TEAM_PARTY").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("golyapooch_team_size_3").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("golyapooch_settings_apply").performClick()
        composeRule.waitForIdle()

        assertNotNull(applied)
        assertEquals(GolYaPoochVariant.IRANIAN_TEAM_PARTY, applied?.variant)
        assertEquals(3, applied?.teamSize)
    }

    @Test
    fun soloKhafashiPracticeDialogStartsCountingAndRendersOptions() {
        composeRule.setContent {
            JamBaziTheme {
                SoloKhafashiPracticeDialog(onDismiss = {})
            }
        }
        composeRule.onNodeWithTag("solo_khafashi_practice_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("kh_solo_start_counting_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("kh_solo_option_0").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("kh_solo_option_1").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("kh_solo_option_2").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun mafiaNarratorScreenRendersWithAudioChimesToggle() {
        val state = MafiaNarratorEngine.startMatch(
            playerNames = listOf("آرش", "سارا", "نیما", "مریم", "رضا", "مینا"),
            config = MafiaNarratorConfig(),
            seed = 77L
        )
        composeRule.setContent {
            JamBaziTheme {
                MafiaNarratorScreen(
                    state = state,
                    timerRemainingSec = 60,
                    isTimerRunning = false,
                    errorFa = null,
                    onConfirmCurrentPlayerSawRole = {},
                    onRecordMafiaTarget = {},
                    onRecordDoctorSave = {},
                    onRecordDetectiveQuery = {},
                    onAdvanceAfterDetective = {},
                    onRecordSniperAction = {},
                    onProceedFromMorningToDay = {},
                    onToggleDiscussionTimer = {},
                    onStartDefenseTimerPreset = {},
                    onResetDiscussionTimer = {},
                    onStartDayVoting = {},
                    onAdjustDayVote = { _, _ -> },
                    onResolveDayElimination = {},
                    onRematch = {},
                    onExit = {}
                )
            }
        }
        composeRule.onNodeWithTag("mafia_narrator_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("narrator_audio_chimes_toggle").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
    }
}
