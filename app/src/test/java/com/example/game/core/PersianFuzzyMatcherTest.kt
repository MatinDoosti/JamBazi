package com.example.game.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PersianFuzzyMatcherTest {

    @Test
    fun exactMatch_normalizesArabicCharsHarakatTatweelAndZwnj() {
        assertEquals(
            FuzzyMatchResult.EXACT,
            PersianFuzzyMatcher.match("كِتابِ آبـي", "کتاب آبی")
        )
        assertEquals(
            FuzzyMatchResult.EXACT,
            PersianFuzzyMatcher.match("سیب‌زمینی", "سیب زمینی")
        )
        assertEquals(
            FuzzyMatchResult.EXACT,
            PersianFuzzyMatcher.match("أحمد", "احمد")
        )
    }

    @Test
    fun exactMatch_acceptsConfiguredSynonyms() {
        assertEquals(
            FuzzyMatchResult.EXACT,
            PersianFuzzyMatcher.match(
                guessRaw = "گوشی موبایل",
                targetRaw = "تلفن همراه",
                synonymsRaw = listOf("موبایل", "گوشی موبایل")
            )
        )
        assertTrue(
            PersianFuzzyMatcher.shouldSuppressFromPublicChat(
                guessRaw = "موبایل",
                targetRaw = "تلفن همراه",
                synonymsRaw = listOf("موبایل")
            )
        )
    }

    @Test
    fun closeMatch_enforcesLengthCalibratedLevenshteinThresholds() {
        // length <= 4: threshold 1
        assertEquals(1, PersianFuzzyMatcher.closeThresholdForLength(4))
        assertEquals(FuzzyMatchResult.CLOSE, PersianFuzzyMatcher.match("گربا", "گربه"))
        assertEquals(FuzzyMatchResult.NONE, PersianFuzzyMatcher.match("گراا", "گربه"))

        // length 5..8: threshold 2
        assertEquals(2, PersianFuzzyMatcher.closeThresholdForLength(6))
        assertEquals(FuzzyMatchResult.CLOSE, PersianFuzzyMatcher.match("پروانا", "پروانه"))
        assertEquals(FuzzyMatchResult.CLOSE, PersianFuzzyMatcher.match("پرواتو", "پروانه"))
        assertEquals(FuzzyMatchResult.NONE, PersianFuzzyMatcher.match("پراااا", "پروانه"))

        // length >= 9: threshold 3
        assertEquals(3, PersianFuzzyMatcher.closeThresholdForLength(11))
        assertEquals(FuzzyMatchResult.CLOSE, PersianFuzzyMatcher.match("آتش نشانیی", "آتش نشانی"))
        assertEquals(FuzzyMatchResult.CLOSE, PersianFuzzyMatcher.match("اتش ناااای", "آتش نشانی"))
    }

    @Test
    fun closeMatch_detectsMissingOrExtraSpacesInMultiWordPhrases() {
        assertEquals(
            FuzzyMatchResult.CLOSE,
            PersianFuzzyMatcher.match("کاسهداغترازآش", "کاسه داغ تر از آش")
        )
        assertTrue(
            PersianFuzzyMatcher.shouldSuppressFromPublicChat("کاسهداغترازآش", "کاسه داغ تر از آش")
        )
    }

    @Test
    fun unrelatedOrBlankGuesses_returnNoneAndDoNotSuppress() {
        assertEquals(FuzzyMatchResult.NONE, PersianFuzzyMatcher.match("", "سیب"))
        assertEquals(FuzzyMatchResult.NONE, PersianFuzzyMatcher.match("   ", "سیب"))
        assertEquals(FuzzyMatchResult.NONE, PersianFuzzyMatcher.match("دوچرخه", "سیب"))
        assertFalse(PersianFuzzyMatcher.shouldSuppressFromPublicChat("دوچرخه", "سیب"))
    }

    @Test
    fun boundedLevenshtein_handlesEarlyExitAndExactCases() {
        assertEquals(0, PersianFuzzyMatcher.boundedLevenshtein("سلام", "سلام", 2))
        assertEquals(1, PersianFuzzyMatcher.boundedLevenshtein("کتاب", "کتب", 2))
        assertEquals(3, PersianFuzzyMatcher.boundedLevenshtein("سیب", "دوچرخه", 2))
        assertEquals(3, PersianFuzzyMatcher.boundedLevenshtein("abcdefgh", "abXXXXXX", 2))
    }
}
