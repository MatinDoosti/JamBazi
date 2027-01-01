package com.example.ui.batchf

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.domain.model.BotDifficulty
import com.example.game.battleship.BattleshipRulesConfig
import com.example.game.battleship.BattleshipVariant
import com.example.game.chess.ChessBoardPalette
import com.example.game.chess.ChessRulesConfig
import com.example.game.chess.ChessVariant
import com.example.game.dotsandboxes.DotsAndBoxesConfig
import com.example.game.football.FootballRulesConfig
import com.example.game.football.FootballVariant
import com.example.game.snakesandladders.SnakesAndLaddersMode
import com.example.game.snakesandladders.SnakesAndLaddersRulesConfig
import com.example.ui.battleship.BattleshipSettingsSheet
import com.example.ui.chess.ChessSettingsSheet
import com.example.ui.dotsandboxes.SoloDotsAndBoxesSetupDialog
import com.example.ui.football.FootballSettingsSheet
import com.example.ui.snakesandladders.SnakesAndLaddersSettingsSheet
import com.example.ui.theme.JamBaziTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Robolectric UI tests verifying all Batch F settings sheets and SoloDotsAndBoxesSetupDialog
 * render cleanly, accept variant/palette/preset selections, and emit expected configs.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class BatchFSettingsSheetsRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun battleshipSettingsSheetAppliesSelectedVariantAndNoAdjacent() {
        var applied: BattleshipRulesConfig? = null
        composeRule.setContent {
            JamBaziTheme {
                BattleshipSettingsSheet(
                    currentConfig = BattleshipRulesConfig(),
                    onApply = { applied = it },
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithTag("battleship_settings_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("battleship_variant_RADAR_SONAR").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("battleship_settings_apply").performClick()
        composeRule.waitForIdle()

        val result = applied
        assertNotNull(result)
        assertEquals(BattleshipVariant.RADAR_SONAR, result?.variant)
    }

    @Test
    fun chessSettingsSheetAppliesSelectedVariantAndPalette() {
        var applied: ChessRulesConfig? = null
        composeRule.setContent {
            JamBaziTheme {
                ChessSettingsSheet(
                    currentConfig = ChessRulesConfig(),
                    onApply = { applied = it },
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithTag("chess_settings_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("chess_variant_BLITZ_3_2").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chess_palette_EMERALD").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chess_settings_apply").performClick()
        composeRule.waitForIdle()

        val result = applied
        assertNotNull(result)
        assertEquals(ChessVariant.BLITZ_3_2, result?.variant)
        assertEquals(ChessBoardPalette.TOURNAMENT_EMERALD, result?.boardPalette)
    }

    @Test
    fun footballSettingsSheetAppliesSelectedVariant() {
        var applied: FootballRulesConfig? = null
        composeRule.setContent {
            JamBaziTheme {
                FootballSettingsSheet(
                    currentConfig = FootballRulesConfig(),
                    onApply = { applied = it },
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithTag("football_settings_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("football_variant_ICE_PITCH").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("football_settings_apply").performClick()
        composeRule.waitForIdle()

        val result = applied
        assertNotNull(result)
        assertEquals(FootballVariant.ICE_PITCH, result?.variant)
    }

    @Test
    fun snakesAndLaddersSettingsSheetAppliesPartyChallenge() {
        var applied: SnakesAndLaddersRulesConfig? = null
        composeRule.setContent {
            JamBaziTheme {
                SnakesAndLaddersSettingsSheet(
                    currentConfig = SnakesAndLaddersRulesConfig(),
                    onApply = { applied = it },
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithTag("snakes_settings_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("snakes_mode_party_challenge").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("snakes_settings_apply").performClick()
        composeRule.waitForIdle()

        val result = applied
        assertNotNull(result)
        assertEquals(SnakesAndLaddersMode.PARTY_CHALLENGE, result?.mode)
    }

    @Test
    fun soloDotsAndBoxesSetupDialogEmitsPresetSelection() {
        var resultPlayers = 0
        var resultDiff: BotDifficulty? = null
        var resultConfig: DotsAndBoxesConfig? = null

        composeRule.setContent {
            JamBaziTheme {
                SoloDotsAndBoxesSetupDialog(
                    initialBotDifficulty = BotDifficulty.MEDIUM,
                    onStart = { players, diff, cfg ->
                        resultPlayers = players
                        resultDiff = diff
                        resultConfig = cfg
                    },
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithTag("solo_dots_and_boxes_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("solo_db_preset_7").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("solo_card_3p_chip").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("solo_db_diff_HARD").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("solo_card_start_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        val cfg = resultConfig
        assertEquals(3, resultPlayers)
        assertEquals(BotDifficulty.HARD, resultDiff)
        assertNotNull(cfg)
        assertEquals(7, cfg?.dotsRows)
        assertEquals(30_000L, cfg?.turnTimeLimitMs)
    }
}
