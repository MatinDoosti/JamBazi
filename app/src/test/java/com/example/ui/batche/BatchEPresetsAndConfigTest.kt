package com.example.ui.batche

import com.example.core.gameapi.GamePresetTier
import com.example.game.kahroba.KahrobaRulesConfig
import com.example.game.kahroba.KahrobaVariant
import com.example.game.tajershahr.TajerRulesConfig
import com.example.ui.kahroba.KAHROBA_BUILT_IN_PRESETS
import com.example.ui.kahroba.matchingBuiltInTier
import com.example.ui.tajershahr.TAJER_SHAHR_BUILT_IN_PRESETS
import com.example.ui.tajershahr.matchingBuiltInTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests covering Batch E Tier 1 built-in preset contracts, config round-trips,
 * and Persian rule hint hygiene for Kahroba and TajerShahr.
 */
class BatchEPresetsAndConfigTest {

    @Test
    fun kahrobaBuiltInPresetsCoverAllThreeTiersAndRoundTrip() {
        assertEquals(
            listOf(GamePresetTier.QUICK, GamePresetTier.CLASSIC, GamePresetTier.PRO),
            KAHROBA_BUILT_IN_PRESETS.map { it.tier }
        )
        KAHROBA_BUILT_IN_PRESETS.forEach { preset ->
            assertTrue("Preset hint must be non-blank", preset.hintFa.isNotBlank())
            val parsed = KahrobaRulesConfig.fromRawConfigMap(preset.configOverrides).getOrThrow()
            assertEquals(preset.tier, parsed.matchingBuiltInTier())
        }
        assertNull(KahrobaRulesConfig(variant = KahrobaVariant.CITIES_OF_KAHROBA).matchingBuiltInTier())
        assertNull(KahrobaRulesConfig(variant = KahrobaVariant.MARKET_EXHAUSTION).matchingBuiltInTier())
    }

    @Test
    fun tajerShahrBuiltInPresetsCoverAllThreeTiersAndRoundTrip() {
        assertEquals(
            listOf(GamePresetTier.QUICK, GamePresetTier.CLASSIC, GamePresetTier.PRO),
            TAJER_SHAHR_BUILT_IN_PRESETS.map { it.tier }
        )
        TAJER_SHAHR_BUILT_IN_PRESETS.forEach { preset ->
            assertTrue("Preset hint must be non-blank", preset.hintFa.isNotBlank())
            val parsed = TajerRulesConfig.fromRawConfigMap(preset.configOverrides).getOrThrow()
            assertEquals(preset.tier, parsed.matchingBuiltInTier())
        }
        assertNull(TajerRulesConfig(startingCash = 2500, maxRounds = 16, goSalary = 200).matchingBuiltInTier())
    }
}
