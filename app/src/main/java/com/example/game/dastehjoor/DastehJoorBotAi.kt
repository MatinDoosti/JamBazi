package com.example.game.dastehjoor

import com.example.domain.model.BotDifficulty
import com.example.game.carddeck.DeckSlotRef
import com.example.governance.PlayerId
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * هوش مصنوعی ۳ سطحی «دسته‌جور» با:
 * - استراتژی پاس کارت متناسب با سختی (نگهداری دسته‌ها و پرهیز از کمک به همسایه در سخت)
 * - زمان واکنش انسانی (توزیع لگ-نرمال با بذر قطعی) در مسابقه اسلپ
 * - احتمال بلوف و فریب‌خوردن واقعی در حالت بلوف
 */
object DastehJoorBotAi {

    /**
     * انتخاب کارت خروجی برای ربات با رعایت قانون ضد پینگ‌پنگ ([forbiddenSlotRef]).
     */
    fun chooseCardToPass(
        hand: List<DastehJoorCardInstance>,
        forbiddenSlotRef: DeckSlotRef?,
        difficulty: BotDifficulty,
        passedCategoryCountsToNeighbor: Map<String, Int> = emptyMap(),
        rng: Random = Random(0L)
    ): DastehJoorCardInstance {
        require(hand.isNotEmpty()) { "Bot hand cannot be empty" }
        val legal = hand.filter { it.slotRef != forbiddenSlotRef }.ifEmpty { hand }
        if (legal.size == 1) return legal.first()

        val countsByCat = hand.groupingBy { it.card.categoryId }.eachCount()

        return when (difficulty) {
            BotDifficulty.EASY -> {
                if (rng.nextFloat() < 0.25f) {
                    legal[rng.nextInt(legal.size)]
                } else {
                    legal.minByOrNull { countsByCat[it.card.categoryId] ?: 1 } ?: legal.first()
                }
            }

            BotDifficulty.MEDIUM -> {
                val sortedCats = countsByCat.entries.sortedByDescending { it.value }.map { it.key }
                val protected = sortedCats.take(2).toSet()
                val candidates = legal.filter { it.card.categoryId !in protected }.ifEmpty { legal }
                candidates.minByOrNull {
                    (countsByCat[it.card.categoryId] ?: 1) * 10 + rng.nextInt(5)
                } ?: legal.first()
            }

            BotDifficulty.HARD -> {
                val topCat = countsByCat.maxByOrNull { it.value }?.key
                val nonTop = legal.filter { it.card.categoryId != topCat }.ifEmpty { legal }
                // ترجیح کارتی که کمترین تکرار را در دست دارد و قبلاً به همسایه پاس داده نشده است
                nonTop.minByOrNull { inst ->
                    val ownCount = countsByCat[inst.card.categoryId] ?: 1
                    val neighborAlreadyGot = passedCategoryCountsToNeighbor[inst.card.categoryId] ?: 0
                    ownCount * 100 + neighborAlreadyGot * 40 + inst.receivedAtPassSeq
                } ?: legal.first()
            }
        }
    }

    /**
     * آیا ربات باید دکمه «دست!» را بزند؟ (یا در صورت داشتن ۴تایی یا تصمیم بلوف)
     */
    fun shouldClaimHand(
        hand: List<DastehJoorCardInstance>,
        bluffEnabled: Boolean,
        difficulty: BotDifficulty,
        isLeadingOrTied: Boolean,
        rng: Random = Random(0L)
    ): ClaimDecision {
        val hasFour = hasFourOfAKind(hand)
        if (hasFour) {
            return ClaimDecision(shouldClaim = true, isBluff = false)
        }
        if (!bluffEnabled) return ClaimDecision(shouldClaim = false, isBluff = false)
        val bluffChance = when (difficulty) {
            BotDifficulty.EASY -> 0.0f
            BotDifficulty.MEDIUM -> 0.04f
            BotDifficulty.HARD -> if (isLeadingOrTied) 0.15f else 0.07f
        }
        val doBluff = bluffChance > 0f && rng.nextFloat() < bluffChance
        return ClaimDecision(shouldClaim = doBluff, isBluff = doBluff)
    }

    fun hasFourOfAKind(hand: List<DastehJoorCardInstance>): Boolean {
        if (hand.size != DastehJoorConstants.CARDS_PER_CATEGORY) return false
        val firstCat = hand.first().card.categoryId
        return hand.all { it.card.categoryId == firstCat }
    }

    /**
     * زمان واکنش اسلپ انسانی بر حسب میلی‌ثانیه با توزیع لگ-نرمال قطعی:
     * - آسان: `620..1450 ms`
     * - متوسط: `380..820 ms`
     * - سخت: `220..510 ms`
     */
    fun sampleReactionTimeMs(
        difficulty: BotDifficulty,
        rng: Random
    ): Long {
        val (minMs, maxMs, mu, sigma) = when (difficulty) {
            BotDifficulty.EASY -> LogNormalParams(620L, 1_450L, ln(960.0), 0.24)
            BotDifficulty.MEDIUM -> LogNormalParams(380L, 820L, ln(560.0), 0.20)
            BotDifficulty.HARD -> LogNormalParams(220L, 510L, ln(340.0), 0.18)
        }
        val u1 = rng.nextDouble().coerceIn(1e-6, 1.0 - 1e-6)
        val u2 = rng.nextDouble().coerceIn(0.0, 1.0)
        val z = sqrt(-2.0 * ln(u1)) * cos(2.0 * Math.PI * u2)
        val raw = exp(mu + sigma * z).toLong()
        return raw.coerceIn(minMs, maxMs)
    }

    /**
     * احتمال اینکه ربات روی یک «دست بلوف» فریب بخورد و اسلپ بزند.
     */
    fun shouldSlapDuringBluff(
        difficulty: BotDifficulty,
        rng: Random
    ): Boolean {
        val prob = when (difficulty) {
            BotDifficulty.EASY -> 0.10f
            BotDifficulty.MEDIUM -> 0.30f
            BotDifficulty.HARD -> 0.12f
        }
        return rng.nextFloat() < prob
    }

    fun deterministicRng(matchId: String, roundIndex: Int, raceOrPassSeq: Int, botId: PlayerId): Random {
        val seed = (matchId.hashCode().toLong() * 31L) xor
            (roundIndex.toLong() shl 32) xor
            (raceOrPassSeq.toLong() * 1_000_003L) xor
            botId.value.hashCode().toLong()
        return Random(seed)
    }

    data class ClaimDecision(
        val shouldClaim: Boolean,
        val isBluff: Boolean
    )

    private data class LogNormalParams(
        val minMs: Long,
        val maxMs: Long,
        val mu: Double,
        val sigma: Double
    )
}
