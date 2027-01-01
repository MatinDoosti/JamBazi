package com.example.ui.batchg

import com.example.core.gameapi.GamePresetTier
import com.example.game.bluff.BluffRulesConfig
import com.example.game.golyapooch.GolYaPoochRulesConfig
import com.example.game.golyapooch.GolYaPoochVariant
import com.example.game.khafashi.KhafashiConfig
import com.example.game.mafia.MafiaConfig
import com.example.game.spy.SpyConfig
import com.example.game.spy.SpyLocationCatalog
import com.example.game.spy.SpySimilarWordCatalog
import com.example.game.yogi.YogiConfig
import com.example.ui.bluff.BLUFF_BUILT_IN_PRESETS
import com.example.ui.bluff.matchingBuiltInTier
import com.example.ui.golyapooch.GOL_YA_POOCH_BUILT_IN_PRESETS
import com.example.ui.golyapooch.matchingBuiltInTier
import com.example.ui.khafashi.KHAFASHI_BUILT_IN_PRESETS
import com.example.ui.khafashi.matchingBuiltInTier
import com.example.ui.mafia.MAFIA_BUILT_IN_PRESETS
import com.example.ui.mafia.matchingBuiltInTier
import com.example.ui.spy.SPY_BUILT_IN_PRESETS
import com.example.ui.spy.matchingBuiltInTier
import com.example.ui.yogi.YOGI_BUILT_IN_PRESETS
import com.example.ui.yogi.matchingBuiltInTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests covering Batch G Tier 3 built-in preset contracts, config round-trips,
 * Persian rule hint hygiene, and expanded Spy location / word-pair catalogs.
 */
class BatchGPresetsAndCatalogTest {

    private val expectedTiers = listOf(GamePresetTier.QUICK, GamePresetTier.CLASSIC, GamePresetTier.PRO)

    @Test
    fun bluffBuiltInPresetsCoverAllThreeTiersAndRoundTrip() {
        assertEquals(expectedTiers, BLUFF_BUILT_IN_PRESETS.map { it.tier })
        BLUFF_BUILT_IN_PRESETS.forEach { preset ->
            assertTrue("Bluff preset hint must be non-blank", preset.hintFa.isNotBlank())
            val parsed = BluffRulesConfig.fromRawConfigMap(preset.configOverrides).getOrThrow()
            assertEquals(preset.tier, parsed.matchingBuiltInTier())
        }
    }

    @Test
    fun golYaPoochBuiltInPresetsCoverAllThreeTiersAndRoundTrip() {
        assertEquals(expectedTiers, GOL_YA_POOCH_BUILT_IN_PRESETS.map { it.tier })
        GOL_YA_POOCH_BUILT_IN_PRESETS.forEach { preset ->
            assertTrue("GolYaPooch preset hint must be non-blank", preset.hintFa.isNotBlank())
            val parsed = GolYaPoochRulesConfig.fromRawConfigMap(preset.configOverrides).getOrThrow()
            assertEquals(preset.tier, parsed.matchingBuiltInTier())
        }
        assertNull(GolYaPoochRulesConfig(variant = GolYaPoochVariant.PRO_DUEL_7).matchingBuiltInTier())
    }

    @Test
    fun khafashiBuiltInPresetsCoverAllThreeTiersAndRoundTrip() {
        assertEquals(expectedTiers, KHAFASHI_BUILT_IN_PRESETS.map { it.tier })
        KHAFASHI_BUILT_IN_PRESETS.forEach { preset ->
            assertTrue("Khafashi preset hint must be non-blank", preset.hintFa.isNotBlank())
            val parsed = KhafashiConfig.fromRawConfigMap(preset.configOverrides).getOrThrow()
            assertEquals(preset.tier, parsed.matchingBuiltInTier())
        }
    }

    @Test
    fun mafiaBuiltInPresetsCoverAllThreeTiersAndRoundTrip() {
        assertEquals(expectedTiers, MAFIA_BUILT_IN_PRESETS.map { it.tier })
        MAFIA_BUILT_IN_PRESETS.forEach { preset ->
            assertTrue("Mafia preset hint must be non-blank", preset.hintFa.isNotBlank())
            val parsed = MafiaConfig.fromRawConfigMap(preset.configOverrides).getOrThrow()
            assertEquals(preset.tier, parsed.matchingBuiltInTier())
        }
    }

    @Test
    fun spyBuiltInPresetsCoverAllThreeTiersAndRoundTrip() {
        assertEquals(expectedTiers, SPY_BUILT_IN_PRESETS.map { it.tier })
        SPY_BUILT_IN_PRESETS.forEach { preset ->
            assertTrue("Spy preset hint must be non-blank", preset.hintFa.isNotBlank())
            val parsed = SpyConfig.fromRawConfigMap(preset.configOverrides).getOrThrow()
            assertEquals(preset.tier, parsed.matchingBuiltInTier())
        }
    }

    @Test
    fun yogiBuiltInPresetsCoverAllThreeTiersAndRoundTrip() {
        assertEquals(expectedTiers, YOGI_BUILT_IN_PRESETS.map { it.tier })
        YOGI_BUILT_IN_PRESETS.forEach { preset ->
            assertTrue("Yogi preset hint must be non-blank", preset.hintFa.isNotBlank())
            val parsed = YogiConfig.fromRawConfigMap(preset.configOverrides).getOrThrow()
            assertEquals(preset.tier, parsed.matchingBuiltInTier())
        }
    }

    @Test
    fun spyLocationCatalogExpandedToFortyEightUniqueLocations() {
        val locations = SpyLocationCatalog.BUILT_IN_LOCATIONS
        assertEquals(48, locations.size)
        assertEquals(48, locations.map { it.id }.toSet().size)
        assertEquals(48, locations.map { it.nameFa }.toSet().size)
        locations.forEach { loc ->
            assertTrue("Location ${loc.id} must have >= 6 roles", loc.rolesFa.size >= 6)
        }
    }

    @Test
    fun spySimilarWordCatalogExpandedToSixtyUniquePairs() {
        val pairs = SpySimilarWordCatalog.BUILT_IN_PAIRS
        assertEquals(60, pairs.size)
        assertEquals(60, pairs.map { it.id }.toSet().size)
        assertEquals(60, pairs.map { it.citizenWordFa to it.spyWordFa }.toSet().size)
        pairs.forEach { pair ->
            assertTrue(pair.citizenWordFa.isNotBlank())
            assertTrue(pair.spyWordFa.isNotBlank())
        }
    }
}
