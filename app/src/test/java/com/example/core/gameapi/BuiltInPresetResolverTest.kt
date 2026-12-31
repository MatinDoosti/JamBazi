package com.example.core.gameapi

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BuiltInPresetResolverTest {

    @Test
    fun all24RegisteredPlugins_produceThreeValidPresetsWithPersianHints() {
        val registry = DefaultGameRegistry.create()
        val plugins = registry.allVerifiedPlugins()
        assertEquals(26, plugins.size)

        for (plugin in plugins) {
            val presets = BuiltInPresetResolver.resolveFor(plugin)
            assertEquals("Expected 3 presets for ${plugin.metadata.id}", 3, presets.size)
            assertEquals(
                listOf(GamePresetTier.QUICK, GamePresetTier.CLASSIC, GamePresetTier.PRO),
                presets.map { it.tier }
            )
            for (preset in presets) {
                assertTrue("Blank label for ${plugin.metadata.id}:${preset.tier}", preset.labelFa.isNotBlank())
                assertTrue("Blank hint for ${plugin.metadata.id}:${preset.tier}", preset.hintFa.isNotBlank())
                val merged = LinkedHashMap(plugin.defaultConfig()).apply { putAll(preset.configOverrides) }
                val validation = plugin.validateConfig(merged, plugin.metadata.playerLimit.minPlayers)
                assertTrue(
                    "Invalid synthesized preset ${preset.tier} for ${plugin.metadata.id}: $validation",
                    validation is ConfigValidationResult.Valid
                )
            }
            val classic = presets.first { it.tier == GamePresetTier.CLASSIC }
            assertNotNull(BuiltInPresetResolver.detectActiveTier(classic.configOverrides, presets))
            assertNull(
                BuiltInPresetResolver.detectActiveTier(
                    classic.configOverrides + ("__custom_marker__" to "42"),
                    listOf(
                        BuiltInGamePreset(
                            tier = GamePresetTier.QUICK,
                            hintFa = "x",
                            configOverrides = mapOf("__custom_marker__" to "99")
                        )
                    )
                )
            )
        }
    }
}
