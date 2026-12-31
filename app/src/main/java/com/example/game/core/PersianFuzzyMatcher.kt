package com.example.game.core

import com.example.game.esmfamil.PersianWordNormalizer
import kotlin.math.abs
import kotlin.math.min

/**
 * Classification result for Persian guess matching against a secret target word and its synonyms.
 */
enum class FuzzyMatchResult {
    EXACT,
    CLOSE,
    NONE
}

/**
 * Pure-Kotlin Persian fuzzy word matcher shared across JamBazi games (notably «تخته گچی» and
 * future word/trivia modes).
 *
 * Guarantees:
 * - Normalizes Arabic/Persian glyphs, harakat, tatweel, and ZWNJ via [PersianWordNormalizer.normalize].
 * - Evaluates exact matches against both the primary target and optional synonyms.
 * - Uses bounded single-row Levenshtein distance with early exit and length-scaled thresholds:
 *   - `length <= 4`: distance `<= 1`
 *   - `length in 5..8`: distance `<= 2` (or missing/extra spaces)
 *   - `length >= 9`: distance `<= 3` (or missing/extra spaces)
 * - Designed so callers can intercept both [FuzzyMatchResult.EXACT] and [FuzzyMatchResult.CLOSE]
 *   before broadcasting guesses to public chat, preventing accidental spoilers.
 */
object PersianFuzzyMatcher {

    /**
     * Classifies [guessRaw] against [targetRaw] and optional [synonymsRaw].
     */
    fun match(
        guessRaw: String,
        targetRaw: String,
        synonymsRaw: List<String> = emptyList()
    ): FuzzyMatchResult {
        val guess = PersianWordNormalizer.normalize(guessRaw)
        if (guess.isEmpty()) return FuzzyMatchResult.NONE

        val candidates = ArrayList<String>(1 + synonymsRaw.size)
        val primary = PersianWordNormalizer.normalize(targetRaw)
        if (primary.isNotEmpty()) candidates += primary
        for (synonym in synonymsRaw) {
            val normalizedSynonym = PersianWordNormalizer.normalize(synonym)
            if (normalizedSynonym.isNotEmpty()) candidates += normalizedSynonym
        }
        if (candidates.isEmpty()) return FuzzyMatchResult.NONE

        // Pass 1: exact normalized match across target and all synonyms.
        for (candidate in candidates) {
            if (guess == candidate) return FuzzyMatchResult.EXACT
        }

        // Pass 2: close match (missing/extra spaces or bounded Levenshtein within threshold).
        val guessNoSpaces = guess.replace(" ", "")
        for (candidate in candidates) {
            val candidateNoSpaces = candidate.replace(" ", "")
            if (candidate.contains(' ') || guess.contains(' ')) {
                if (guessNoSpaces.isNotEmpty() && guessNoSpaces == candidateNoSpaces) {
                    return FuzzyMatchResult.CLOSE
                }
            }
            val threshold = closeThresholdForLength(candidate.length)
            if (threshold > 0) {
                val dist = boundedLevenshtein(guess, candidate, threshold)
                if (dist in 1..threshold) return FuzzyMatchResult.CLOSE
            }
        }
        return FuzzyMatchResult.NONE
    }

    /**
     * Returns true when [guessRaw] is either exact or close enough that it MUST NOT be echoed
     * into public chat (anti-leak check).
     */
    fun shouldSuppressFromPublicChat(
        guessRaw: String,
        targetRaw: String,
        synonymsRaw: List<String> = emptyList()
    ): Boolean = match(guessRaw, targetRaw, synonymsRaw) != FuzzyMatchResult.NONE

    /**
     * Length-calibrated Levenshtein threshold for «نزدیک شدی!» close-guess feedback.
     */
    fun closeThresholdForLength(normalizedLength: Int): Int = when {
        normalizedLength <= 1 -> 0
        normalizedLength <= 4 -> 1
        normalizedLength <= 8 -> 2
        else -> 3
    }

    /**
     * Bounded single-row Levenshtein distance between [a] and [b].
     * Returns `maxDistance + 1` as soon as the minimum possible distance exceeds [maxDistance].
     */
    fun boundedLevenshtein(a: String, b: String, maxDistance: Int): Int {
        if (maxDistance < 0) return 0
        if (a == b) return 0
        val lenA = a.length
        val lenB = b.length
        if (lenA == 0) return min(lenB, maxDistance + 1)
        if (lenB == 0) return min(lenA, maxDistance + 1)
        if (abs(lenA - lenB) > maxDistance) return maxDistance + 1

        // Keep shorter string as columns to minimize array allocation.
        val shortStr: String
        val longStr: String
        if (lenA <= lenB) {
            shortStr = a
            longStr = b
        } else {
            shortStr = b
            longStr = a
        }

        val cols = shortStr.length
        val rows = longStr.length
        val row = IntArray(cols + 1) { it }
        val exceed = maxDistance + 1

        for (i in 1..rows) {
            var prevDiag = row[0]
            row[0] = i
            var rowMin = row[0]
            val chLong = longStr[i - 1]

            for (j in 1..cols) {
                val old = row[j]
                val cost = if (chLong == shortStr[j - 1]) 0 else 1
                val insert = row[j - 1] + 1
                val delete = old + 1
                val substitute = prevDiag + cost
                val cell = min(min(insert, delete), substitute)
                row[j] = cell
                prevDiag = old
                if (cell < rowMin) rowMin = cell
            }

            if (rowMin > maxDistance) return exceed
        }

        val result = row[cols]
        return if (result <= maxDistance) result else exceed
    }
}
