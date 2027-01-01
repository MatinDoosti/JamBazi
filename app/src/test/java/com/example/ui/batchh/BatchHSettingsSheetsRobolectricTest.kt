package com.example.ui.batchh

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.game.daberna.DabernaRulesConfig
import com.example.game.daberna.DabernaVariant
import com.example.game.pantomime.PantomimeRulesConfig
import com.example.game.sheryadetnare.SherYadetNareMode
import com.example.game.sheryadetnare.SherYadetNareRulesConfig
import com.example.game.trivia.TriviaRulesConfig
import com.example.game.trivia.TriviaVariant
import com.example.ui.daberna.DabernaSettingsSheet
import com.example.ui.pantomime.PantomimeSettingsSheet
import com.example.ui.sheryadetnare.SherYadetNareSettingsSheet
import com.example.ui.theme.JamBaziTheme
import com.example.ui.trivia.TriviaSettingsSheet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Robolectric UI tests verifying the 4 new Batch H settings sheets:
 * Daberna, Pantomime, SherYadetNare, and Trivia.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class BatchHSettingsSheetsRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun dabernaSettingsSheetAppliesSelectedVariant() {
        var applied: DabernaRulesConfig? = null
        composeRule.setContent {
            JamBaziTheme {
                DabernaSettingsSheet(
                    currentConfig = DabernaRulesConfig(),
                    onApply = { applied = it },
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithTag("daberna_settings_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("daberna_variant_FAST_60").performScrollTo().performClick()
        composeRule.onNodeWithTag("daberna_settings_apply_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertNotNull(applied)
        assertEquals(DabernaVariant.FAST_60, applied?.variant)
    }

    @Test
    fun pantomimeSettingsSheetAppliesUpdatedConfig() {
        var applied: PantomimeRulesConfig? = null
        composeRule.setContent {
            JamBaziTheme {
                PantomimeSettingsSheet(
                    currentConfig = PantomimeRulesConfig(),
                    onApply = { applied = it },
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithTag("pantomime_settings_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("pantomime_rounds_4").performScrollTo().performClick()
        composeRule.onNodeWithTag("pantomime_foul_penalty_switch").performScrollTo().performClick()
        composeRule.onNodeWithTag("pantomime_settings_apply_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertNotNull(applied)
        assertEquals(4, applied?.roundsPerTeam)
        assertEquals(true, applied?.applyFoulPenaltyPoint)
    }

    @Test
    fun sherYadetNareSettingsSheetSwitchesToPartyRecite() {
        var applied: SherYadetNareRulesConfig? = null
        composeRule.setContent {
            JamBaziTheme {
                SherYadetNareSettingsSheet(
                    currentConfig = SherYadetNareRulesConfig(),
                    onApply = { applied = it },
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithTag("sher_settings_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("sher_mode_party_recite").performScrollTo().performClick()
        composeRule.onNodeWithTag("sher_settings_apply_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertNotNull(applied)
        assertEquals(SherYadetNareMode.PARTY_RECITE, applied?.mode)
    }

    @Test
    fun triviaSettingsSheetAppliesSurvivalVariant() {
        var applied: TriviaRulesConfig? = null
        composeRule.setContent {
            JamBaziTheme {
                TriviaSettingsSheet(
                    currentConfig = TriviaRulesConfig(),
                    onApply = { applied = it },
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithTag("trivia_settings_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("trivia_variant_survival_3").performScrollTo().performClick()
        composeRule.onNodeWithTag("trivia_settings_apply_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertNotNull(applied)
        assertEquals(TriviaVariant.SURVIVAL_3_LIVES, applied?.variant)
    }
}
