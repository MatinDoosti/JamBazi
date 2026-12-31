package com.example.game.dastehjoor

import com.example.domain.model.BotDifficulty
import com.example.game.carddeck.DeckSlotRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class DastehJoorBotAiTest {

    @Test
    fun reactionTimes_respectDifficultyDistributions() {
        val easyRng = Random(11L)
        val medRng = Random(22L)
        val hardRng = Random(33L)
        repeat(100) {
            val e = DastehJoorBotAi.sampleReactionTimeMs(BotDifficulty.EASY, easyRng)
            val m = DastehJoorBotAi.sampleReactionTimeMs(BotDifficulty.MEDIUM, medRng)
            val h = DastehJoorBotAi.sampleReactionTimeMs(BotDifficulty.HARD, hardRng)
            assertTrue("Easy out of bounds: $e", e in 620L..1_450L)
            assertTrue("Medium out of bounds: $m", m in 380L..820L)
            assertTrue("Hard out of bounds: $h", h in 220L..510L)
        }
    }

    @Test
    fun botPassing_alwaysRespectsAntiPingPongForbiddenSlot() {
        val cats = DastehJoorCategoryCatalog.builtInCategories
        val hand = listOf(
            DastehJoorCardInstance(DeckSlotRef(1, 0), DastehJoorCategoryCatalog.resolveCard("${cats[0].id}:0")),
            DastehJoorCardInstance(DeckSlotRef(1, 1), DastehJoorCategoryCatalog.resolveCard("${cats[0].id}:1")),
            DastehJoorCardInstance(DeckSlotRef(1, 2), DastehJoorCategoryCatalog.resolveCard("${cats[0].id}:2")),
            DastehJoorCardInstance(DeckSlotRef(1, 3), DastehJoorCategoryCatalog.resolveCard("${cats[1].id}:0"))
        )
        val forbidden = DeckSlotRef(1, 3)
        for (diff in BotDifficulty.entries) {
            val chosen = DastehJoorBotAi.chooseCardToPass(hand, forbidden, diff, rng = Random(7L))
            assertNotEquals(forbidden, chosen.slotRef)
        }
    }

    @Test
    fun customCategoryCatalog_validatesDuplicatesAndRoundTrips() {
        assertEquals(16, DastehJoorCategoryCatalog.builtInCategories.size)
        val created = DastehJoorCategoryCatalog.validateCustomCategory(
            titleFa = "شاعران",
            itemsFa = listOf("حافظ", "سعدی", "مولانا", "فردوسی"),
            existingCategories = DastehJoorCategoryCatalog.builtInCategories
        ).getOrThrow()
        // Persian normalizer catches Arabic ي/ك duplicates
        val dup = DastehJoorCategoryCatalog.validateCustomCategory(
            titleFa = "حیوانات",
            itemsFa = listOf("الف", "ب", "ج", "د"),
            existingCategories = DastehJoorCategoryCatalog.builtInCategories
        )
        assertTrue(dup.isFailure)
        val encoded = DastehJoorCategoryCatalog.encodeCustomCategories(listOf(created))
        val decoded = DastehJoorCategoryCatalog.decodeCustomCategories(encoded)
        assertEquals(1, decoded.size)
        assertEquals(created.titleFa, decoded.first().titleFa)
        assertEquals(created.itemsFa, decoded.first().itemsFa)
    }
}
