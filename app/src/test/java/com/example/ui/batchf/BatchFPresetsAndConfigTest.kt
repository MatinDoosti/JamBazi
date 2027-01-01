package com.example.ui.batchf

import com.example.core.gameapi.GamePresetTier
import com.example.domain.model.BotDifficulty
import com.example.game.battleship.BattleshipRulesConfig
import com.example.game.battleship.BattleshipVariant
import com.example.game.chess.ChessBotAi
import com.example.game.chess.ChessRulesConfig
import com.example.game.chess.ChessRulesEngine
import com.example.game.chess.ChessVariant
import com.example.game.football.FootballRulesConfig
import com.example.game.football.FootballVariant
import com.example.game.snakesandladders.SnakesAndLaddersFinishRule
import com.example.game.snakesandladders.SnakesAndLaddersMode
import com.example.game.snakesandladders.SnakesAndLaddersRulesConfig
import com.example.ui.battleship.BATTLESHIP_BUILT_IN_PRESETS
import com.example.ui.battleship.matchingBuiltInTier
import com.example.ui.chess.CHESS_BUILT_IN_PRESETS
import com.example.ui.chess.matchingBuiltInTier
import com.example.ui.football.FOOTBALL_BUILT_IN_PRESETS
import com.example.ui.football.matchingBuiltInTier
import com.example.ui.snakesandladders.SNAKES_BUILT_IN_PRESETS
import com.example.ui.snakesandladders.matchingBuiltInTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests covering Batch F Tier 2 built-in preset contracts, config round-trips,
 * Persian rule hint hygiene, and ChessBotAi monotonic clock execution.
 */
class BatchFPresetsAndConfigTest {

    @Test
    fun battleshipBuiltInPresetsCoverAllThreeTiersAndRoundTrip() {
        assertEquals(
            listOf(GamePresetTier.QUICK, GamePresetTier.CLASSIC, GamePresetTier.PRO),
            BATTLESHIP_BUILT_IN_PRESETS.map { it.tier }
        )
        BATTLESHIP_BUILT_IN_PRESETS.forEach { preset ->
            assertTrue("Preset hint must be non-blank", preset.hintFa.isNotBlank())
            val parsed = BattleshipRulesConfig.fromRawConfigMap(preset.configOverrides).getOrThrow()
            assertEquals(preset.tier, parsed.matchingBuiltInTier())
        }
        assertNull(BattleshipRulesConfig(variant = BattleshipVariant.RADAR_SONAR).matchingBuiltInTier())
    }

    @Test
    fun chessBuiltInPresetsCoverAllThreeTiersAndRoundTrip() {
        assertEquals(
            listOf(GamePresetTier.QUICK, GamePresetTier.CLASSIC, GamePresetTier.PRO),
            CHESS_BUILT_IN_PRESETS.map { it.tier }
        )
        CHESS_BUILT_IN_PRESETS.forEach { preset ->
            assertTrue("Preset hint must be non-blank", preset.hintFa.isNotBlank())
            val parsed = ChessRulesConfig.fromRawConfigMap(preset.configOverrides).getOrThrow()
            assertEquals(preset.tier, parsed.matchingBuiltInTier())
        }
        assertNull(ChessRulesConfig(variant = ChessVariant.RAPID_10_0).matchingBuiltInTier())
    }

    @Test
    fun footballBuiltInPresetsCoverAllThreeTiersAndRoundTrip() {
        assertEquals(
            listOf(GamePresetTier.QUICK, GamePresetTier.CLASSIC, GamePresetTier.PRO),
            FOOTBALL_BUILT_IN_PRESETS.map { it.tier }
        )
        FOOTBALL_BUILT_IN_PRESETS.forEach { preset ->
            assertTrue("Preset hint must be non-blank", preset.hintFa.isNotBlank())
            val parsed = FootballRulesConfig.fromRawConfigMap(preset.configOverrides).getOrThrow()
            assertEquals(preset.tier, parsed.matchingBuiltInTier())
        }
        assertNull(FootballRulesConfig(variant = FootballVariant.ICE_PITCH).matchingBuiltInTier())
    }

    @Test
    fun snakesAndLaddersBuiltInPresetsCoverAllThreeTiersAndRoundTrip() {
        assertEquals(
            listOf(GamePresetTier.QUICK, GamePresetTier.CLASSIC, GamePresetTier.PRO),
            SNAKES_BUILT_IN_PRESETS.map { it.tier }
        )
        SNAKES_BUILT_IN_PRESETS.forEach { preset ->
            assertTrue("Preset hint must be non-blank", preset.hintFa.isNotBlank())
            val parsed = SnakesAndLaddersRulesConfig.fromRawConfigMap(preset.configOverrides).getOrThrow()
            assertEquals(preset.tier, parsed.matchingBuiltInTier())
        }
        assertNull(
            SnakesAndLaddersRulesConfig(
                mode = SnakesAndLaddersMode.CLASSIC,
                finishRule = SnakesAndLaddersFinishRule.EXACT_STAY
            ).matchingBuiltInTier()
        )
    }

    @Test
    fun chessBotAiReturnsLegalMoveUnderMonotonicTimeBudget() {
        val board = ChessRulesEngine.fromFen(
            "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"
        )
        val chosen = ChessBotAi.chooseBestMove(
            state = board,
            difficulty = BotDifficulty.EASY,
            maxTimeMs = 200L,
            seed = 42L
        )
        assertNotNull("Bot must return a legal opening move", chosen)
        val legalMoves = ChessRulesEngine.generateLegalMoves(board)
        assertTrue(legalMoves.any { it.from == chosen!!.from && it.to == chosen.to })
    }
}
